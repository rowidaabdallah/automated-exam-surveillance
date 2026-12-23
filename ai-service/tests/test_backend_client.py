"""What the AI service actually puts on the wire."""
import httpx

from app.backend_client import BackendClient
from conftest import FakeHttpClient, FakeResponse, make_settings


def client(settings=None, responses=None):
    c = BackendClient(settings or make_settings())
    fake = FakeHttpClient(responses)
    c._client = fake
    return c, fake


def test_payload_shape_and_headers():
    c, fake = client(responses=[FakeResponse(201, {"success": True, "data": {"alertCreated": True, "alertId": 12}})])
    long_id = "x" * 140

    result = c.send_detection(session_id=10, camera_id=5, tracking_id=long_id, object_type="mobile phone",
                              confidence=0.87654, timestamp="2026-12-22T10:00:00",
                              frame="BASE64", box=[0.1, 0.2, 0.3, 0.4])

    call = fake.calls[0]
    assert call["url"] == "http://backend.test/api/ai/detections"
    assert call["headers"]["X-AI-Key"] == "test-key"
    payload = call["json"]
    assert payload["sessionId"] == 10
    assert payload["cameraId"] == 5
    assert len(payload["trackingId"]) == 100
    assert payload["confidence"] == 0.8765
    assert payload["frame"] == "BASE64"
    assert payload["box"] == [0.1, 0.2, 0.3, 0.4]
    assert result["ok"] is True
    assert result["alertId"] == 12
    assert c.alerts == 1
    assert c.sent == 1


def test_a_missing_frame_and_box_are_left_out_of_the_payload():
    c, fake = client(responses=[FakeResponse(201, {"data": {"alertCreated": False}})])

    c.send_detection(session_id=10, camera_id=5, tracking_id="t", object_type="book", confidence=0.4)

    payload = fake.calls[0]["json"]
    assert "frame" not in payload
    assert "box" not in payload
    assert payload["timestamp"]  # filled in by the client


def test_a_rejected_detection_is_counted_as_an_error():
    c, _ = client(responses=[FakeResponse(409, {"success": False, "message": "not active"}, text="not active")])

    result = c.send_detection(session_id=10, camera_id=5, tracking_id="t", object_type="book", confidence=0.9)

    assert result["ok"] is False
    assert result["status"] == 409
    assert result["message"] == "not active"
    assert c.errors == 1
    assert "409" in c.last_error


def test_an_unreachable_backend_is_reported_without_raising():
    c, _ = client(responses=[httpx.ConnectError("connection refused")])

    result = c.send_detection(session_id=10, camera_id=5, tracking_id="t", object_type="book", confidence=0.9)

    assert result["ok"] is False
    assert result["status"] is None
    assert "ConnectError" in result["message"]
    assert c.errors == 1


def test_a_body_that_is_not_json_does_not_crash_the_client():
    c, _ = client(responses=[FakeResponse(500, ValueError("not json"), text="<html>oops</html>")])

    result = c.send_detection(session_id=10, camera_id=5, tracking_id="t", object_type="book", confidence=0.9)

    assert result["ok"] is False
    assert result["status"] == 500


def test_describe_reports_the_counters():
    c, _ = client()
    description = c.describe()

    assert description["url"] == "http://backend.test/api/ai/detections"
    assert description["api_key_set"] is True
    assert description["sent"] == 0
