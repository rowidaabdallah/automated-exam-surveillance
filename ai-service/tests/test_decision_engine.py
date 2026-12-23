"""Thresholds, consecutive-frame confirmation and deduplication."""
import numpy as np

from app.models import Box
from app.pipeline import DecisionEngine
from conftest import make_settings


class RecordingBackend:
    def __init__(self):
        self.sent = []

    def send_detection(self, **kwargs):
        self.sent.append(kwargs)
        return {"ok": True, "status": 201, "alertCreated": True, "alertId": 1, "duplicateSuppressed": False}


def engine(settings=None, backend=None):
    settings = settings or make_settings()
    backend = backend or RecordingBackend()
    return DecisionEngine(settings, backend, session_id=10, camera_id=5), backend


def test_normal_behaviour_is_ignored():
    eng, backend = engine()
    assert eng.observe_behaviour(1, "normal act", 0.99, Box(0, 0, 50, 100)) is None
    assert backend.sent == []


def test_behaviour_below_the_confidence_threshold_is_ignored():
    eng, backend = engine()
    for _ in range(5):
        assert eng.observe_behaviour(1, "cheating", 0.55, Box(0, 0, 50, 100)) is None
    assert backend.sent == []


def test_behaviour_needs_three_consecutive_frames():
    eng, backend = engine()

    assert eng.observe_behaviour(1, "cheating", 0.91, Box(0, 0, 50, 100)) is None
    assert eng.observe_behaviour(1, "cheating", 0.93, Box(0, 0, 50, 100)) is None
    assert backend.sent == []

    event = eng.observe_behaviour(1, "cheating", 0.95, Box(0, 0, 50, 100))

    assert event is not None
    assert event["objectType"] == "cheating"
    assert event["trackingId"] == "person-1"
    assert event["stage"] == "behaviour"
    assert len(backend.sent) == 1
    assert backend.sent[0]["session_id"] == 10
    assert backend.sent[0]["camera_id"] == 5


def test_a_normal_frame_breaks_the_streak():
    eng, backend = engine()

    eng.observe_behaviour(1, "cheating", 0.91, Box(0, 0, 50, 100))
    eng.observe_behaviour(1, "cheating", 0.91, Box(0, 0, 50, 100))
    eng.observe_behaviour(1, "normal act", 0.99, Box(0, 0, 50, 100))
    eng.observe_behaviour(1, "cheating", 0.91, Box(0, 0, 50, 100))
    eng.observe_behaviour(1, "cheating", 0.91, Box(0, 0, 50, 100))

    assert backend.sent == []


def test_a_different_label_restarts_the_streak():
    eng, backend = engine()

    eng.observe_behaviour(1, "cheating", 0.9, Box(0, 0, 50, 100))
    eng.observe_behaviour(1, "cheating", 0.9, Box(0, 0, 50, 100))
    eng.observe_behaviour(1, "looking friend", 0.9, Box(0, 0, 50, 100))
    eng.observe_behaviour(1, "looking friend", 0.9, Box(0, 0, 50, 100))

    assert backend.sent == []

    eng.observe_behaviour(1, "looking friend", 0.9, Box(0, 0, 50, 100))
    assert len(backend.sent) == 1
    assert backend.sent[0]["object_type"] == "looking friend"


def test_two_students_keep_separate_streaks():
    eng, backend = engine()

    eng.observe_behaviour(1, "cheating", 0.9, Box(0, 0, 50, 100))
    eng.observe_behaviour(2, "cheating", 0.9, Box(100, 0, 150, 100))
    eng.observe_behaviour(1, "cheating", 0.9, Box(0, 0, 50, 100))
    eng.observe_behaviour(2, "cheating", 0.9, Box(100, 0, 150, 100))

    assert backend.sent == []

    eng.observe_behaviour(1, "cheating", 0.9, Box(0, 0, 50, 100))
    assert [call["tracking_id"] for call in backend.sent] == ["person-1"]


def test_the_type_map_renames_a_model_class():
    eng, backend = engine(make_settings(behaviour_object_type_map='{"cheating": "cheating (behaviour model)"}'))

    for _ in range(3):
        event = eng.observe_behaviour(1, "cheating", 0.9, Box(0, 0, 50, 100))

    assert event["objectType"] == "cheating (behaviour model)"


def test_a_phone_is_reported_with_its_tracking_id():
    eng, backend = engine()

    event = eng.observe_phone(Box(10, 10, 40, 60, 0.77), "person-3")

    assert event["stage"] == "phone"
    assert event["objectType"] == "mobile phone"
    assert event["confidence"] == 0.77
    assert backend.sent[0]["tracking_id"] == "person-3"
    assert backend.sent[0]["confidence"] == 0.77


def test_the_same_alert_is_suppressed_inside_the_dedupe_window():
    eng, backend = engine()

    first = eng.observe_phone(Box(10, 10, 40, 60, 0.8), "person-3")
    second = eng.observe_phone(Box(12, 11, 41, 62, 0.8), "person-3")

    assert first is not None
    assert second is None
    assert len(backend.sent) == 1


def test_a_different_student_is_not_deduplicated():
    eng, backend = engine()

    eng.observe_phone(Box(10, 10, 40, 60, 0.8), "person-3")
    eng.observe_phone(Box(10, 10, 40, 60, 0.8), "person-4")

    assert len(backend.sent) == 2


def test_post_false_does_not_call_the_backend():
    eng, backend = engine()

    event = eng.observe_phone(Box(10, 10, 40, 60, 0.8), "person-3", post=False)

    assert event is not None
    assert backend.sent == []


def test_post_detections_false_blocks_posting():
    eng, backend = engine(make_settings(post_detections=False))

    event = eng.observe_phone(Box(10, 10, 40, 60, 0.8), "person-3", post=True)

    assert event is not None
    assert backend.sent == []


def test_events_are_capped_at_two_hundred():
    eng, backend = engine(make_settings(alert_dedupe_seconds=0.0))

    for i in range(250):
        eng.observe_phone(Box(0, 0, 10, 10, 0.8), f"person-{i}")

    assert len(eng.events) == 200


def test_frame_payload_normalises_the_box():
    eng, _ = engine()
    frame = np.zeros((100, 200, 3), dtype=np.uint8)

    encoded, box = eng._frame_payload(frame, Box(20, 10, 120, 60))

    assert isinstance(encoded, str) and len(encoded) > 100
    assert box == [0.1, 0.1, 0.6, 0.6]


def test_frame_payload_without_a_frame_returns_nothing():
    eng, _ = engine()
    assert eng._frame_payload(None, Box(0, 0, 10, 10)) == (None, None)
