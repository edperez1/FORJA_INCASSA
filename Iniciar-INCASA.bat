
@echo off
setlocal
title INCASA - Pesaje en Vivo
powershell.exe -NoProfile -File "%~dp0Iniciar-INCASA.ps1"
if errorlevel 1 pause
