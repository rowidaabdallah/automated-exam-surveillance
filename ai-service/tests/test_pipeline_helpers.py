"""Crop, ownership and the rule that decides which student a phone belongs to."""
import numpy as np

from app.models import Box
from app.pipeline import crop_box, owner_track
from app.tracker import Track


def frame(width=200, height=100):
    return np.full((height, width, 3), 40, dtype=np.uint8)


def test_crop_box_returns_the_region():
    crop = crop_box(frame(), Box(50, 20, 100, 80))
    assert crop is not None
    assert crop.shape[0] > 0 and crop.shape[1] > 0


def test_crop_box_is_clipped_to_the_frame():
    crop = crop_box(frame(), Box(-20, -20, 250, 150))
    assert crop is not None
    assert crop.shape == (100, 200, 3)


def test_crop_box_refuses_a_tiny_box():
    assert crop_box(frame(), Box(10, 10, 15, 15)) is None


def test_owner_is_the_student_the_phone_overlaps():
    tracks = [Track(track_id=1, box=Box(0, 0, 100, 100), last_seen=1.0),
              Track(track_id=2, box=Box(100, 0, 200, 100), last_seen=1.0)]

    owner = owner_track(Box(60, 60, 80, 80), tracks)

    assert owner is not None and owner.track_id == 1


def test_owner_falls_back_to_the_nearest_student():
    tracks = [Track(track_id=1, box=Box(0, 0, 100, 100), last_seen=1.0)]

    owner = owner_track(Box(105, 40, 115, 50), tracks)

    assert owner is not None and owner.track_id == 1


def test_no_owner_when_every_student_is_far_away():
    tracks = [Track(track_id=1, box=Box(0, 0, 40, 40), last_seen=1.0)]

    assert owner_track(Box(900, 900, 950, 950), tracks) is None


def test_no_owner_without_any_student():
    assert owner_track(Box(10, 10, 20, 20), []) is None
