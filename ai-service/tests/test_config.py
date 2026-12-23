"""Settings parsing: the small helpers the rest of the service relies on."""
from pathlib import Path

from conftest import make_settings


def test_a_numeric_source_becomes_a_webcam_index():
    assert make_settings(video_source="0").source == 0
    assert make_settings(video_source="1").source == 1


def test_a_path_or_url_source_stays_a_string():
    assert make_settings(video_source="rtsp://cam/1").source == "rtsp://cam/1"
    assert make_settings(video_source="../frontend/public/media/mixed-test.mp4").source.endswith(".mp4")


def test_behaviour_type_map_is_parsed_and_lowercased():
    settings = make_settings(behaviour_object_type_map='{"Cheating": "cheating", "Giving Code": "sharing"}')
    assert settings.behaviour_type_map == {"cheating": "cheating", "giving code": "sharing"}


def test_a_broken_type_map_is_ignored_instead_of_crashing():
    assert make_settings(behaviour_object_type_map="{not json").behaviour_type_map == {}
    assert make_settings(behaviour_object_type_map="[1, 2]").behaviour_type_map == {}
    assert make_settings(behaviour_object_type_map="").behaviour_type_map == {}


def test_skip_stream_substrings_splits_on_commas():
    settings = make_settings(managed_skip_stream_substrings="demo.local, example.test ,")
    assert settings.skip_stream_substrings == ["demo.local", "example.test"]


def test_model_path_is_relative_to_the_model_dir():
    settings = make_settings(model_dir="models", phone_model="phone_best.pt")
    assert settings.model_path("phone_best.pt") == Path("models/phone_best.pt")
    assert settings.model_path("/abs/best.pt") == Path("/abs/best.pt")
