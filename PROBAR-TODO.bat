@echo off
title INCASA - Pruebas
cd /d "%~dp0backend"
set "JAVA_HOME=C:\Users\ervin\AppData\Local\Programs\Eclipse Adoptium\jdk-25.0.3.9-hotspot"
set "PATH=%JAVA_HOME%\bin;%PATH%"
call "C:\Users\ervin\AppData\Local\Programs\Apache\apache-maven-3.10.0\bin\mvn.cmd" -B test > "%~dp0pruebas-backend.txt" 2>&1
cd /d "%~dp0front"
node --test tests/bascula.test.js > "%~dp0pruebas-front.txt" 2>&1
echo FIN >> "%~dp0pruebas-front.txt"
exit
