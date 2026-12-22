"""Frame sampling, person tracking, thresholds, dedupe and posting to the backend."""
from __future__ import annotations

import base64
import logging
import threading
import time

import cv2
import numpy as np

from .backend_client import BackendClient, local_timestamp
from .config import Settings
from .models import Box, ModelBundle
from .tracker import PersonTracker, Track

logger = logging.getLogger(__name__)


class DecisionEngine:
    """Turns raw model output into backend detections, with thresholds and dedupe."""

    def __init__(self, settings: Settings, backend: BackendClient, session_id: int, camera_id: int) -> None:
        self.settings = settings
        self.backend = backend
        self.session_id = session_id
        self.camera_id = camera_id
        self._last_alert: dict[tuple[str, str], float] = {}
        self._streaks: dict[int, tuple[str, int]] = {}
        self.events: list[dict] = []

    # ------------------------------------------------------------------ helpers
    def _dedupe_ok(self, object_type: str, tracking_id: str, now: float) -> bool:
        key = (object_type.lower(), tracking_id)
        last = self._last_alert.get(key)
        if last is not None and now - last < self.settings.alert_dedupe_seconds:
            return False
        self._last_alert[key] = now
        return True

    def _report(
        self,
        *,
        stage: str,
        object_type: str,
        confidence: float,
        tracking_id: str,
        box: Box | None,
        post: bool,
        timestamp: str | None = None,
        frame: np.ndarray | None = None,
    ) -> dict | None:
        now = time.monotonic()
        if not self._dedupe_ok(object_type, tracking_id, now):
            logger.debug("dedupe: %s / %s skipped", object_type, tracking_id)
            return None

        stamp = timestamp or local_timestamp()
        event = {
            "stage": stage,
            "objectType": object_type,
            "confidence": round(float(confidence), 4),
            "trackingId": tracking_id,
            "timestamp": stamp,
            "box": box.as_list() if box is not None else None,
        }
        frame_b64, box_norm = self._frame_payload(frame, box)
        if post and self.settings.post_detections:
            result = self.backend.send_detection(
                session_id=self.session_id,
                camera_id=self.camera_id,
                tracking_id=tracking_id,
                object_type=object_type,
                confidence=confidence,
                timestamp=stamp,
                frame=frame_b64,
                box=box_norm,
            )
            event.update(result)
        self.events.append(event)
        del self.events[:-200]
        return event

    def _frame_payload(
        self, frame: np.ndarray | None, box: Box | None
    ) -> tuple[str | None, list[float] | None]:
        if frame is None:
            return None, None
        height, width = frame.shape[:2]
        if width <= 0 or height <= 0:
            return None, None
        image = frame
        scale = min(1.0, 960.0 / float(width))
        if scale < 1.0:
            image = cv2.resize(frame, (int(width * scale), int(height * scale)), interpolation=cv2.INTER_AREA)
        ok, buffer = cv2.imencode(".jpg", image, [int(cv2.IMWRITE_JPEG_QUALITY), 72])
        if not ok:
            return None, None
        encoded = base64.b64encode(buffer.tobytes()).decode("ascii")
        normalized: list[float] | None = None
        if box is not None:
            normalized = [
                round(max(0.0, min(1.0, box.x1 / width)), 5),
                round(max(0.0, min(1.0, box.y1 / height)), 5),
                round(max(0.0, min(1.0, box.x2 / width)), 5),
                round(max(0.0, min(1.0, box.y2 / height)), 5),
            ]
        return encoded, normalized

    # ------------------------------------------------------------------ stages
    def observe_phone(
        self,
        box: Box,
        tracking_id: str,
        post: bool = True,
        frame: np.ndarray | None = None,
    ) -> dict | None:
        return self._report(
            stage="phone",
            object_type=self.settings.phone_object_type,
            confidence=box.confidence,
            tracking_id=tracking_id,
            box=box,
            post=post,
            frame=frame,
        )

    def observe_behaviour(
        self,
        track_id: int,
        label: str,
        confidence: float,
        box: Box,
        post: bool = True,
        frame: np.ndarray | None = None,
    ) -> dict | None:
        s = self.settings
        if label.strip().lower() == s.normal_class.lower() or confidence < s.behaviour_confidence:
            self._streaks.pop(track_id, None)
            return None

        previous_label, count = self._streaks.get(track_id, ("", 0))
        count = count + 1 if previous_label == label else 1
        self._streaks[track_id] = (label, count)
        if count < s.behaviour_consecutive:
            logger.debug("behaviour %s on person-%s: %s/%s", label, track_id, count, s.behaviour_consecutive)
            return None

        self._streaks[track_id] = (label, 0)
        object_type = s.behaviour_type_map.get(label.strip().lower(), label.strip())
        return self._report(
            stage="behaviour",
            object_type=object_type,
            confidence=confidence,
            tracking_id=f"person-{track_id}",
            box=box,
            post=post,
            frame=frame,
        )


