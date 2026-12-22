"""Starts an exam session on the backend and prints the ids the AI service needs.

Usage (from the ai-service folder, venv active):
    python scripts/start_demo_session.py                # uses classroom 1
    python scripts/start_demo_session.py --classroom 2
    python scripts/start_demo_session.py --list-only    # only show what exists
"""
from __future__ import annotations

import argparse
import os
import sys

import httpx
from dotenv import load_dotenv

load_dotenv()

BASE_URL = os.getenv("BACKEND_BASE_URL", "http://localhost:8080").rstrip("/")
EMAIL = os.getenv("PROCTOR_EMAIL", "proctor@invigi.com")
PASSWORD = os.getenv("PROCTOR_PASSWORD", "Proctor@12345")


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--classroom", type=int, default=1, help="classroom id (default 1)")
    parser.add_argument("--list-only", action="store_true", help="do not start anything")
    args = parser.parse_args()

    with httpx.Client(base_url=BASE_URL, timeout=15) as client:
        login = client.post("/api/auth/login", json={"email": EMAIL, "password": PASSWORD})
        if login.status_code != 200:
            print(f"login failed: {login.status_code} {login.text[:200]}")
            return 1
        token = login.json()["data"]["token"]
        headers = {"Authorization": f"Bearer {token}"}

        active = client.get("/api/sessions/active", headers=headers).json()["data"]
        session = None
        for item in active:
            print(f"active session: id={item['id']} classroom={item['classroomName']}")
            if item["classroomId"] == args.classroom:
                session = item

        if session is None and not args.list_only:
            created = client.post("/api/sessions/start", headers=headers, json={"classroomId": args.classroom})
            if created.status_code != 201:
                print(f"could not start session: {created.status_code} {created.text[:300]}")
                return 1
            session = created.json()["data"]
            print(f"started session: id={session['id']} classroom={session['classroomName']}")

        if session is None:
            print("no active session for that classroom (use without --list-only to start one)")
            return 1

        print()
        print(f"SESSION_ID={session['id']}")
        print(f"CLASSROOM_ID={session['classroomId']}")
        cameras = client.get(
            "/api/cameras", params={"classroomId": session["classroomId"], "size": 50}, headers=headers
        ).json()["data"]["content"]
        for camera in cameras:
            print(f"camera: id={camera['id']} name={camera['name']} status={camera['status']}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
