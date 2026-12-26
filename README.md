<img src="brand/mouse-mobile.svg" width="88" alt="M² logo">

# Mouse Mobile

**Edit Windows documents from your phone.**

Use your Android keyboard to replace a word in a Windows document. Select it with the arrow controls, review your replacement in **Draft** and tap **Insert**. Switch back to the touchpad to point, click and scroll. [Try the Notepad exercise](#quick-notepad-test-for-returning-users) or [compare the editing experience](COMPARISON.md).

**Mouse Mobile 0.7** is the new name for PhoneMouse. Look for the mint **M²** icon on both devices. The GitHub address, Android app ID and QR format are unchanged. [Logo PNG](brand/mouse-mobile.png) · [Vector SVG](brand/mouse-mobile.svg)

**Before typing**, use a trusted private network and keep the QR or manual code secret. The phone verifies the laptop certificate and the receiver requires a one-time pairing secret over TLS 1.2 or 1.3. Use only sample text for testing. Avoid passwords and sensitive documents. [See what the security tests cover](TESTING.md#keyboard-security-check).

**Upgrading from PhoneMouse 0.6?** Close the old receiver, extract the new portable ZIP into a fresh folder and install the new APK. If Android reports a signing conflict, verify the download first. Uninstall only the previous PhoneMouse test app, then install the new APK. Uninstalling clears local app settings.

## Downloads

**Sign in to GitHub in your browser on each device.** For the simplest setup, get the portable ZIP on your laptop and the Android ZIP on your phone. **Code → Download ZIP** is the source project.

| Device | Download v0.7 | File to open after extraction |
| --- | --- | --- |
| Windows laptop | [Portable Windows ZIP](https://github.com/kirankumariq201/PhoneMouse/actions/runs/51940796071/artifacts/17909825617) | `MouseMobile.exe` |
| Android phone | [Android app ZIP](https://github.com/kirankumariq201/PhoneMouse/actions/runs/51940796082/artifacts/17909541378) | `app-debug.apk` |
| Windows with Python (optional) | [Windows source ZIP](https://github.com/kirankumariq201/PhoneMouse/actions/runs/51940796071/artifacts/17909735630) | `Start-MouseMobile.cmd` |

These GitHub Actions downloads expire on **9 January 2027**. If a link fails, check that you are signed in, then see [How to get a fresh download](#how-to-get-a-fresh-download).

<details>
<summary>Verify the v0.7 downloads with SHA-256</summary>

If you want to check a file on Windows, open PowerShell in its folder and run `Get-FileHash .\app-debug.apk` or use the ZIP filename. Compare the full value with the corresponding row.

| File | SHA-256 |
| --- | --- |
| Portable Windows ZIP | `0061e08b3b2e4fec99ad1bc781a41a25759ece2ace602f8f323cc7e257415acd` |
| Extracted MouseMobile.exe | `33d424d185cece73f82e537ee235d74c07ba9d1b855666a5cc72981de4baea95` |
| Android ZIP | `666578260a3be87c91872ab5dcc58221e8ea27e51947cd4dd67788ed8877812e` |
| Extracted app-debug.apk | `423f6083ac6a3c5d176e3e6d1d5748cecdf4abb33eba8f6b18e0ea17e93b330f` |
| Windows source ZIP | `9db298d2088714a21ee2ee425f20aa0b1d0a04a5efb951f8b624b3c6e68be1c0` |

</details>

## Quick Notepad test for returning users

1. [Pair your devices](#first-wi-fi-test) with **Touchpad + keyboard**. Click inside a blank Notepad document.
2. Tap **Keyboard**, type `I like tea` with no trailing space, then tap **Draft** once the input field is empty. Leave the caret after “tea”.
3. In the row above your phone keyboard, leave **Word** selected, turn on **Select** and tap **←** once. Check that “tea” is highlighted. Use **Char** for smaller adjustments if your editor includes a space.
4. Write `coffee` on the phone and tap **Insert**. Check for `I like coffee` on the laptop. Try a second example with `తెలుగు 🙂`.
5. With a new draft on the phone, switch to a separate Windows window and wait a moment. Confirm **Typing paused** appears. Return to the original window, release any modifier keys and tap **Resume**. Check the draft before pressing **Insert**. The app never retries it automatically.
6. Tap **Close**. Rotate the phone and confirm you can still use the touchpad.

## First Wi-Fi test

Use a 64-bit Windows PC and Android 10 or newer. Join the **same trusted private Wi-Fi** or connect the laptop to your phone’s personal hotspot. Avoid guest networks, public Wi-Fi and port forwarding. The portable build includes its runtime. After downloading both packages you can pair without internet access.

### 1. Install the Android app first

1. On the phone, download the **Android app ZIP** above. Open **Files** or **File Manager → Downloads**.
2. Tap the ZIP, choose **Extract** or **Unzip**, open the extracted folder and tap `app-debug.apk`. Choose **Install**. This is a debug build for testing.
3. If Android asks for permission to install apps from this source, allow it only for the file manager you used and only if you trust this build. Turn that permission back off afterwards. Keep Play Protect enabled.
4. Open **Mouse Mobile**. Leave it on **Pair your laptop**. Start the laptop receiver only when you are ready to enter the code.

### 2. Start Mouse Mobile on the laptop

1. Open **File Explorer → Downloads**. Right-click the **portable Windows ZIP → Extract All → Extract**.
2. Open the extracted folder and double-click **MouseMobile.exe**. Keep the **_internal** folder next to it. No administrator rights or driver installation are needed. This test build is unsigned. If Windows blocks it, keep protection enabled and use the [Python source option](#optional-python-launcher).
3. Check **Laptop IPv4 address**. If several addresses appear, press **Windows + R**, type `cmd`, press **Enter** and run `ipconfig`. Choose the address under **Wireless LAN adapter Wi-Fi**. You can also type it. Avoid VPN and virtual adapters.
4. Select **Touchpad + keyboard** for the full controls or **Touchpad only** for pointer input and the four shortcuts. If Windows Firewall prompts, allow only your trusted private network. Keep the firewall on.

### 3. Scan and confirm

1. Keep the QR code private and point the phone only at your own laptop. The QR contains the full one-time pairing secret.
2. In Mouse Mobile on the phone, tap **Scan QR**. Allow the camera only while using the app or for this one use. Fit the whole square and its white border in the preview.
3. Confirm the address matches the laptop and tap **Connect**. The desktop app hides the QR after pairing. Keep both apps running. You can minimize the Windows window.
4. To skip camera access, leave the scanner closed and use the fields below **Or enter manually**. Tap **Connect** once both fields are complete.

| Phone field | Enter from the laptop window |
| --- | --- |
| **Laptop IPv4 address** | Only the dotted number next to **Laptop IPv4**, for example `192.168.1.12`. Use your own address. Omit `(TCP 5050)`. |
| **Pairing code** | All eight groups of four characters, 32 total. Spaces are optional. The code uses A–Z and digits 2–7. Use **Show** to check it privately. |

### 4. Test and disconnect

1. Wait for **Connected** on both devices. Try the [Notepad test](#quick-notepad-test-for-returning-users).
2. Tap **Disconnect** on Android or **Stop and disconnect** on Windows. **Ctrl+Alt+F10** is an emergency stop when shown. The terminal version also accepts **Ctrl+C**.

Each code expires after five minutes of waiting, five unsuccessful connections or one connected session. Switching away from Mouse Mobile or locking the phone can end the session. Rotation should keep the connection and release any active drag. To reconnect, choose the mode again on Windows and scan the fresh QR.

### Optional Python launcher

If you prefer the source version, install Python 3.11 or 3.12 with Tcl/Tk and extract the entire Windows source ZIP. Run **Start-MouseMobile.cmd**. The first run downloads dependencies. Press **5** to open the QR window, **2** to test a single pointer movement locally, **1** for terminal pairing with typing, or **4** for terminal pairing with only the touchpad and four shortcuts. **3** exits.

## Touchpad controls

| To do this | Use the touchpad |
| --- | --- |
| Move the pointer | Slide one finger |
| Left click | Tap once or press **Left** |
| Double-click | Tap twice quickly in the same spot |
| Right click | Tap with two fingers together or press **Right** |
| Scroll down or up | Slide two fingers up or down |
| Drag and drop | Hold one finger still for about half a second, slide, then lift |
| Highlight a long sentence | Move to the start of the text. Tap **Select**, swipe, lift and swipe again. Tap **Done** to release or **Copy** to release and copy. |
| Erase several characters | Hold **⌫**. It sends one Backspace immediately, then repeats after 0.42 seconds. Lift to stop. |
| Change orientation | Turn the phone with auto-rotate enabled or tap **Rotate**. Tap **Auto** to follow your phone settings again. |

Find the four shortcuts in the lower right in portrait and in the right panel in landscape. **Copy** sends Ctrl+C, **Paste** sends Ctrl+V, **Delete** sends the dedicated Delete key and **⌫** sends Backspace. These operate on the active Windows window. Your Windows clipboard stays on the PC. Release physical Ctrl, Alt, Shift and Windows keys before using shortcuts. Start with practice text in Notepad because Delete can remove a selected file in Explorer.

Selection keeps the left mouse button down between swipes. It ends when you press **Done**, press **Copy**, open the keyboard, rotate, disconnect or stop moving for 20 seconds. For a short selection, hold still until the border changes, slide and lift.

## Type with your phone

1. Choose **Touchpad + keyboard** on Windows. After pairing, open a blank **Notepad** document and click inside it.
2. On your phone, tap **Keyboard** at the bottom. In landscape, look below the right-hand controls. Tap **Show keys** if the Android keyboard is hidden.
3. **Live** sends text as your phone keyboard commits it. Some keyboards wait until you choose a suggestion or type a space. Use the **⌫** button above the keyboard for repeat Backspace on Windows. Your phone keyboard's own delete key can edit a word still being composed locally.
4. For predictive typing, swipe typing, Telugu or emoji, tap **Draft** with an empty field. Write and review one line, then tap **Insert**. Switch back with **Go live**. Each insert allows 384 UTF-16 units, so some emoji count as two or more. Very long passages need several inserts.
5. The **Enter** button in Live sends a real Enter to Windows. It can submit a form. The keyboard's own **Done** hides the keys without sending Enter. **Close** discards unsent text and returns to the touchpad.

### Edit without closing your keyboard

The arrow controls edit the Windows document, even in Draft. The phone keyboard edits your draft locally. When the screen is short, swipe the toolbar sideways to find more controls.

| Control | What it does |
| --- | --- |
| **←** and **→** | Move the Windows caret one step. |
| **Word** or **Char** | Tap to switch between whole words and individual arrow steps. Exact boundaries depend on the editor. |
| **Select** | Toggle selection for the arrows. While checked, arrows extend or shrink the highlight. Tap again to move normally. |
| **Copy** | Copy the Windows selection to the Windows clipboard. |
| **Draft → Insert** | Send the reviewed line as a single batch. A successful Windows input acknowledgement clears the draft. |

### What the window check protects

When you tap **Keyboard**, the receiver remembers the current foreground window identity locally. If a check finds a different window, Mouse Mobile pauses. Return to the original window and choose **Resume**. To change the destination, finish or discard your draft, tap **Close**, focus the new document and reopen **Keyboard**.

The check covers the keyboard panel. Touchpad buttons still work in whichever window is active. Windows can change focus between a check and input, and different tabs or fields can share the same window. Check the caret and your last few letters after interruptions. Live input may be dropped. Temporary drafts can be lost if you close the panel or disconnect. Windows input acceptance cannot confirm that an app displayed the text.

Avoid passwords, sensitive text and command prompts. Use a keyboard you trust and check its network, cloud suggestion and learning settings. Language support also depends on the Windows app and installed fonts.

### How to get a fresh download

Open the [Windows builds](https://github.com/kirankumariq201/PhoneMouse/actions/workflows/windows.yml) or [Android builds](https://github.com/kirankumariq201/PhoneMouse/actions/workflows/build.yml). Select the latest successful run on `main` and scroll to **Artifacts**. Click **MouseMobile-Windows-Portable** or **MouseMobile-Android-debug**. The smaller **MouseMobile-Windows** package requires Python.

If all downloads have expired, a maintainer can select **Run workflow → main → Run workflow** on the relevant workflow page. Each new download lasts 14 days. Clean Android builds can use different debug signing keys. If an update is incompatible, verify its source before uninstalling only your earlier PhoneMouse or Mouse Mobile test app. You can also [build from source](#build-from-source).

### Troubleshooting

| Symptom | Check |
| --- | --- |
| No such file or directory | Extract the entire ZIP first. Start the launcher from its own folder. For manual commands, open the folder containing `receiver.py` in VS Code. |
| Could not connect | Check both devices are on the same private network. Verify the Wi-Fi IPv4 address, Windows private-network permission and whether the router isolates clients. |
| Pairing rejected | Recheck the code, expiry and device clocks. Restart the receiver to create a new one. |
| Address already in use | Stop the old receiver that uses TCP 5050. |
| Connection works but the pointer stays still | Use a normal desktop window. Move away from the screen edge. Check the local test and receiver messages. Windows can block input into elevated apps or the lock screen. |
| No Keyboard button | Stop the receiver, choose **Touchpad + keyboard** and pair again. |
| No QR code | Use **MouseMobile.exe** or option **5** in the v0.7 source launcher. Select a mode. |
| Scan fails | Keep all four corners visible and avoid glare. The scanner closes after a minute. Try again or use the manual fields. |
| Typing paused | Return to the original window, release physical Ctrl, Alt, Shift and Windows keys, then tap **Resume**. A closed or unavailable window requires reopening the keyboard. |
| Typing is delayed or words repeat | Try **Draft → Insert** in Notepad. Release modifier keys on the laptop. Some phone keyboards and Windows apps handle composed text differently. |
| Python is missing | In a VS Code terminal, run `python --version`. If only `py` works, substitute `py -3.12` for the first command below, using your installed version. |

## Build from source

From **Code → Download ZIP → Extract All**, keep the whole project together. A Git clone also works. The Android folder is a standalone project. No edits to your existing Android Studio project are needed.

**Windows** — open the extracted `windows` folder in VS Code. Select **Terminal → New Terminal** and run these PowerShell commands one line at a time.

```powershell
python -m venv .venv
.\.venv\Scripts\python.exe -m pip install --only-binary=:all: -r requirements.txt
.\.venv\Scripts\python.exe -m unittest discover -s . -v
.\.venv\Scripts\python.exe receiver.py --test-mouse
.\.venv\Scripts\python.exe receiver.py --choose --keyboard
```

**Android** — in Android Studio choose **File → Open**, select the extracted `android` folder containing `settings.gradle.kts`, and let Gradle sync. Use JDK 17 and install Android SDK Platform 35 if requested. Select **Build → Build APK(s)** or use the built-in terminal in `android`.

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
```

The APK is at `android/app/build/outputs/apk/debug/app-debug.apk`. To use **Run**, select your own paired Android device. If you use USB debugging, authorize only your own laptop and turn it off after testing. No debugging is needed for a directly installed test APK.

## Privacy, limits and removal

- Runtime traffic is a direct TLS connection over local TCP port 5050. Android requests network access for this connection. There is no account, advertising, analytics or cloud relay. First-time builds and source dependency setup require internet access.
- Camera access is optional and requested only for Scan QR. CameraX supplies grayscale frames to a local ZXing decoder. Mouse Mobile does not save photos or upload frames. The Windows QR is generated in memory using Segno. Manual pairing works with camera access denied.
- Both pairing methods use the same short-lived code to authenticate the laptop certificate and the phone holding the code. No device identity or pairing database is retained. Anyone with the current code and network access can try to pair. Keep the QR and code out of screenshots.
- The receiver runs in the foreground. It limits frame size, movement range, message rate, authentication attempts and idle time. It accepts a single session. A local peer could exhaust the pairing attempts. This prototype has not had an independent security review.
- Text goes through the same paired TLS connection. Mouse Mobile does not log typed text, read either clipboard, install a keyboard service or receive input from other phone apps. Drafts are temporary. Windows receives only the fixed actions and validated text. The receiver has no command execution endpoint. A paired device can still type into any focused application, so keep it under your control.
- The phone keeps the screen on while connected. No service starts at boot. Air mouse, discovery, reconnection, Bluetooth and USB modes remain future work.
- To remove, close the receiver, delete its folder including `.venv`, uninstall the Android app and remove only any firewall exception you added exclusively for this test.

See [protocol and test plan](TESTING.md) for validation details and the hardware checklist.
