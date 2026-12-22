"""Request/response models for the FastAPI app."""
from __future__ import annotations

from typing import Any

from pydantic import BaseModel, Field


class StartRequest(BaseModel):
    source: str | None = Field(default=None, description='Override VIDEO_SOURCE for this run')
    session_id: int | None = None
    camera_id: int | None = None


class StopRequest(BaseModel):
    camera_id: int | None = None


class AnalyzeRequest(BaseModel):
    path: str | None = Field(default=None, description='Image/video path, RTSP URL or webcam index')
    post: bool = Field(default=False, description='Send the findings to the backend')
    session_id: int | None = None
    camera_id: int | None = None
    max_frames: int = Field(default=20, ge=1, le=600)


class DetectionOut(BaseModel):
    stage: str
    objectType: str
    confidence: float
    trackingId: str
    timestamp: str
    box: list[float] | None = None
    ok: bool | None = None
    status: int | None = None
    message: str | None = None
    alertCreated: bool | None = None
    alertId: int | None = None
    duplicateSuppressed: bool | None = None


class AnalyzeResponse(BaseModel):
    source: str
    frames_analyzed: int
    posted: bool
    detections: list[DetectionOut]
    models: dict[str, Any]
