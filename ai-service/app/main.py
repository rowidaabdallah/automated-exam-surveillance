"""FastAPI app: loads the models once, then either discovers cameras (managed) or
runs one configured source (manual). Exposes /health /start /stop /analyze."""
from __future__ import annotations

import logging
import os
import tempfile
from contextlib import asynccontextmanager
from pathlib import Path

from fastapi import FastAPI, HTTPException, Request

from .backend_api import BackendApi
from .backend_client import BackendClient
from .config import Settings, get_settings
from .manager import SessionManager
from .models import ModelBundle
from .pipeline import CameraWorker, DecisionEngine, analyze_media
from .schemas import AnalyzeRequest, AnalyzeResponse, StartRequest, StopRequest

logging.basicConfig(level=logging.INFO, format="%(asctime)s %(levelname)s %(name)s: %(message)s")
logger = logging.getLogger("invigi.ai")


@asynccontextmanager
async def lifespan(app: FastAPI):
    settings = get_settings()
    models = ModelBundle(settings)
    try:
        models.load()
    except Exception as exc:  # keep the service up so /health can explain what broke
        models.load_error = f"{type(exc).__name__}: {exc}"
        logger.exception("model loading failed")

    app.state.settings = settings
    app.state.models = models
    app.state.backend = BackendClient(settings)
    app.state.api = BackendApi(settings)
    app.state.workers = {}
    app.state.manager = None

    if settings.run_mode.lower() == "managed" and not models.load_error:
        manager = SessionManager(settings, models, app.state.backend, app.state.api)
        manager.start()
        app.state.manager = manager

    logger.info(
        "ready | mode=%s | backend=%s | source=%r",
        settings.run_mode,
        settings.backend_base_url,
        settings.video_source,
    )
    try:
        yield
    finally:
        if app.state.manager is not None:
            app.state.manager.stop()
            app.state.manager.join(timeout=5)
        for worker in app.state.workers.values():
            worker.stop()
        app.state.backend.close()
        app.state.api.close()


app = FastAPI(title="Invigi AI Service", version="1.0.0", lifespan=lifespan)


def _settings(request: Request) -> Settings:
    return request.app.state.settings


def _require_models(request: Request) -> ModelBundle:
    models: ModelBundle = request.app.state.models
    if models.load_error:
        raise HTTPException(status_code=503, detail=f"models not loaded: {models.load_error}")
    return models


@app.get("/")
def index():
    return {"service": "invigi-ai-service", "endpoints": ["/health", "/start", "/stop", "/analyze", "/docs"]}


@app.get("/health")
def health(request: Request):
    settings = _settings(request)
    models: ModelBundle = request.app.state.models
    manager = request.app.state.manager
    return {
        "status": "ok" if not models.load_error else "degraded",
        "mode": settings.run_mode,
        "models": models.describe(),
        "backend": request.app.state.backend.describe(),
        "backend_api": request.app.state.api.describe(),
        "manager": manager.status() if manager is not None else {"mode": "manual", "running": False},
        "manual_workers": [worker.status() for worker in request.app.state.workers.values()],
        "config": {
            "backend_base_url": settings.backend_base_url,
            "video_source": settings.video_source,
            "sample_fps": settings.sample_fps,
            "phone_confidence": settings.phone_confidence,
            "behaviour_confidence": settings.behaviour_confidence,
            "behaviour_consecutive": settings.behaviour_consecutive,
            "behaviour_interval_seconds": settings.behaviour_interval_seconds,
            "alert_dedupe_seconds": settings.alert_dedupe_seconds,
            "post_detections": settings.post_detections,
            "phone_object_type": settings.phone_object_type,
            "managed_poll_seconds": settings.managed_poll_seconds,
        },
    }


