@echo off
chcp 65001 >nul

cd /d "%~dp0"
echo [System Monitor] Working directory: %cd%

set "OHM_PATH=%~dp0OHM\OpenHardwareMonitor.exe"
tasklist /FI "IMAGENAME eq OpenHardwareMonitor.exe" 2>NUL | find /I /N "OpenHardwareMonitor.exe" >NUL
if %ERRORLEVEL% neq 0 (
  if exist "%OHM_PATH%" (
    echo [System Monitor] Starting OpenHardwareMonitor minimized for CPU temp...
    start "" /min "%OHM_PATH%"
    timeout /t 2 >nul
  )
)

set "PYTHON=python"
where python >nul 2>&1
if %ERRORLEVEL% neq 0 (
  set "PYTHON=py"
  where py >nul 2>&1
  if %ERRORLEVEL% neq 0 (
    echo [System Monitor] Error: Python python/py not found in PATH.
    pause
    exit /b
  )
)

if exist "venv\Scripts\activate.bat" goto VENV_READY
echo [System Monitor] Creating venv...
"%PYTHON%" -m venv venv

:VENV_READY
echo [System Monitor] Activating venv...
call venv\Scripts\activate.bat

echo [System Monitor] Checking python dependencies...
python -c "import wmi" >nul 2>&1
if %ERRORLEVEL% neq 0 python -m pip install -r pc_monitor\requirements.txt

echo [System Monitor] Starting Python server...
python -u pc_monitor\main.py --system-screen

echo [!] Server stopped.
pause
