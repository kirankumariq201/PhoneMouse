@echo off
setlocal
cd /d "%~dp0"
if not exist ".venv\Scripts\python.exe" (
    echo Setting up Mouse Mobile in this folder. No administrator access is needed.
    python -m venv .venv
    if errorlevel 1 goto fail
)
set "PY=.venv\Scripts\python.exe"
"%PY%" -c "import cryptography, segno" >nul 2>&1
if errorlevel 1 (
    echo Downloading the free receiver dependencies from PyPI for first use...
    "%PY%" -m pip install --disable-pip-version-check --only-binary=:all: -r requirements.txt
    if errorlevel 1 goto fail
)
"%PY%" -m unittest discover -b -s . -p test_receiver.py
if errorlevel 1 goto fail
echo.
echo Mouse Mobile   /   0.7 Wi-Fi touchpad
echo 5. Open QR pairing window
echo 1. Start touchpad + keyboard on a private network
echo 2. Test SendInput locally
echo 3. Exit
echo 4. Start touchpad + four shortcuts only
choice /c 12345 /n /m "Choose 5 for QR, or 1, 2, 3 or 4: "
if errorlevel 6 goto fail
if errorlevel 5 (
    "%PY%" desktop.py
) else if errorlevel 4 (
    "%PY%" receiver.py --choose
) else if errorlevel 3 (
    exit /b 0
) else if errorlevel 2 (
    "%PY%" receiver.py --test-mouse
) else if errorlevel 1 (
    "%PY%" receiver.py --choose --keyboard
) else (
    exit /b 0
)
if errorlevel 1 goto fail
pause
exit /b 0
:fail
echo See START-HERE.txt for help. Keep Windows security enabled.
pause
exit /b 1
