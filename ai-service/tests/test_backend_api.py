"""Managed mode: the proctor login, the token refresh and the camera lookup."""
from app.backend_api import BackendApi
from conftest import FakeHttpClient, FakeResponse, make_settings


def api(settings=None, responses=None):
    a = BackendApi(settings or make_settings())
    fake = FakeHttpClient(responses)
    a._client = fake
    return a, fake


def login_ok(token="token-1"):
    return FakeResponse(200, {"data": {"token": token}})


def test_active_sessions_logs_in_once():
    a, fake = api(responses=[login_ok(), FakeResponse(200, {"data": [{"id": 10, "classroomId": 1}]})])

    sessions = a.active_sessions()

    assert sessions == [{"id": 10, "classroomId": 1}]
    assert fake.calls[0]["url"].endswith("/api/auth/login")
    assert fake.calls[0]["json"]["email"] == "proctor@invigi.com"
    assert fake.calls[1]["headers"]["Authorization"] == "Bearer token-1"
    assert a.describe()["logged_in"] is True


def test_a_401_triggers_a_new_login_and_a_retry():
    a, fake = api(responses=[
        login_ok("old"),
        FakeResponse(401, {"message": "expired"}),
        login_ok("new"),
        FakeResponse(200, {"data": {"content": [{"id": 5, "name": "CAM-01"}]}}),
    ])

    cameras = a.cameras(1)

    assert cameras == [{"id": 5, "name": "CAM-01"}]
    assert len(fake.calls) == 4
    assert fake.calls[3]["headers"]["Authorization"] == "Bearer new"


def test_cameras_are_requested_for_one_classroom():
    a, fake = api(responses=[login_ok(), FakeResponse(200, {"data": {"content": []}})])

    assert a.cameras(3) == []

    params = fake.calls[1]["params"]
    assert params["classroomId"] == 3
    assert params["size"] == 100


def test_a_missing_data_key_becomes_an_empty_list():
    a, _ = api(responses=[login_ok(), FakeResponse(200, {})])

    assert a.active_sessions() == []
