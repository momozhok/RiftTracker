@echo off
cd /d "%~dp0"
call kotlin.bat run --no-compose-hot-reload
if errorlevel 1 pause
