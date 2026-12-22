"""Cut every student out of a video so they can be sorted into behaviour classes."""
from __future__ import annotations

import argparse
from pathlib import Path

import cv2

ROOT = Path(__file__).resolve().parents[1]
MODELS = ROOT / "models"


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("video")
    parser.add_argument("--out", default=str(ROOT / "training" / "behaviour" / "_unsorted"))
    parser.add_argument("--every", type=int, default=15)
    parser.add_argument("--min-height", type=int, default=80)
    args = parser.parse_args()

    from ultralytics import YOLO

    out = Path(args.out)
    out.mkdir(parents=True, exist_ok=True)
    person = YOLO(str(MODELS / "yolov8n.pt"))
    capture = cv2.VideoCapture(args.video)
    if not capture.isOpened():
        raise SystemExit(f"cannot open {args.video}")

    index = 0
    saved = 0
    while True:
        ok, frame = capture.read()
        if not ok:
            break
        if index % args.every == 0:
            height, width = frame.shape[:2]
            result = person.predict(frame, classes=[0], conf=0.35, verbose=False)[0]
            for n, box in enumerate(result.boxes.xyxy.cpu().numpy()):
                x1, y1, x2, y2 = [int(v) for v in box]
                if y2 - y1 < args.min_height:
                    continue
                pad = 12
                crop = frame[max(0, y1 - pad):min(height, y2 + pad), max(0, x1 - pad):min(width, x2 + pad)]
                if crop.size == 0:
                    continue
                name = f"{Path(args.video).stem}_{index:06d}_{n}.jpg"
                cv2.imwrite(str(out / name), crop)
                saved += 1
        index += 1
    capture.release()
    print(f"saved {saved} crops to {out}")


if __name__ == "__main__":
    main()
