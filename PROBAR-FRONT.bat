@echo off
cd /d "%~dp0front"
node --test tests/bascula.test.js > "%~dp0pruebas-front.txt" 2>&1
echo FIN >> "%~dp0pruebas-front.txt"
exit
