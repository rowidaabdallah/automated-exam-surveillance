"""Makes the ai-service package importable and provides shared fixtures."""
import sys
from pathlib import Path

import pytest

ROOT = Path(__file__).resolve().parents[1]
if str(ROOT) not in sys.path:
    sys.path.insert(0, str(ROOT))

from app.config import Settings  # noqa: E402


def make_settings(**overrides) -> Settings:
    """A Settings object that ignores any .env file on the machine."""
    base = dict(
        _env_file=None,
        backend_base_url="http://backend.test",
        ai_api_key="test-key",
        session_id=10,
        camera_id=5,
        phone_confidence=0.5,
        behaviour_confidence=0.6,
        behaviour_consecutive=3,
        alert_dedupe_seconds=30.0,
        sample_fps=2.0,
        behaviour_interval_seconds=2.0,
        post_detections=True,
        phone_object_type="mobile phone",
    )
    base.update(overrides)
    return Settings(**base)


@pytest.fixture
def settings():
    return make_settings()


class FakeResponse:
    def __init__(self, status_code=201, payload=None, text=""):
        self.status_code = status_code
        self._payload = payload if payload is not None else {}
        self.text = text

    def json(self):
        if isinstance(self._payload, Exception):
            raise self._payload
        return self._payload

    def raise_for_status(self):
        if self.status_code >= 400:
            raise RuntimeError(f"HTTP {self.status_code}")


class FakeHttpClient:
    """Stands in for httpx.Client: records calls, replays queued responses."""

    def __init__(self, responses=None):
        self.responses = list(responses or [])
        self.calls = []
        self.closed = False

    def _next(self, method, url, **kwargs):
        self.calls.append({"method": method, "url": url, **kwargs})
        if not self.responses:
            raise AssertionError(f"no queued response for {method} {url}")
        item = self.responses.pop(0)
        if isinstance(item, Exception):
            raise item
        return item

    def post(self, url, **kwargs):
        return self._next("POST", url, **kwargs)

    def get(self, url, **kwargs):
        return self._next("GET", url, **kwargs)

    def close(self):
        self.closed = True


@pytest.fixture
def fake_http():
    return FakeHttpClient