def crop_box(frame: np.ndarray, box: Box, margin: float = 0.05) -> np.ndarray | None:
    height, width = frame.shape[:2]
    pad_x = box.width * margin
    pad_y = box.height * margin
    x1 = max(0, int(box.x1 - pad_x))
    y1 = max(0, int(box.y1 - pad_y))
    x2 = min(width, int(box.x2 + pad_x))
    y2 = min(height, int(box.y2 + pad_y))
    if x2 - x1 < 16 or y2 - y1 < 16:
        return None
    return frame[y1:y2, x1:x2]


def owner_track(phone: Box, tracks: list[Track]) -> Track | None:
    """Which student is holding / closest to this phone."""
    best: Track | None = None
    best_overlap = 0.0
    for track in tracks:
        overlap = phone.intersection(track.box) / max(phone.area, 1.0)
        if overlap > best_overlap:
            best, best_overlap = track, overlap
    if best is not None and best_overlap >= 0.2:
        return best

    nearest: Track | None = None
    nearest_distance = float("inf")
    px, py = phone.center
    for track in tracks:
        cx, cy = track.box.center
        distance = ((px - cx) ** 2 + (py - cy) ** 2) ** 0.5
        if distance < nearest_distance and distance < 1.5 * max(track.box.height, 1.0):
            nearest, nearest_distance = track, distance
    return nearest


