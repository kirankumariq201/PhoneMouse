# PhoneMouse

Use an Android phone as a wireless touchpad for a Windows desktop on the same private Wi-Fi. This is the first hardware test build. It supports one-finger cursor movement, adjustable pointer speed and a rightward test move. It cannot click, type, hold a button, transfer files or run remote commands.

**Stop immediately** with **Ctrl+C** in the Windows receiver. The global shortcut **Ctrl+Alt+F10** also works when the receiver confirms registration. Leaving the Android app ends the session.

## Try it on your own devices

Use your own trusted private network. Avoid shared guest Wi-Fi, public networks and port forwarding. You need a Windows PC with Python 3.11 or 3.12 and an Android 10+ phone. Keep your previous project folders intact. The old plain-text receiver is incompatible with this build.

### 1. Get the two builds

Sign in to GitHub. Open each workflow, select a successful run on `main` and scroll down to **Artifacts**. Download the ZIP matching that device.

| Device | Build | What to open |
| --- | --- | --- |
| Windows | [Windows receiver](https://github.com/kirankumariq201/PhoneMouse/actions/workflows/windows.yml) | Extract **PhoneMouse-Windows**, then open `Start-PhoneMouse.cmd` |
| Android | [Android APK](https://github.com/kirankumariq201/PhoneMouse/actions/workflows/build.yml) | Extract **PhoneMouse-Android-debug**, then open `app-debug.apk` |

Artifacts expire after 14 days. A repository maintainer can use **Actions → select workflow → Run workflow → main** for a fresh build. You can also build locally below. Each clean CI build may use a different temporary debug signing key. If Android reports an incompatible update, verify the source before uninstalling only the previous PhoneMouse test app.

### 2. Check the Windows cursor

1. Stop any older receiver with **Ctrl+C**. In File Explorer, right-click the downloaded Windows ZIP and choose **Extract All**. Open the extracted folder and double-click `Start-PhoneMouse.cmd`. Keep the files together.
2. The launcher creates a virtual environment inside that folder, installs the free cryptography dependency on first use and runs tests. The tests simulate input. No administrator mode or additional driver is required. If Windows blocks a download, keep security protection enabled and use the source steps below.
3. Choose **2** and put the cursor near the centre of an ordinary desktop window. It should move right once after two seconds. The exact distance depends on Windows pointer settings. Confirm the movement visually.
4. Open the launcher again. Choose **1**. Select the Wi-Fi IPv4 address shown by `ipconfig` under **Wireless LAN adapter Wi-Fi**. Do not select a VPN or virtual adapter. If a Windows Firewall prompt appears, allow only **Private networks** on your own network. Do not turn off the firewall.
5. Keep the window open. **Waiting for your phone** is normal. The pairing code expires after five minutes, five failed connection attempts, or a single connected session. Never put that code in a GitHub issue, screenshot, message or synced clipboard.

### 3. Pair the phone

1. Use Android Studio's Run button as described below, or download the Android artifact from this repository on the phone. In Files, extract the ZIP and tap `app-debug.apk`. This is a debug build. Only install it if you trust this source. If you allow installation from Files, revoke that permission afterwards. Keep Play Protect enabled.
2. Open **PhoneMouse**. Type the laptop IPv4 address and all eight groups of the code from its window. Spaces are optional. The code uses A–Z and digits 2–7. Letters I and O are valid. Digits 1 and 0 are invalid.
3. Tap **Connect**. Wait for **Connected** on both devices. With the pointer near the middle, tap **Test move →** once. Slide one finger on the pad. Adjust **Pointer speed**.
4. Tap **Disconnect**. Confirm that the receiver exits and the phone no longer moves the cursor. Start the receiver again to pair anew. Rotating the phone, locking it or switching apps can also end a session.

### Troubleshooting

| Symptom | Check |
| --- | --- |
| No such file or directory | Extract the entire ZIP first. Start the launcher from its own folder. For manual commands, open the folder containing `receiver.py` in VS Code. |
| Could not connect | Check both devices are on the same private network. Verify the Wi-Fi IPv4 address, Windows private-network permission and whether the router isolates clients. |
| Pairing rejected | Recheck the code, expiry and device clocks. Restart the receiver to create a new one. |
| Address already in use | Stop the old receiver that uses TCP 5050. |
| Connection works but the pointer stays still | Use a normal desktop window. Move away from the screen edge. Check the local test and receiver messages. Windows can block input into elevated apps or the lock screen. |
| Python is missing | In a VS Code terminal, run `python --version`. If only `py` works, substitute `py -3.12` for the first command below, using your installed version. |

## Build from source

From **Code → Download ZIP → Extract All**, keep the whole project together. A Git clone also works. The Android folder is a standalone project. No edits to your existing Android Studio project are needed.

**Windows** — open the extracted `windows` folder in VS Code. Select **Terminal → New Terminal** and run these PowerShell commands one line at a time.

```powershell
python -m venv .venv
.\.venv\Scripts\python.exe -m pip install --only-binary=:all: -r requirements.txt
.\.venv\Scripts\python.exe -m unittest discover -s . -v
.\.venv\Scripts\python.exe receiver.py --test-mouse
.\.venv\Scripts\python.exe receiver.py --choose
```

**Android** — in Android Studio choose **File → Open**, select the extracted `android` folder containing `settings.gradle.kts`, and let Gradle sync. Use JDK 17 and install Android SDK Platform 35 if requested. Select **Build → Build APK(s)** or use the built-in terminal in `android`.

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
```

The APK is at `android/app/build/outputs/apk/debug/app-debug.apk`. To use **Run**, select your own paired Android device. If you use USB debugging, authorize only your own laptop and turn it off after testing. No debugging is needed for a directly installed test APK.

## Privacy, limits and removal

- Runtime traffic is a direct TLS connection over local TCP port 5050. The app requests network access for this connection. There is no account, advertising, analytics, camera access or cloud relay. First-time builds and dependency setup require internet access.
- Pairing is manual. A short-lived session code authenticates the laptop certificate and the phone holding the code. No device identity or pairing database is retained. Anyone with the current code and network access can try to pair. Keep it private.
- The receiver runs in the foreground. It limits frame size, movement range, message rate, authentication attempts and idle time. It accepts a single session. A local peer could exhaust the pairing attempts. This prototype has not had an independent security review.
- The phone keeps the screen on while connected. No service starts at boot. Full mouse buttons, scrolling, air mouse, discovery, reconnection, Bluetooth and USB modes remain future work.
- To remove, close the receiver, delete its folder including `.venv`, uninstall the Android app and remove only any firewall exception you added exclusively for this test.

See [protocol and test plan](TESTING.md) for validation details and the hardware checklist.
