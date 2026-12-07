@echo off
cd /d "%~dp0"
call gradlew.bat :neoforge:runClient
if errorlevel 1 pause
