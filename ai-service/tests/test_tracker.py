"""The IoU tracker that gives every student a stable id inside a session."""
from app.models import Box
from app.tracker import PersonTracker


def test_same_box_keeps_the_same_id():
    tracker = PersonTracker()
    first = tracker.update([Box(0, 0, 100, 200)], now=1.0)
    second = tracker.update([Box(2, 2, 102, 202)], now=1.5)

    assert len(first) == 1
    assert first[0].track_id == second[0].track_id
    assert second[0].hits == 2


def test_new_box_gets_a_new_id():
    tracker = PersonTracker()
    tracker.update([Box(0, 0, 100, 200)], now=1.0)
    tracks = tracker.update([Box(0, 0, 100, 200), Box(400, 0, 500, 200)], now=1.5)

    assert len(tracks) == 2
    assert {t.track_id for t in tracks} == {1, 2}


def test_track_expires_after_the_missing_window():
    tracker = PersonTracker(max_missing_seconds=5.0)
    tracker.update([Box(0, 0, 100, 200)], now=1.0)

    assert tracker.update([], now=3.0) == []
    assert tracker.active_count == 1
    assert tracker.update([], now=7.0) == []
    assert tracker.active_count == 0


def test_update_returns_only_tracks_seen_in_this_frame():
    tracker = PersonTracker()
    tracker.update([Box(0, 0, 100, 200), Box(400, 0, 500, 200)], now=1.0)

    seen = tracker.update([Box(400, 0, 500, 200)], now=2.0)

    assert len(seen) == 1
    assert seen[0].track_id == 2


def test_a_box_with_little_overlap_is_a_new_person():
    tracker = PersonTracker(iou_threshold=0.3)
    tracker.update([Box(0, 0, 100, 200)], now=1.0)
    tracks = tracker.update([Box(90, 0, 190, 200)], now=1.5)

    assert [t.track_id for t in tracks] == [2]
    assert tracker.active_count == 2


def test_tracks_are_returned_in_id_order():
    tracker = PersonTracker()
    tracks = tracker.update([Box(0, 0, 10, 10), Box(50, 0, 60, 10), Box(100, 0, 110, 10)], now=1.0)

    assert [t.track_id for t in tracks] == [1, 2, 3]
