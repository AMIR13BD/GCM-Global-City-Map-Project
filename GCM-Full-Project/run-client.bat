@echo off
title GCM Full Client
set "JAVA_HOME=C:\Program Files\Java\jdk-25"
set "PATH=%JAVA_HOME%\bin;%PATH%"
set "MVN=C:\Users\ameer\OneDrive\Desktop\Software Engineering\apache-maven-3.9.11-bin\apache-maven-3.9.11\bin\mvn.cmd"
set SCRIPT_DIR=%~dp0
echo Make sure the SERVER is running in another window (run-server.bat) first.
echo.
echo Starting client (localhost:55556)...
cd /d "%SCRIPT_DIR%"
call "%MVN%" exec:java@client -q
pause
