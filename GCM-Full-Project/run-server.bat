@echo off
title GCM Full Server
set "JAVA_HOME=C:\Program Files\Java\jdk-25"
set "PATH=%JAVA_HOME%\bin;%PATH%"
set "MVN=C:\Users\ameer\OneDrive\Desktop\Software Engineering\apache-maven-3.9.11-bin\apache-maven-3.9.11\bin\mvn.cmd"
set SCRIPT_DIR=%~dp0
set ROOT=%SCRIPT_DIR%..
echo Building GCM-Prototype...
cd /d "%ROOT%\GCM-Prototype (1)\GCM-Prototype"
call "%MVN%" clean install -q -DskipTests
if errorlevel 1 (
  echo Build failed. Make sure Java 17+ is installed.
  pause
  exit /b 1
)
echo Building GCM-Full-Project...
cd /d "%SCRIPT_DIR%"
call "%MVN%" clean compile -q -DskipTests
if errorlevel 1 (
  echo Build failed.
  pause
  exit /b 1
)
echo Starting server on port 55556...
call "%MVN%" exec:java -Dexec.mainClass="full.server.FullServer"
pause
