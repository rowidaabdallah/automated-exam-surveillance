"""Read-only access to the backend's session/camera endpoints (needs a JWT)."""
from __future__ import annotations

import logging

import httpx

from .config import Settings

logger = logging.getLogger(__name__)


class BackendApi:
    """Logs in once and keeps the token fresh; used by managed mode to discover cameras."""

    def __init__(self, settings: Settings) -> None:
        self.settings = settings
        self.base_url = settings.backend_base_url.rstrip("/")
        self._client = httpx.Client(timeout=settings.backend_timeout_seconds)
        self._token: str | None = None
        self.last_error: str | None = None

    def close(self) -> None:
        self._client.close()

    def _login(self) -> str:
        response = self._client.post(
            f"{self.base_url}/api/auth/login",
            json={"email": self.settings.proctor_email, "password": self.settings.proctor_password},
        )
        if response.status_code != 200:
            raise RuntimeError(f"login failed ({response.status_code}): {response.text[:200]}")
        self._token = response.json()["data"]["token"]
        return self._token

    def _get(self, path: str, params: dict | None = None):
        if self._token is None:
            self._login()
        response = self._client.get(
            f"{self.base_url}{path}", params=params, headers={"Authorization": f"Bearer {self._token}"}
        )
        if response.status_code == 401:
            self._login()
            response = self._client.get(
                f"{self.base_url}{path}", params=params, headers={"Authorization": f"Bearer {self._token}"}
            )
        response.raise_for_status()
        return response.json().get("data")

    def active_sessions(self) -> list[dict]:
        return self._get("/api/sessions/active") or []

    def cameras(self, classroom_id: int) -> list[dict]:
        page = self._get("/api/cameras", params={"classroomId": classroom_id, "size": 100}) or {}
        return page.get("content") or []

    def describe(self) -> dict:
        return {
            "url": self.base_url,
            "login_as": self.settings.proctor_email,
            "logged_in": self._token is not None,
            "last_error": self.last_error,
        }
