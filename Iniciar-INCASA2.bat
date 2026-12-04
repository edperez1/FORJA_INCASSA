@echo off
setlocal
title INCASA 2 - Pesaje en Vivo
powershell.exe -NoProfile -File "%~dp0Iniciar-INCASA.ps1" -VersionNueva
if errorlevel 1 pause
