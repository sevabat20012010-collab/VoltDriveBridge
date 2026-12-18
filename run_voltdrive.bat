@echo off
cd /d "%~dp0"
py -3 voltdrive.py
if errorlevel 1 pause
