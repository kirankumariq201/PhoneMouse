# PhoneMouse

**Point, select and rewrite from your phone.** PhoneMouse turns Android into a Windows touchpad and keyboard over private Wi-Fi or a personal hotspot. Highlight words without dragging, review a replacement with your usual phone keyboard and insert it into your document. No PhoneMouse account, ads or clipboard sync.

Version 0.5 adds word and character editing, a pause when the active Windows window changes, and confirmation from the receiver before an inserted draft clears. See [how it compares with seven alternatives](COMPARISON.md).

**Upgrading from 0.4? Update both devices.** Stop the old receiver with **Ctrl+C**. Extract the new Windows ZIP into a fresh folder. Open the new `Start-PhoneMouse.cmd` and check that its menu says **0.5 Wi-Fi touchpad**. Install the new APK on the phone. If Android reports a signing conflict, uninstall only the old PhoneMouse debug app before installing the new build. Pair with a fresh code. The 0.5 receiver limits older phones running the 0.4 app to touchpad and four shortcuts.

## Downloads

**Sign in to GitHub in your browser on each device before tapping its link.** These two ZIPs contain the files for the test. **Code → Download ZIP** gives you the source project instead.

| Device | Download v0.5 | File to open after extraction |
| --- | --- | --- |
| Windows laptop | [Download Windows receiver ZIP](https://github.com/kirankumariq201/PhoneMouse/actions/runs/51937500485/artifacts/17908171533) | `Start-PhoneMouse.cmd` |
| Android phone | [Download Android app ZIP](https://github.com/kirankumariq201/PhoneMouse/actions/runs/51937758444/artifacts/17908271699) | `app-debug.apk` |

These GitHub Actions downloads expire on **9 January 2027**. If a link fails, check that you are signed in, then see [How to get a fresh download](#how-to-get-a-fresh-download).

<details>
<summary>Verify the v0.5 downloads with SHA-256</summary>

If you want to check a file on Windows, open PowerShell in its folder and run `Get-FileHash .\app-debug.apk` or use the ZIP filename. Compare the full value with the corresponding row.

| File | SHA-256 |
| --- | --- |
| Windows ZIP | `6cf27391a20cf7bef3377730544343f0d26607c1602846f0306472603147459d` |
| Android ZIP | `37df4239867efa8e6bb1fe7be3ef91a9a914eeca267d05e573ff5982c93e1285` |
| Extracted app-debug.apk | `98cdf5c1efabf432d605db556c451f22f1787ab0b3b57722d4b14c84230e17ef` |

</details>

## Quick Notepad test for returning users

1. Install both v0.5 builds. On Windows, choose **1**, pick the Wi-Fi address and pair again. Click inside a blank Notepad document.
2. Tap **Keyboard**, type `I like tea` with no trailing space, then tap **Draft** once the input field is empty. Leave the caret after “tea”.
3. In the row above your phone keyboard, leave **Word** selected, turn on **Select** and tap **←** once. Check that “tea” is highlighted. Use **Char** for smaller adjustments if your editor includes a space.
4. Write `coffee` on the phone and tap **Insert**. Check for `I like coffee` on the laptop. Try a second example with `తెలుగు 🙂`.
5. With a new draft on the phone, switch to a separate Windows window and wait a moment. Confirm **Typing paused** appears. Return to the original window, release any modifier keys and tap **Resume**. Check the draft before pressing **Insert**. The app never retries it automatically.
6. Tap **Close**. Rotate the phone and confirm you can still use the touchpad.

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
3. A terminal opens. Wait for setup and the automated tests to finish. At **Choose 1, 2, 3 or 4**, centre your pointer, press **2** once and take your hand off the touchpad. You should see one rightward movement after two seconds. This checks Windows alone.
4. At **Press any key to continue**, press a key to close the window. If the cursor stayed still, see [Troubleshooting](#troubleshooting) before pairing.

### 3. Start the Windows receiver

1. Double-click **Start-PhoneMouse.cmd** again. Press **1** to allow touchpad, shortcuts and keyboard for this session. Choose **4** if you only want the touchpad and four shortcuts. Pair only a phone you control. Anyone controlling a paired phone can interact with your active window.
2. If you see multiple addresses, press **Windows + R**, type `cmd`, press **Enter** and run `ipconfig`. Look for **IPv4 Address** under **Wireless LAN adapter Wi-Fi**. In the PhoneMouse window, enter the matching list number or the address itself, then press **Enter**. Avoid VPN and virtual adapters.
3. If Windows Firewall prompts you, allow only **Private networks** on your own network. Keep the firewall enabled.
4. Leave the terminal open. **Waiting for your phone** means it is ready. The **Laptop IPv4** and **Pairing code** lines supply the two values for the phone. Keep the code private and out of screenshots.

### 4. Connect and test on the phone

| Phone field | Enter from the laptop terminal |
| --- | --- |
| **Laptop IPv4 address** | Only the dotted number next to **Laptop IPv4**, for example `192.168.1.12`. Use your own address. Omit `(TCP 5050)`. |
| **Pairing code** | All eight groups of four characters, 32 total. Spaces are optional. The code uses A–Z and digits 2–7. Use **Show** to check it privately. |

1. Tap **Connect**. Wait for **Connected** on both devices.
2. Open a blank Notepad document on Windows. Type a few practice words on the laptop. Slide one finger on the large pad and try the gestures below. Adjust **Speed** to taste.
3. Tap **Disconnect** to finish. For an emergency stop, press **Ctrl+C** in the Windows receiver window, or **Ctrl+Alt+F10** if the window confirms that shortcut is active.

Each code expires after five minutes of waiting, five unsuccessful connections or one connected session. Switching away from PhoneMouse or locking the phone can end the session. Rotation should keep the connection and release any active drag. For a new code, stop any running receiver and repeat step 3.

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

1. Use option **1** on the Windows launcher. After pairing, open a blank **Notepad** document on Windows and click inside it.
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

When you tap **Keyboard**, the receiver remembers the current foreground window identity locally. If a check finds a different window, PhoneMouse pauses. Return to the original window and choose **Resume**. To change the destination, finish or discard your draft, tap **Close**, focus the new document and reopen **Keyboard**.

The check covers the keyboard panel. Touchpad buttons still work in whichever window is active. Windows can change focus between a check and input, and different tabs or fields can share the same window. Check the caret and your last few letters after interruptions. Live input may be dropped. Temporary drafts can be lost if you close the panel or disconnect. Windows input acceptance cannot confirm that an app displayed the text.

Avoid passwords, sensitive text and command prompts. Use a keyboard you trust and check its network, cloud suggestion and learning settings. Language support also depends on the Windows app and installed fonts.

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
| No Keyboard button | Check that both builds say 0.5. Stop the receiver, restart with option **1** and pair again. |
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

- Runtime traffic is a direct TLS connection over local TCP port 5050. The app requests network access for this connection. There is no account, advertising, analytics, camera access or cloud relay. First-time builds and dependency setup require internet access.
- Pairing is manual. A short-lived session code authenticates the laptop certificate and the phone holding the code. No device identity or pairing database is retained. Anyone with the current code and network access can try to pair. Keep it private.
- The receiver runs in the foreground. It limits frame size, movement range, message rate, authentication attempts and idle time. It accepts a single session. A local peer could exhaust the pairing attempts. This prototype has not had an independent security review.
- Text goes through the same paired TLS connection. PhoneMouse does not log typed text, read either clipboard, install a keyboard service or receive input from other phone apps. Drafts are temporary. Windows receives only the fixed actions and validated text. The receiver has no command execution endpoint. A paired device can still type into any focused application, so keep it under your control.
- The phone keeps the screen on while connected. No service starts at boot. Air mouse, discovery, reconnection, Bluetooth and USB modes remain future work.
- To remove, close the receiver, delete its folder including `.venv`, uninstall the Android app and remove only any firewall exception you added exclusively for this test.

See [protocol and test plan](TESTING.md) for validation details and the hardware checklist.
