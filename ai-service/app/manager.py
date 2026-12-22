"""Managed mode: discover active sessions + their cameras and run one worker per camera."""
from __future__ import annotations

import logging
import threading
import time

from .backend_api import BackendApi
from .backend_client import BackendClient
from .config import Settings
from .models import ModelBundle
from .pipeline import CameraWorker, DecisionEngine

logger = logging.getLogger(__name__)


class SessionManager(threading.Thread):
    def __init__(self, settings: Settings, models: ModelBundle, backend: BackendClient, api: BackendApi) -> None:
        super().__init__(daemon=True, name="session-manager")
        self.settings = settings
        self.models = models
        self.backend = backend
        self.api = api
        self.workers: dict[tuple[int, int], CameraWorker] = {}
        self._retry_after: dict[tuple[int, int], float] = {}
        self._stop_event = threading.Event()
        self.last_poll_at: float | None = None
        self.last_error: str | None = None
        self.known_sessions: list[dict] = []
        self.skipped: list[dict] = []

    def stop(self) -> None:
        self._stop_event.set()

    def run(self) -> None:
        logger.info(
            "managed mode: polling %s every %ss",
            self.settings.backend_base_url,
            self.settings.managed_poll_seconds,
        )
        while not self._stop_event.is_set():
            try:
                self.sync()
                self.last_error = None
            except Exception as exc:  # keep polling, the backend may still be starting up
                self.last_error = f"{type(exc).__name__}: {exc}"
                self.api.last_error = self.last_error
                logger.warning("managed poll failed: %s", self.last_error)
            self._stop_event.wait(self.settings.managed_poll_seconds)
        self.stop_all()

    def sync(self) -> None:
        sessions = self.api.active_sessions()
        self.last_poll_at = time.time()
        self.known_sessions = [
            {"id": s.get("id"), "classroomId": s.get("classroomId"), "classroomName": s.get("classroomName")}
            for s in sessions
        ]

        wanted: dict[tuple[int, int], dict] = {}
        self.skipped = []
        for session in sessions:
            session_id = session.get("id")
            classroom_id = session.get("classroomId")
            if session_id is None or classroom_id is None:
                continue
            for camera in self.api.cameras(classroom_id):
                stream = (camera.get("streamUrl") or "").strip()
                key = (int(session_id), int(camera["id"]))
                if not stream:
                    self.skipped.append({"camera": camera.get("name"), "reason": "no streamUrl"})
                    continue
                if any(token in stream for token in self.settings.skip_stream_substrings):
                    self.skipped.append(
                        {
                            "camera": camera.get("name"),
                            "reason": "placeholder streamUrl (" + stream + ") - set a real one on the camera",
                        }
                    )
                    continue
                wanted[key] = {"session_id": int(session_id), "camera": camera, "stream": stream}

        for key in list(self.workers):
            if key not in wanted:
                logger.info("stopping camera %s (session %s ended or camera removed)", key[1], key[0])
                worker = self.workers.pop(key)
                worker.stop()
                worker.join(timeout=5)
                self._retry_after.pop(key, None)

        now = time.monotonic()
        for key, item in wanted.items():
            worker = self.workers.get(key)
            if worker is not None and (worker.running or worker.finished):
                continue
            if worker is not None and now < self._retry_after.get(key, 0):
                continue
            stream = item["stream"]
            source: int | str = int(stream) if stream.isdigit() else stream
            engine = DecisionEngine(self.settings, self.backend, item["session_id"], key[1])
            worker = CameraWorker(self.settings, self.models, engine, source, key[1])
            worker.start()
            self.workers[key] = worker
            self._retry_after[key] = now + self.settings.managed_retry_seconds
            logger.info(
                "started camera %s (%s) for session %s -> %s",
                key[1],
                item["camera"].get("name"),
                key[0],
                stream,
            )

    def stop_all(self) -> None:
        for worker in list(self.workers.values()):
            worker.stop()
            worker.join(timeout=5)
        self.workers.clear()

    def status(self) -> dict:
        return {
            "mode": "managed",
            "running": self.is_alive() and not self._stop_event.is_set(),
            "last_poll_at": self.last_poll_at,
            "last_error": self.last_error,
            "active_sessions": self.known_sessions,
            "skipped_cameras": self.skipped,
            "workers": [worker.status() for worker in self.workers.values()],
        }
