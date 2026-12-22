@echo off
chcp 65001 >nul
title Invigi - Frontend
cd /d "%~dp0frontend"
if errorlevel 1 (
    echo [ERROR] The frontend folder was not found next to this file.
    pause
    exit /b 1
)
if not exist node_modules (
    echo First run: installing the npm packages, this can take a few minutes.
    call npm install
    if errorlevel 1 (
        echo [ERROR] npm install failed. Read the message above.
        pause
        exit /b 1
    )
)
if not exist .env copy /y .env.example .env >nul
echo.
echo Starting the frontend on http://localhost:5173
echo Open localhost:5173 (not 127.0.0.1) in the browser.
echo Do not close this window.
echo.
call npm run dev -- --port 5173 --strictPort
echo.
echo The frontend stopped. Read the message above.
pause
