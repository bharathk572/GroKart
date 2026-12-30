@echo off
setlocal
cd /d "%~dp0"
if /i "%~1"=="stop" (
    powershell.exe -NoProfile -File scripts\local-mysql.ps1 -Stop
    exit /b
)
title TillMint
echo Starting TillMint...
powershell.exe -NoProfile -File scripts\local-mysql.ps1
if errorlevel 1 goto failed
exit /b 0
:failed
echo Unable to start the store. See the message above.
pause
exit /b 1
