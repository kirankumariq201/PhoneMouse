# PhoneMouse

Use your Android phone as a Windows touchpad and keyboard over private Wi-Fi or a personal hotspot. Version 0.4 adds a bottom **Keyboard** button, repeating **⌫** and a **Select** mode that lets you lift and swipe again while highlighting a long sentence.

**Upgrading from 0.3? Update both devices.** Stop the old receiver with **Ctrl+C**. Extract the new Windows ZIP into a fresh folder. Open the new `Start-PhoneMouse.cmd` and check that its menu says **0.4 Wi-Fi touchpad**. Install the new APK on the phone. If Android reports a signing conflict, uninstall only the old PhoneMouse debug app before installing the new build. Pair with a fresh code.

## Downloads

**Sign in to GitHub in your browser on each device before tapping its link.** These two ZIPs contain the files for the test. **Code → Download ZIP** gives you the source project instead.

| Device | Download v0.4 | File to open after extraction |
| --- | --- | --- |
| Windows laptop | [Download Windows receiver ZIP](https://github.com/kirankumariq201/PhoneMouse/actions/runs/51935118447/artifacts/17906559997) | `Start-PhoneMouse.cmd` |
| Android phone | [Download Android app ZIP](https://github.com/kirankumariq201/PhoneMouse/actions/runs/51935380624/artifacts/17907451957) | `app-debug.apk` |

These GitHub Actions downloads expire on **9 January 2027**. If a link fails, check that you are signed in, then see [How to get a fresh download](#how-to-get-a-fresh-download).

<details>
<summary>Verify the v0.4 downloads with SHA-256</summary>

If you want to check a file on Windows, open PowerShell in its folder and run `Get-FileHash .\app-debug.apk` or use the ZIP filename. Compare the full value with the corresponding row.

| File | SHA-256 |
| --- | --- |
| Windows ZIP | `5c915476e9528eb6faa9bd0945ee4711bb3c5aecf2f357539e8976d2b03721f3` |
| Android ZIP | `7aaec15a4c9756946848e318d832296f33330441c7d518c329f21368203e46f2` |
| Extracted app-debug.apk | `844f4e42792b5f24a1a27e13b3654ac2a8370960fc5c45a42800f96abce2cb7a` |

</details>

## Quick Notepad test for returning users

1. Install both v0.4 builds. On Windows, choose **1**, pick the Wi-Fi address and pair again. Open a blank Notepad tab. Click in the empty line.
2. Tap **Keyboard** and type a sentence. Hold **⌫** above the keyboard for a second and lift. Confirm deletion stops. Tap **Close**.
3. Move the pointer to the start of the sentence, tap **Select** and swipe twice, lifting your finger in between. Tap **Done**. The text should stay highlighted.
4. Tap **Keyboard → Draft**. Type `Hi తెలుగు 🙂`. Confirm the highlighted text stays unchanged until you tap **Insert**. After insertion, tap **Close**. Rotate the phone and check that you can still move the pointer.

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

Keep the intended Windows window focused. Avoid passwords, sensitive text and command prompts. PhoneMouse sends ordinary input to the foreground desktop, with no knowledge of which field is active. Use a keyboard you trust and check its network, cloud suggestion and learning settings. Language support also depends on the Windows app and installed fonts.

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
| No Keyboard button | Check that both builds say 0.4. Stop the receiver, restart with option **1** and pair again. |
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
