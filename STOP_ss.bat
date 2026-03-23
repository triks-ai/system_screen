@echo off
chcp 65001 >nul

cd /d "%~dp0"

echo [System Monitor] Stopping monitor servers...

:: Kill python processes running our bluetooth server
powershell -NoProfile -ExecutionPolicy Bypass -Command ^
  "$procs = Get-CimInstance Win32_Process | Where-Object { ($_.Name -ieq 'python.exe' -or $_.Name -ieq 'pythonw.exe') -and $_.CommandLine -and $_.CommandLine -like '*pc_monitor*main.py*' }; if ($procs) { foreach ($p in $procs) { try { Stop-Process -Id $p.ProcessId -Force -ErrorAction Stop | Out-Null; Write-Host ('[System Monitor] Stopped PID=' + $p.ProcessId) } catch {} } } else { Write-Host '[System Monitor] No old servers found.' }"

:: Kill OHM UI to remove tray icon (only if it was started)
taskkill /IM OpenHardwareMonitor.exe /F >nul 2>&1

echo [System Monitor] Done.
timeout /t 3 /nobreak >nul
