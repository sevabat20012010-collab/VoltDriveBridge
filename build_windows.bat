@echo off
cd /d "%~dp0"
py -3 -m pip install --upgrade pyinstaller
py -3 -m PyInstaller --noconfirm --clean --windowed --name VoltDrive --onefile voltdrive.py
echo.
echo Build finished. See dist\VoltDrive.exe
pause
