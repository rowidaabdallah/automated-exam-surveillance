"""Loads the three YOLO models once and wraps the calls we need."""
from __future__ import annotations

import logging
import threading
import time
from dataclasses import dataclass

import numpy as np

from .config import Settings

logger = logging.getLogger(__name__)


@dataclass
class Box:
    x1: float
    y1: float
    x2: float
    y2: float
    confidence: float = 0.0

    @property
    def width(self) -> float:
        return max(0.0, self.x2 - self.x1)

    @property
    def height(self) -> float:
        return max(0.0, self.y2 - self.y1)

    @property
    def area(self) -> float:
        return self.width * self.height

    @property
    def center(self) -> tuple[float, float]:
        return (self.x1 + self.x2) / 2.0, (self.y1 + self.y2) / 2.0

    def as_list(self) -> list[float]:
        return [round(v, 1) for v in (self.x1, self.y1, self.x2, self.y2)]

    def intersection(self, other: "Box") -> float:
        w = min(self.x2, other.x2) - max(self.x1, other.x1)
        h = min(self.y2, other.y2) - max(self.y1, other.y1)
        if w <= 0 or h <= 0:
            return 0.0
        return w * h

    def iou(self, other: "Box") -> float:
        inter = self.intersection(other)
        union = self.area + other.area - inter
        return inter / union if union > 0 else 0.0


class ModelBundle:
    """Holds the phone detector, the person detector and the behaviour classifier.

    Models are loaded once at startup. Every inference call goes through one lock so
    several camera threads cannot use the same torch model at the same time.
    """

    def __init__(self, settings: Settings) -> None:
        self.settings = settings
        self.phone = None
        self.person = None
        self.behaviour = None
        self.phone_names: dict[int, str] = {}
        self.behaviour_names: dict[int, str] = {}
        self.loaded_at: str | None = None
        self.load_error: str | None = None
        self._lock = threading.Lock()

    # ------------------------------------------------------------------ loading
    def load(self) -> None:
        from ultralytics import YOLO

        s = self.settings
        phone_path = s.model_path(s.phone_model)
        behaviour_path = s.model_path(s.behaviour_model)
        person_path = self._ensure_person_weights(s.model_path(s.person_model))

        for path, label in ((phone_path, "phone"), (behaviour_path, "behaviour"), (person_path, "person")):
            if not path.exists():
                raise FileNotFoundError(f"{label} model not found: {path.resolve()}")

        self.phone = YOLO(str(phone_path))
        self.behaviour = YOLO(str(behaviour_path))
        self.person = YOLO(str(person_path))

        self.phone_names = dict(self.phone.names)
        self.behaviour_names = dict(self.behaviour.names)
        self.loaded_at = time.strftime("%Y-%m-%dT%H:%M:%S")
        logger.info(
            "models loaded | phone=%s (%s) | behaviour=%s (%s) | person=%s",
            phone_path.name,
            self.phone.task,
            behaviour_path.name,
            self.behaviour.task,
            person_path.name,
        )

    def _ensure_person_weights(self, path):
        """yolov8n.pt (COCO person detector) is downloaded once, ~6 MB."""
        if path.exists():
            return path
        from ultralytics.utils.downloads import attempt_download_asset

        logger.info("downloading %s once (~6 MB) ...", path.name)
        path.parent.mkdir(parents=True, exist_ok=True)
        downloaded = attempt_download_asset(str(path))
        return path if downloaded is None else type(path)(downloaded)

    # ---------------------------------------------------------------- inference
    def detect(self, model, frame: np.ndarray, conf: float, imgsz: int, classes=None) -> list[Box]:
        with self._lock:
            result = model.predict(
                frame, conf=conf, imgsz=imgsz, classes=classes, verbose=False
            )[0]
        boxes: list[Box] = []
        for box in result.boxes:
            coords = box.xyxy[0].tolist()
            boxes.append(Box(float(coords[0]), float(coords[1]), float(coords[2]), float(coords[3]), float(box.conf[0])))
        return boxes

    def detect_phones(self, frame: np.ndarray) -> list[Box]:
        return self.detect(self.phone, frame, conf=self.settings.phone_confidence, imgsz=640)

    def detect_persons(self, frame: np.ndarray) -> list[Box]:
        # class 0 of COCO is "person"
        return self.detect(self.person, frame, conf=self.settings.person_confidence, imgsz=640, classes=[0])

    def classify(self, crop: np.ndarray) -> tuple[str, float, dict[str, float]]:
        with self._lock:
            result = self.behaviour.predict(crop, imgsz=224, verbose=False)[0]
        probs = np.asarray(result.probs.data.cpu()).ravel()
        index = int(probs.argmax())
        label = self.behaviour_names.get(index, str(index))
        scores = {self.behaviour_names.get(i, str(i)): float(p) for i, p in enumerate(probs)}
        return label, float(probs[index]), scores

    # ------------------------------------------------------------------- status
    def describe(self) -> dict:
        return {
            "loaded": self.phone is not None and self.behaviour is not None and self.person is not None,
            "error": self.load_error,
            "loaded_at": self.loaded_at,
            "phone": {
                "path": str(self.settings.model_path(self.settings.phone_model)),
                "task": getattr(self.phone, "task", None),
                "classes": [self.phone_names[k] for k in sorted(self.phone_names)],
            },
            "behaviour": {
                "path": str(self.settings.model_path(self.settings.behaviour_model)),
                "task": getattr(self.behaviour, "task", None),
                "classes": [self.behaviour_names[k] for k in sorted(self.behaviour_names)],
            },
            "person": {
                "path": str(self.settings.model_path(self.settings.person_model)),
                "task": getattr(self.person, "task", None),
                "classes": ["person"],
            },
            "device": self.settings.device,
        }
