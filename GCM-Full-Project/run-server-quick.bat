@echo off
title GCM Full Server
set "JAVA_HOME=C:\Program Files\Java\jdk-25"
set "PATH=%JAVA_HOME%\bin;%PATH%"
set "MVN=C:\Users\ameer\OneDrive\Desktop\Software Engineering\apache-maven-3.9.11-bin\apache-maven-3.9.11\bin\mvn.cmd"
cd /d "%~dp0"
echo Starting server on port 55556 (no build)...
call "%MVN%" exec:java -Dexec.mainClass="full.server.FullServer"
pause
