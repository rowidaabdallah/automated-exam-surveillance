"""All settings come from .env / environment variables (see .env.example)."""
from __future__ import annotations

import json
from functools import lru_cache
from pathlib import Path

from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    model_config = SettingsConfigDict(
        env_file=".env",
        env_file_encoding="utf-8",
        extra="ignore",
        case_sensitive=False,
    )

    # --- Backend (Spring Boot) ---
    backend_base_url: str = "http://localhost:8080"
    ai_api_key: str = "invigi-ai-secret-key-change-me"
    backend_timeout_seconds: float = 8.0

    # --- Which exam session / camera this stream belongs to ---
    session_id: int = 0
    camera_id: int = 1

    # --- Video source: "0" = first webcam, or rtsp://..., or a file path ---
    video_source: str = "0"

    # --- Models (relative names live inside MODEL_DIR) ---
    model_dir: str = "models"
    phone_model: str = "phone_best.pt"
    behaviour_model: str = "best.pt"
    person_model: str = "yolov8n.pt"
    device: str = "cpu"

    # --- Thresholds ---
    phone_confidence: float = 0.5
    person_confidence: float = 0.35
    behaviour_confidence: float = 0.6
    behaviour_consecutive: int = 3
    normal_class: str = "normal act"

    # --- Sampling ---
    sample_fps: float = 2.0
    behaviour_interval_seconds: float = 2.0
    alert_dedupe_seconds: float = 30.0
    track_max_missing_seconds: float = 5.0
    # Local video files: play at their own frame rate, and loop at the end
    playback_realtime: bool = True
    loop_video: bool = True

    # --- Run mode: "managed" discovers sessions/cameras from the backend ---
    run_mode: str = "manual"
    proctor_email: str = "proctor@invigi.com"
    proctor_password: str = "Proctor@12345"
    managed_poll_seconds: float = 10.0
    managed_skip_stream_substrings: str = "demo.local"
    managed_retry_seconds: float = 30.0

    # --- What gets sent to the backend ---
    post_detections: bool = True
    phone_object_type: str = "mobile phone"
    behaviour_object_type_map: str = ""

    @property
    def source(self) -> int | str:
        value = (self.video_source or "").strip()
        if value.isdigit():
            return int(value)
        return value

    @property
    def behaviour_type_map(self) -> dict[str, str]:
        raw = (self.behaviour_object_type_map or "").strip()
        if not raw:
            return {}
        try:
            data = json.loads(raw)
        except json.JSONDecodeError:
            return {}
        if not isinstance(data, dict):
            return {}
        return {str(key).lower(): str(value) for key, value in data.items()}

    @property
    def skip_stream_substrings(self) -> list[str]:
        return [part.strip() for part in (self.managed_skip_stream_substrings or "").split(",") if part.strip()]

    def model_path(self, name: str) -> Path:
        path = Path(name)
        if path.is_absolute():
            return path
        return Path(self.model_dir) / path


@lru_cache
def get_settings() -> Settings:
    return Settings()
