@echo off
setlocal
cd /d "%~dp0"
if not exist ".venv\Scripts\python.exe" (
    echo Setting up PhoneMouse in this folder. No administrator access is needed.
    python -m venv .venv
    if errorlevel 1 goto fail
)
set "PY=.venv\Scripts\python.exe"
"%PY%" -c "import cryptography" >nul 2>&1
if errorlevel 1 (
    echo Downloading the free cryptography dependency from PyPI for first use...
    "%PY%" -m pip install --disable-pip-version-check --only-binary=:all: -r requirements.txt
    if errorlevel 1 goto fail
)
"%PY%" -m unittest discover -b -s . -p test_receiver.py
if errorlevel 1 goto fail
echo.
echo PhoneMouse   /   0.5 Wi-Fi touchpad
echo 1. Start touchpad + keyboard on a private network
echo 2. Test SendInput locally
echo 3. Exit
echo 4. Start touchpad + four shortcuts only
choice /c 1234 /n /m "Choose 1, 2, 3 or 4: "
if errorlevel 5 goto fail
if errorlevel 4 (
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
