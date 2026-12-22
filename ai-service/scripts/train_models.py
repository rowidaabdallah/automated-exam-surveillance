"""Fine-tune the behaviour classifier or the phone detector on your own footage."""
from __future__ import annotations

import argparse
import shutil
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
MODELS = ROOT / "models"
TRAINING = ROOT / "training"


def keep_old(name: str) -> None:
    target = MODELS / name
    backup = MODELS / name.replace(".pt", ".old.pt")
    if target.exists() and not backup.exists():
        shutil.copy2(target, backup)


def train_behaviour(epochs: int, imgsz: int) -> None:
    from ultralytics import YOLO

    data = TRAINING / "behaviour"
    if not data.is_dir():
        sys.exit(f"missing folder: {data}")
    keep_old("best.pt")
    model = YOLO(str(MODELS / "best.pt"))
    result = model.train(
        data=str(data), epochs=epochs, imgsz=imgsz, device="cpu",
        project=str(TRAINING / "runs"), name="behaviour", exist_ok=True,
    )
    shutil.copy2(Path(result.save_dir) / "weights" / "best.pt", MODELS / "best.pt")
    print(f"new classifier written to {MODELS / 'best.pt'} (old one kept as best.old.pt)")


def train_phone(epochs: int, imgsz: int) -> None:
    from ultralytics import YOLO

    data = TRAINING / "phone" / "data.yaml"
    if not data.is_file():
        sys.exit(f"missing file: {data}")
    keep_old("phone_best.pt")
    model = YOLO(str(MODELS / "phone_best.pt"))
    result = model.train(
        data=str(data), epochs=epochs, imgsz=imgsz, device="cpu",
        project=str(TRAINING / "runs"), name="phone", exist_ok=True,
    )
    shutil.copy2(Path(result.save_dir) / "weights" / "best.pt", MODELS / "phone_best.pt")
    print(f"new detector written to {MODELS / 'phone_best.pt'} (old one kept as phone_best.old.pt)")


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("target", choices=["behaviour", "phone"])
    parser.add_argument("--epochs", type=int, default=40)
    parser.add_argument("--imgsz", type=int, default=224)
    args = parser.parse_args()
    if args.target == "behaviour":
        train_behaviour(args.epochs, args.imgsz)
    else:
        train_phone(args.epochs, 640 if args.imgsz == 224 else args.imgsz)


if __name__ == "__main__":
    main()
