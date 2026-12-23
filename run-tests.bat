@echo off
setlocal
cd /d "%~dp0"
echo ============================================
echo   Invigi - running the unit tests
echo ============================================
echo.

if not exist "backend\src\test" (
  echo [!] backend\src\test is missing.
  echo     Extract Invigi-Unit-Tests.zip into this folder first.
  echo.
  pause
  exit /b 1
)

echo [1/2] Backend - JUnit
echo --------------------------------------------
cd /d "%~dp0backend"
call mvnw.cmd test
if errorlevel 1 (
  echo.
  echo [!] The backend tests did not pass, or Maven/JDK is not installed.
  echo     Read the message above.
) else (
  echo.
  echo [ok] Backend finished.
)
echo.

echo [2/2] AI service - pytest
echo --------------------------------------------
cd /d "%~dp0ai-service"
python -m pip install -q pytest
python -m pytest -q
if errorlevel 1 (
  echo.
  echo [!] The AI tests did not pass, or Python is not on PATH.
) else (
  echo.
  echo [ok] AI service finished.
)
echo.
echo ============================================
echo   Done. The numbers you want are the
echo   "Tests run:" line and the "passed" line.
echo ============================================
pause
