@echo off
title GCM App
set "JAVA_HOME=C:\Program Files\Java\jdk-25"
set "PATH=%JAVA_HOME%\bin;%PATH%"
set "MVN=C:\Users\ameer\OneDrive\Desktop\Software Engineering\apache-maven-3.9.11-bin\apache-maven-3.9.11\bin\mvn.cmd"
cd /d "%~dp0"
echo Make sure the server is running (START.bat or run-server.bat).
echo Opening GCM window...
call "%MVN%" javafx:run
pause