class CameraWorker(threading.Thread):
    """One thread per camera: read frames, sample ~2 fps, run both model stages."""

    def __init__(
        self,
        settings: Settings,
        models: ModelBundle,
        engine: DecisionEngine,
        source: int | str,
        camera_id: int,
    ) -> None:
        super().__init__(daemon=True, name=f"camera-{camera_id}")
        self.settings = settings
        self.models = models
        self.engine = engine
        self.source = source
        self.camera_id = camera_id
        self._stop_event = threading.Event()
        self.frames_read = 0
        self.frames_analyzed = 0
        self.persons_seen = 0
        self.started_at = time.time()
        self.last_frame_at: float | None = None
        self.last_error: str | None = None
        self.running = False
        self.finished = False
        self._is_local_file = isinstance(source, str) and not source.lower().startswith(
            ("rtsp://", "rtmp://", "http://", "https://", "udp://")
        )

    def stop(self) -> None:
        self._stop_event.set()

    def _open(self):
        capture = cv2.VideoCapture(self.source)
        if not capture.isOpened():
            self.last_error = f"cannot open video source: {self.source!r}"
            logger.error(self.last_error)
            return None
        return capture

    def run(self) -> None:  # noqa: C901 - the loop is linear and readable
        s = self.settings
        capture = self._open()
        if capture is None:
            return

        self.running = True
        tracker = PersonTracker(max_missing_seconds=s.track_max_missing_seconds)
        frame_interval = 1.0 / max(s.sample_fps, 0.1)
        next_sample = 0.0
        next_behaviour = 0.0

        file_fps = capture.get(cv2.CAP_PROP_FPS) or 25.0
        if not 0 < file_fps <= 240:
            file_fps = 25.0
        frame_period = 1.0 / file_fps if (self._is_local_file and s.playback_realtime) else 0.0
        next_frame_at = time.monotonic()
        logger.info(
            "camera %s started on %r (file=%s, realtime=%s, loop=%s)",
            self.camera_id,
            self.source,
            self._is_local_file,
            bool(frame_period),
            s.loop_video,
        )

        try:
            while not self._stop_event.is_set():
                if frame_period:
                    wait = next_frame_at - time.monotonic()
                    if wait > 0:
                        time.sleep(min(wait, frame_period))
                    next_frame_at += frame_period

                ok, frame = capture.read()
                if not ok:
                    if isinstance(self.source, int):
                        time.sleep(0.2)
                        continue
                    if not s.loop_video:
                        self.finished = True
                        logger.info("finished video %r (LOOP_VIDEO=false)", self.source)
                        break
                    logger.info("end of file %r, rewinding", self.source)
                    capture.set(cv2.CAP_PROP_POS_FRAMES, 0)
                    next_frame_at = time.monotonic()
                    time.sleep(0.05)
                    continue

                self.frames_read += 1
                self.last_frame_at = time.time()
                now = time.monotonic()
                if now < next_sample:
                    continue
                next_sample = now + frame_interval

                try:
                    tracks = tracker.update(self.models.detect_persons(frame), now)
                    self.persons_seen = len(tracks)
                    self._run_phone_stage(frame, tracks)
                    if now >= next_behaviour:
                        next_behaviour = now + s.behaviour_interval_seconds
                        self._run_behaviour_stage(frame, tracks)
                    self.frames_analyzed += 1
                except Exception as exc:  # keep the stream alive, report the problem
                    self.last_error = f"{type(exc).__name__}: {exc}"
                    logger.exception("frame processing failed")
        finally:
            capture.release()
            self.running = False
            logger.info("camera %s stopped", self.camera_id)

    def _run_phone_stage(self, frame: np.ndarray, tracks: list[Track]) -> None:
        for phone in self.models.detect_phones(frame):
            owner = owner_track(phone, tracks)
            tracking_id = f"person-{owner.track_id}" if owner else "frame"
            self.engine.observe_phone(phone, tracking_id, frame=frame)

    def _run_behaviour_stage(self, frame: np.ndarray, tracks: list[Track]) -> None:
        for track in tracks:
            crop = crop_box(frame, track.box)
            if crop is None:
                continue
            label, confidence, _ = self.models.classify(crop)
            self.engine.observe_behaviour(track.track_id, label, confidence, track.box, frame=frame)

    def status(self) -> dict:
        uptime = max(time.time() - self.started_at, 1e-6)
        return {
            "camera_id": self.camera_id,
            "source": str(self.source),
            "running": self.running,
            "finished": self.finished,
            "loop_video": self.settings.loop_video,
            "frames_read": self.frames_read,
            "frames_analyzed": self.frames_analyzed,
            "analyzed_fps": round(self.frames_analyzed / uptime, 2),
            "persons_in_last_frame": self.persons_seen,
            "last_frame_at": self.last_frame_at,
            "last_error": self.last_error,
            "session_id": self.engine.session_id,
        }


def analyze_media(
    settings: Settings,
    models: ModelBundle,
    engine: DecisionEngine,
    source: int | str,
    max_frames: int = 20,
    post: bool = False,
) -> dict:
    """Run both stages over an image or a video file and return what was found."""
    capture = cv2.VideoCapture(source)
    if not capture.isOpened():
        raise ValueError(f"cannot open media: {source!r}")

    fps = capture.get(cv2.CAP_PROP_FPS) or 25.0
    if fps <= 0 or fps > 240:
        fps = 25.0
    step = max(1, int(round(fps / max(settings.sample_fps, 0.1))))
    behaviour_every = max(1, int(round(settings.behaviour_interval_seconds * settings.sample_fps)))

    tracker = PersonTracker(max_missing_seconds=settings.track_max_missing_seconds)
    detections: list[dict] = []
    analyzed = 0
    index = 0
    now = time.monotonic()

    try:
        while analyzed < max_frames:
            ok, frame = capture.read()
            if not ok:
                break
            if index % step != 0:
                index += 1
                continue
            now = time.monotonic()
            tracks = tracker.update(models.detect_persons(frame), now)
            for phone in models.detect_phones(frame):
                owner = owner_track(phone, tracks)
                event = engine.observe_phone(
                    phone, f"person-{owner.track_id}" if owner else "frame", post=post, frame=frame
                )
                if event:
                    detections.append(event)
            if analyzed % behaviour_every == 0:
                for track in tracks:
                    crop = crop_box(frame, track.box)
                    if crop is None:
                        continue
                    label, confidence, _ = models.classify(crop)
                    event = engine.observe_behaviour(
                        track.track_id, label, confidence, track.box, post=post, frame=frame
                    )
                    if event:
                        detections.append(event)
            analyzed += 1
            index += 1
    finally:
        capture.release()

    return {"frames_analyzed": analyzed, "detections": detections}
