# PhoneMouse

Move your Windows cursor by sliding one finger across your Android phone. This first Wi-Fi test build includes a touchpad, a pointer speed slider and a test button. Clicks, scrolling and air mouse are still in development.

## Downloads

**Sign in to GitHub in your browser on each device before tapping its link.** These two ZIPs contain the files for the test. **Code → Download ZIP** gives you the source project instead.

| Device | Download v0.2 | File to open after extraction |
| --- | --- | --- |
| Windows laptop | [Download Windows receiver ZIP](https://github.com/kirankumariq201/PhoneMouse/actions/runs/51879743915/artifacts/17885420677) | `Start-PhoneMouse.cmd` |
| Android phone | [Download Android app ZIP](https://github.com/kirankumariq201/PhoneMouse/actions/runs/51880340085/artifacts/17885821349) | `app-debug.apk` |

These GitHub Actions downloads expire on **9 January 2027**. If a link fails, check that you are signed in, then see [How to get a fresh download](#how-to-get-a-fresh-download).

## First Wi-Fi test

Use a Windows PC with Python 3.11 or 3.12 and an Android 10+ phone. Connect both to the **same trusted private Wi-Fi**. Avoid guest networks, public Wi-Fi and port forwarding. You can leave VS Code and Android Studio closed. The first Windows setup needs internet access to install a free dependency.

### 1. Install the Android app first

1. On the phone, download the **Android app ZIP** above. Open **Files** or **File Manager → Downloads**.
2. Tap the ZIP, choose **Extract** or **Unzip**, open the extracted folder and tap `app-debug.apk`. Choose **Install**. This is a debug build for testing.
3. If Android asks for permission to install apps from this source, allow it only for the file manager you used and only if you trust this build. Turn that permission back off afterwards. Keep Play Protect enabled.
4. Open **PhoneMouse**. Leave it on **Pair your laptop**. Start the laptop receiver only when you are ready to enter the code.

### 2. Check that Windows can move the pointer

1. Stop any old receiver using **Ctrl+C** in its terminal. On the laptop, press **Windows + E → Downloads**. Right-click the **Windows receiver ZIP → Extract All → Extract**.
2. In the extracted folder, double-click **Start-PhoneMouse.cmd**. If extensions are hidden, it may appear as **Start-PhoneMouse**. Keep all six files together. No administrator mode or extra driver is needed.
3. A terminal opens. Wait for setup and the automated tests to finish. At **Choose 1, 2 or 3**, centre your pointer, press **2** once and take your hand off the touchpad. You should see one rightward movement after two seconds. This checks Windows alone.
4. At **Press any key to continue**, press a key to close the window. If the cursor stayed still, see [Troubleshooting](#troubleshooting) before pairing.

### 3. Start the Windows receiver

1. Double-click **Start-PhoneMouse.cmd** again. This time press **1** at the menu. This starts the receiver so the phone can connect.
2. If you see multiple addresses, press **Windows + R**, type `cmd`, press **Enter** and run `ipconfig`. Look for **IPv4 Address** under **Wireless LAN adapter Wi-Fi**. In the PhoneMouse window, enter the matching list number or the address itself, then press **Enter**. Avoid VPN and virtual adapters.
3. If Windows Firewall prompts you, allow only **Private networks** on your own network. Keep the firewall enabled.
4. Leave the terminal open. **Waiting for your phone** means it is ready. The **Laptop IPv4** and **Pairing code** lines supply the two values for the phone. Keep the code private and out of screenshots.

### 4. Connect and test on the phone

| Phone field | Enter from the laptop terminal |
| --- | --- |
| **Laptop IPv4 address** | Only the dotted number next to **Laptop IPv4**, for example `192.168.1.12`. Use your own address. Omit `(TCP 5050)`. |
| **Pairing code** | All eight groups of four characters, 32 total. Spaces are optional. The code uses A–Z and digits 2–7. Use **Show** to check it privately. |

1. Tap **Connect**. Wait for **Connected** on both devices.
2. Put the laptop pointer near the middle. On the phone, tap **Test move →** once. The laptop pointer should move right. Slide one finger on the large pad, then adjust **Pointer speed**.
3. Tap **Disconnect** to finish. For an emergency stop, press **Ctrl+C** in the Windows receiver window, or **Ctrl+Alt+F10** if the window confirms that shortcut is active.

Each code expires after five minutes of waiting, five unsuccessful connections or one connected session. Switching apps, locking or rotating the phone may end the session. For a new code, stop any running receiver and repeat step 3.

### How to get a fresh download

Open the [Windows builds](https://github.com/kirankumariq201/PhoneMouse/actions/workflows/windows.yml) or [Android builds](https://github.com/kirankumariq201/PhoneMouse/actions/workflows/build.yml). Select the latest successful run on `main` and scroll to **Artifacts**. Click **PhoneMouse-Windows** or **PhoneMouse-Android-debug**.

If all downloads have expired, a maintainer can select **Run workflow → main → Run workflow** on the relevant workflow page. Each new download lasts 14 days. Clean Android builds can use different debug signing keys. If an update is incompatible, verify its source before uninstalling only the previous PhoneMouse test app. You can also [build from source](#build-from-source).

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
