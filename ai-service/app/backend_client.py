"""Sends detections to POST /api/ai/detections on the Spring Boot backend."""
from __future__ import annotations

import logging
from datetime import datetime

import httpx

from .config import Settings

logger = logging.getLogger(__name__)


def local_timestamp() -> str:
    """Backend DTO field `timestamp` is a java.time.LocalDateTime: no zone, no offset."""
    return datetime.now().astimezone().replace(tzinfo=None).isoformat(timespec="seconds")


class BackendClient:
    def __init__(self, settings: Settings) -> None:
        self.settings = settings
        self.base_url = settings.backend_base_url.rstrip("/")
        self._client = httpx.Client(timeout=settings.backend_timeout_seconds)
        self.sent = 0
        self.alerts = 0
        self.errors = 0
        self.last_error: str | None = None

    def close(self) -> None:
        self._client.close()

    def send_detection(
        self,
        *,
        session_id: int,
        camera_id: int,
        tracking_id: str,
        object_type: str,
        confidence: float,
        timestamp: str | None = None,
        frame: str | None = None,
        box: list[float] | None = None,
    ) -> dict:
        payload = {
            "sessionId": session_id,
            "cameraId": camera_id,
            "trackingId": tracking_id[:100],
            "objectType": object_type[:100],
            "confidence": round(float(confidence), 4),
            "timestamp": timestamp or local_timestamp(),
        }
        if frame:
            payload["frame"] = frame
        if box:
            payload["box"] = box
        headers = {"X-AI-Key": self.settings.ai_api_key, "Content-Type": "application/json"}
        url = f"{self.base_url}/api/ai/detections"
        try:
            response = self._client.post(url, json=payload, headers=headers)
        except httpx.HTTPError as exc:
            self.errors += 1
            self.last_error = f"{type(exc).__name__}: {exc}"
            logger.error("backend unreachable (%s): %s", url, exc)
            return {"ok": False, "status": None, "message": self.last_error}

        self.sent += 1
        try:
            body = response.json()
        except ValueError:
            body = {}

        data = body.get("data") or {}
        result = {
            "ok": response.status_code == 201,
            "status": response.status_code,
            "message": body.get("message") or response.text[:200],
            "alertCreated": data.get("alertCreated"),
            "alertId": data.get("alertId"),
            "duplicateSuppressed": data.get("duplicateSuppressed"),
        }
        if result["ok"]:
            if result["alertCreated"]:
                self.alerts += 1
            logger.info(
                "sent %s/%s conf=%.2f -> %s (alert=%s id=%s dup=%s)",
                object_type,
                tracking_id,
                confidence,
                response.status_code,
                result["alertCreated"],
                result["alertId"],
                result["duplicateSuppressed"],
            )
        else:
            self.errors += 1
            self.last_error = f"{response.status_code}: {result['message']}"
            logger.warning(
                "backend rejected %s/%s -> %s %s | payload=%s",
                object_type,
                tracking_id,
                response.status_code,
                result["message"],
                {key: value for key, value in payload.items() if key != "frame"},
            )
        return result

    def describe(self) -> dict:
        return {
            "url": f"{self.base_url}/api/ai/detections",
            "api_key_set": bool(self.settings.ai_api_key),
            "sent": self.sent,
            "alerts_created": self.alerts,
            "errors": self.errors,
            "last_error": self.last_error,
        }
