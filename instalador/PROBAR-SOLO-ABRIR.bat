@echo off
rem Prueba del instalador como lo usaria un companero, con una base de prueba aparte
taskkill /IM INCASA.exe /F >nul 2>&1
timeout /t 2 /nobreak >nul
rmdir /s /q "%~dp0prueba-datos" 2>nul
rem "%~dp0salida\INCASA-Setup-3.1.0.exe" /VERYSILENT /SUPPRESSMSGBOXES /NORESTART /TASKS="escritorio" /LOG="%~dp0instalacion.log"
echo instalado %ERRORLEVEL% > "%~dp0prueba.txt"
set "INCASA_DATOS=%~dp0prueba-datos"
set "INCASA_PUERTO=8765"
start "" "%LOCALAPPDATA%\Programs\INCASA\INCASA.exe"
exit /b
