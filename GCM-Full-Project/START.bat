@echo off
title GCM - Starting...
set "SCRIPT_DIR=%~dp0"
cd /d "%SCRIPT_DIR%"

echo.
echo ============================================
echo   GCM Project - Double-click to run
echo ============================================
echo.

netstat -an 2>nul | findstr ":55556.*LISTENING" >nul
if %errorlevel% equ 0 (
  echo Server already running on port 55556. Skipping server start.
  echo Running CLIENT now...
  echo.
  goto runclient
)

echo Step 1: Opening SERVER in another window...
echo         Keep that window open. You can minimize it.
echo.
start "GCM Server" cmd /k "cd /d "%SCRIPT_DIR%" && run-server.bat"

echo Step 2: Waiting for server to build and start (up to 60 sec)...
timeout /t 60 /nobreak >nul

:runclient
echo.
echo Step 3: Opening GCM app (GUI)...
echo.
call run-gui.bat
