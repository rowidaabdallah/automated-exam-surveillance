"""Geometry of a detection box."""
import pytest

from app.models import Box


def test_box_geometry():
    box = Box(10, 20, 50, 80, 0.9)

    assert box.width == 40
    assert box.height == 60
    assert box.area == 2400
    assert box.center == (30, 50)


def test_intersection_and_iou():
    a = Box(0, 0, 10, 10)
    b = Box(5, 0, 15, 10)
    c = Box(20, 20, 30, 30)

    assert a.intersection(b) == 50
    assert a.intersection(c) == 0
    assert a.iou(b) == pytest.approx(50 / 150)
    assert a.iou(c) == 0.0


def test_iou_with_identical_boxes_is_one():
    a = Box(0, 0, 10, 10)
    assert a.iou(Box(0, 0, 10, 10)) == pytest.approx(1.0)


def test_as_list_rounds_to_one_decimal():
    assert Box(1.234, 2.345, 3.456, 4.567).as_list() == [1.2, 2.3, 3.5, 4.6]


def test_width_and_height_never_go_negative():
    inverted = Box(50, 80, 10, 20)
    assert inverted.width == 0
    assert inverted.height == 0
