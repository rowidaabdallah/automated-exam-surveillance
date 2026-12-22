"""A very small IoU tracker, so every student keeps the same id inside a session."""
from __future__ import annotations

from dataclasses import dataclass

from .models import Box


@dataclass
class Track:
    track_id: int
    box: Box
    last_seen: float
    hits: int = 1


class PersonTracker:
    def __init__(self, iou_threshold: float = 0.3, max_missing_seconds: float = 5.0) -> None:
        self.iou_threshold = iou_threshold
        self.max_missing_seconds = max_missing_seconds
        self._tracks: dict[int, Track] = {}
        self._next_id = 1

    def update(self, boxes: list[Box], now: float) -> list[Track]:
        pairs: list[tuple[float, int, int]] = []
        for track_id, track in self._tracks.items():
            for index, box in enumerate(boxes):
                iou = track.box.iou(box)
                if iou >= self.iou_threshold:
                    pairs.append((iou, track_id, index))
        pairs.sort(reverse=True)

        used_tracks: set[int] = set()
        used_boxes: set[int] = set()
        for _, track_id, index in pairs:
            if track_id in used_tracks or index in used_boxes:
                continue
            track = self._tracks[track_id]
            track.box = boxes[index]
            track.last_seen = now
            track.hits += 1
            used_tracks.add(track_id)
            used_boxes.add(index)

        for index, box in enumerate(boxes):
            if index in used_boxes:
                continue
            track_id = self._next_id
            self._next_id += 1
            self._tracks[track_id] = Track(track_id=track_id, box=box, last_seen=now)

        expired = [
            track_id
            for track_id, track in self._tracks.items()
            if now - track.last_seen > self.max_missing_seconds
        ]
        for track_id in expired:
            self._tracks.pop(track_id, None)

        seen = [track for track in self._tracks.values() if track.last_seen == now]
        return sorted(seen, key=lambda track: track.track_id)

    @property
    def active_count(self) -> int:
        return len(self._tracks)
