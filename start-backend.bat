@echo off
chcp 65001 >nul
title Invigi - Backend
cd /d "%~dp0backend"
if errorlevel 1 (
    echo [ERROR] The backend folder was not found next to this file.
    pause
    exit /b 1
)
echo Starting the backend. Wait until you see: Started InvigiApplication
echo The first run can take a few minutes while Maven downloads what it needs.
echo Do not close this window.
echo.
where mvn >nul 2>nul
if errorlevel 1 (
    call mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=h2"
) else (
    call mvn spring-boot:run "-Dspring-boot.run.profiles=h2"
)
echo.
echo The backend stopped. Read the message above.
pause
