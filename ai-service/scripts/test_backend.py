"""Quick check of the AI key + session + camera wiring, without loading any model.

Usage:
    python scripts/test_backend.py --session 2 --camera 1
"""
from __future__ import annotations

import argparse
import os
from datetime import datetime

import httpx
from dotenv import load_dotenv

load_dotenv()

BASE_URL = os.getenv("BACKEND_BASE_URL", "http://localhost:8080").rstrip("/")
API_KEY = os.getenv("AI_API_KEY", "invigi-ai-secret-key-change-me")


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--session", type=int, default=int(os.getenv("SESSION_ID", "0")))
    parser.add_argument("--camera", type=int, default=int(os.getenv("CAMERA_ID", "1")))
    parser.add_argument("--object-type", default=os.getenv("PHONE_OBJECT_TYPE", "mobile phone"))
    parser.add_argument("--confidence", type=float, default=0.91)
    args = parser.parse_args()

    payload = {
        "sessionId": args.session,
        "cameraId": args.camera,
        "trackingId": "test-1",
        "objectType": args.object_type,
        "confidence": args.confidence,
        "timestamp": datetime.now().astimezone().replace(tzinfo=None).isoformat(timespec="seconds"),
    }
    print("POST", f"{BASE_URL}/api/ai/detections", payload)
    response = httpx.post(
        f"{BASE_URL}/api/ai/detections",
        json=payload,
        headers={"X-AI-Key": API_KEY},
        timeout=15,
    )
    print(response.status_code, response.text)
    return 0 if response.status_code == 201 else 1


if __name__ == "__main__":
    raise SystemExit(main())
