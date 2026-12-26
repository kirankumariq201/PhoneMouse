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
echo PhoneMouse   /   0.3 Wi-Fi touchpad
echo 1. Start receiver on a private network
echo 2. Test SendInput locally
echo 3. Exit
choice /c 123 /n /m "Choose 1, 2 or 3: "
if errorlevel 3 exit /b 0
if errorlevel 2 (
    "%PY%" receiver.py --test-mouse
) else (
    "%PY%" receiver.py --choose
)
if errorlevel 1 goto fail
pause
exit /b 0
:fail
echo See START-HERE.txt for help. Keep Windows security enabled.
pause
exit /b 1
