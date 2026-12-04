@echo off
rem Cierra una compilacion anterior que se haya quedado detenida
taskkill /FI "WINDOWTITLE eq INCASA - Creando instalador*" /T /F >nul 2>&1
rem Cierra INCASA de demostracion si esta abierto (se va a reemplazar)
taskkill /IM INCASA.exe /F >nul 2>&1
title INCASA - Creando instalador
cd /d "%~dp0"
del registro.txt 2>nul
powershell -NoProfile -ExecutionPolicy Bypass -Command "& { .\crear-instalador.ps1 *>&1 | ForEach-Object { $_ ; $_ | Out-File -Append -Encoding utf8 .\registro.txt } }"
echo.
echo TERMINADO
exit /b
