@echo off
chcp 65001 >nul
setlocal
title Invigi - AI Service

cd /d "%~dp0ai-service"
if errorlevel 1 (
    echo [ERROR] The ai-service folder was not found next to this file.
    pause
    exit /b 1
)

if not exist "models\best.pt" (
    echo [ERROR] models\best.pt is missing.
    pause
    exit /b 1
)
if not exist "models\phone_best.pt" (
    echo [ERROR] models\phone_best.pt is missing.
    pause
    exit /b 1
)

set "PY="
py -3.12 -c "import sys" >nul 2>nul
if not errorlevel 1 set "PY=py -3.12"
if not defined PY (
    py -3.11 -c "import sys" >nul 2>nul
    if not errorlevel 1 set "PY=py -3.11"
)
if not defined PY (
    python -c "import sys" >nul 2>nul
    if not errorlevel 1 set "PY=python"
)
if not defined PY (
    echo [ERROR] Python was not found.
    pause
    exit /b 1
)

set "VENV="
if exist ".venv\Scripts\python.exe" set "VENV=.venv"
if not defined VENV if exist "venv\Scripts\python.exe" set "VENV=venv"
if not defined VENV (
    echo No virtual environment found. Creating ai-service\.venv ...
    %PY% -m venv .venv
    if errorlevel 1 (
        echo [ERROR] Could not create the virtual environment.
        pause
        exit /b 1
    )
    set "VENV=.venv"
)

echo Using the environment in %VENV%
call "%VENV%\Scripts\activate.bat"

python -c "import torch, ultralytics, fastapi, uvicorn, cv2" >nul 2>nul
if errorlevel 1 (
    echo.
    echo The Python packages are not installed yet. This can take several minutes.
    python -m pip install --disable-pip-version-check -r requirements.txt
    if errorlevel 1 (
        echo [ERROR] Installing the Python packages failed. Read the message above.
        pause
        exit /b 1
    )
) else (
    echo Packages already installed. Skipping pip.
)

if not exist ".env" (
    copy /y ".env.example" ".env" >nul
    echo Created ai-service\.env from .env.example
)

echo.
echo Starting the AI service on http://127.0.0.1:8000
echo When you see "Uvicorn running", open http://127.0.0.1:8000/docs and press POST /start
echo Do not close this window.
echo.

python -m uvicorn app.main:app --host 127.0.0.1 --port 8000

echo.
echo The AI service stopped. Read the message above.
pause
endlocal