@app.post("/start")
def start(request: Request, body: StartRequest | None = None):
    """Manual override: run one source. In managed mode this is only for a quick test."""
    settings = _settings(request)
    models = _require_models(request)
    body = body or StartRequest()

    session_id = body.session_id or settings.session_id
    camera_id = body.camera_id or settings.camera_id
    source = body.source if body.source is not None else settings.video_source
    source_value: int | str = int(source) if str(source).strip().isdigit() else source

    if session_id <= 0:
        raise HTTPException(
            status_code=400,
            detail="session_id is not set. Put SESSION_ID in .env, or pass it in the request body.",
        )

    workers: dict = request.app.state.workers
    key = (session_id, camera_id)
    existing = workers.get(key)
    if existing and existing.running:
        return {"started": False, "reason": "already running", "worker": existing.status()}

    engine = DecisionEngine(settings, request.app.state.backend, session_id, camera_id)
    worker = CameraWorker(settings, models, engine, source_value, camera_id)
    worker.start()
    workers[key] = worker
    return {"started": True, "worker": worker.status()}


@app.post("/stop")
def stop(request: Request, body: StopRequest | None = None):
    body = body or StopRequest()
    stopped = []

    workers: dict = request.app.state.workers
    for key in list(workers):
        if body.camera_id and key[1] != body.camera_id:
            continue
        worker = workers.pop(key)
        worker.stop()
        worker.join(timeout=5)
        stopped.append({"session_id": key[0], "camera_id": key[1], "mode": "manual"})

    manager: SessionManager | None = request.app.state.manager
    note = None
    if manager is not None:
        for key in list(manager.workers):
            if body.camera_id and key[1] != body.camera_id:
                continue
            worker = manager.workers.pop(key)
            worker.stop()
            worker.join(timeout=5)
            stopped.append({"session_id": key[0], "camera_id": key[1], "mode": "managed"})
        if stopped:
            note = (
                "managed mode restarts cameras of active sessions on the next poll "
                f"(every {_settings(request).managed_poll_seconds}s); set RUN_MODE=manual to stop for good"
            )
    return {"stopped": stopped, "note": note}


async def _read_analyze_request(request: Request):
    """Accepts either a file upload (multipart) or a JSON body with a path/URL."""
    settings = _settings(request)
    content_type = request.headers.get("content-type", "")

    if content_type.startswith("multipart/form-data"):
        form = await request.form()
        upload = form.get("file")
        if upload is None or not hasattr(upload, "read"):
            raise HTTPException(status_code=400, detail="multipart request needs a 'file' field")
        data = await upload.read()
        if not data:
            raise HTTPException(status_code=400, detail="uploaded file is empty")
        suffix = Path(getattr(upload, "filename", "") or "upload.bin").suffix or ".jpg"
        handle = tempfile.NamedTemporaryFile(delete=False, suffix=suffix)
        handle.write(data)
        handle.close()
        post = str(form.get("post", "false")).lower() in {"1", "true", "yes", "on"}
        session_id = int(form.get("session_id") or settings.session_id)
        camera_id = int(form.get("camera_id") or settings.camera_id)
        max_frames = int(form.get("max_frames") or 20)
        return handle.name, post, session_id, camera_id, max_frames, handle.name

    try:
        body = AnalyzeRequest.model_validate(await request.json())
    except Exception as exc:  # noqa: BLE001 - any bad body is a 400
        raise HTTPException(status_code=400, detail=f"invalid JSON body: {exc}") from exc
    source = body.path or settings.video_source
    return source, body.post, body.session_id or settings.session_id, body.camera_id or settings.camera_id, body.max_frames, None


@app.post("/analyze", response_model=AnalyzeResponse)
async def analyze(request: Request):
    settings = _settings(request)
    models = _require_models(request)
    source, post, session_id, camera_id, max_frames, temp_path = await _read_analyze_request(request)

    if post and session_id <= 0:
        raise HTTPException(status_code=400, detail="session_id is required to post detections")

    engine = DecisionEngine(settings, request.app.state.backend, session_id, camera_id)
    source_value: int | str = int(source) if str(source).strip().isdigit() else source
    try:
        result = analyze_media(settings, models, engine, source_value, max_frames=max_frames, post=post)
    except ValueError as exc:
        raise HTTPException(status_code=400, detail=str(exc)) from exc
    finally:
        if temp_path and os.path.exists(temp_path):
            os.unlink(temp_path)

    described = models.describe()
    return {
        "source": str(source_value),
        "frames_analyzed": result["frames_analyzed"],
        "posted": post,
        "detections": result["detections"],
        "models": {
            "phone": described["phone"],
            "behaviour": described["behaviour"],
            "person": described["person"],
        },
    }
