# Protocol and test plan

## Connection

The receiver binds to loopback by default. Use `--choose` or `--host` with the Windows adapter's private IPv4 address for a real phone. The app accepts numeric RFC 1918 addresses only. The receiver listens for one foreground session on TCP 5050. There is no automatic network scan.

Each pairing session generates a fresh P-256 key and self-signed certificate using the Python cryptography package. The TLS context loads an encrypted temporary key file. The temporary directory is removed before listening. The code displayed in Windows consists of the following parts, encoded separately as unpadded RFC 4648 Base32.

| Characters | Content |
| --- | --- |
| 1–24 | First 15 bytes of SHA-256 of the leaf certificate DER |
| 25–32 | Five random bytes encoded as eight characters for this session |

The user transfers the code directly between their own screens. The Android client validates the pin and certificate dates before sending the last eight characters through TLS 1.2 or 1.3. The receiver compares the secret with a constant-time comparison. On a failed handshake, check the code and clocks. Never bypass the certificate check. The phone does not persist the code to app storage. The terminal may retain it in scrollback even after it expires.

### Keyboard security check

Run `python -m unittest discover -s windows -v` from the project root with the receiver dependencies installed. The test `test_keyboard_requires_tls_and_pairing_before_input` starts a loopback receiver with a recording callback. It sends the same harmless edit and text frames through four paths.

| Connection | Expected result |
| --- | --- |
| Plain TCP | Reject before command handling |
| TLS with no pairing message | Reject |
| TLS with an incorrect secret | Reject |
| TLS with the session pin verified by the client and the correct secret | Deliver “Hi” once |

The first three attempts must leave **all** input callbacks untouched. This checks authentication and encryption enforcement in the receiver. It does not exercise the physical phone, the real Windows desktop, or an external network. Keep the QR code and secret off recordings and out of bug reports.

## QR transfer

Mouse Mobile 0.7 keeps the network protocol and QR prefix used by PhoneMouse 0.6. The QR carries exactly `PHONEMOUSE:1:<private IPv4>:<32 uppercase Base32 characters>`. The scanner rejects other versions, extra fields, web links, noncanonical addresses and malformed codes. The app asks for confirmation after decoding. It uses a fixed TCP port and the same certificate check and token as manual pairing. Anyone able to photograph a live QR may be able to pair, so keep the screen private.

The portable app packages Python, tkinter, cryptography and Segno. Build on Windows from the `windows` folder after installing requirements with Python 3.12.

```powershell
python -m pip install --only-binary=:all: pyinstaller==6.22.3
python -m PyInstaller --clean --noconfirm --onedir --noupx --windowed --name MouseMobile --icon mouse-mobile.ico --add-data "mark.png:." desktop.py
Copy-Item START-HERE.txt dist/MouseMobile/
Start-Process -FilePath .\dist\MouseMobile\MouseMobile.exe -ArgumentList '--self-test' -PassThru -Wait
```

The self-test expects exit code zero. It opens a hidden window, generates an ephemeral certificate, displays and clears a QR image in the widget tree, then exits. It does not start a network listener, register the emergency shortcut or send Windows input.

## Messages

Send one JSON object per UTF-8 line, with a 512-byte limit before LF. The first object contains `type` (auth), `token` and `protocol` (pad5). A Windows session started with option 1 or `--keyboard` responds with `{"status":"kbd5"}` and raises the authenticated line limit to 1,600 bytes. Option 4 responds with `{"status":"pad5"}` and rejects all keyboard panel commands. Older pad3 and pad4 clients retain touchpad and four shortcut support. Clients that omit the protocol receive `{"status":"ok"}` and remain restricted to movement and heartbeat. The remaining messages share a strictly increasing positive integer sequence number below 2^63.

```json
{"type":"move","seq":1,"dx":43,"dy":-12}
{"type":"action","seq":2,"name":"left"}
{"type":"scroll","seq":3,"steps":-2}
{"type":"ping","seq":4}
{"type":"edit","seq":5,"name":"open"}
{"type":"edit","seq":6,"name":"select_word_left"}
{"type":"text","seq":7,"data":"SGk="}
{"type":"edit","seq":8,"name":"enter"}
{"type":"edit","seq":9,"name":"close"}
```

The touchpad accepts left, right, down, up, copy, paste, delete and backspace. Scroll accepts nonzero integer wheel steps from −6 to +6. The action limiter allows 18/s with a burst of 12. Each repeated Backspace is an independent press and release. During a drag, only motion, heartbeat and release are accepted. The receiver sends a left-button release in the session cleanup path if the socket fails, times out or is stopped while dragging.

Keyboard mode requires an explicit `open`. It captures the current foreground window handle, owning process ID and thread ID locally. Every text and editing command rechecks that identity, as does each heartbeat. The fixed editing commands cover arrows by character or word, with and without selection, plus copy, backspace and enter. All commands except heartbeat, text and edits are rejected while the keyboard is open. A missing or changed window or held modifier pauses input. After a pause, the original window must be foreground and the user must tap Resume. Close releases the binding. No window title or document text is read from the PC.

The receiver replies to each keyboard command with `applied` or `paused`. Draft clears only after a successful reply. Live clears on enqueue to keep the phone keyboard responsive. There is no automatic replay after a failure. Recheck the last edit after an interruption. Acceptance by SendInput cannot guarantee a target app displayed the intended text. This check cannot distinguish tabs, fields or documents in a window, or prevent a focus change between the check and injection. It does not restrict the touchpad or replace trust in the paired device.

Text frames carry Base64 of UTF-8 inside TLS. The receiver checks encoded length (at most 1,536 characters), decoded size (1–384 UTF-16 units), UTF-8 validity, control characters and line separators. One insert fits in one frame and one Windows Unicode event batch. A text bucket allows 192 code points/s with a burst of 512. Very rapid large inserts can end the session.

The receiver accepts only integer movements from −200 to 200 on each axis. It sends `{"status":"pong"}` for a ping. There are no per-move acknowledgements. The app coalesces motion samples, caps pending travel and sends a heartbeat roughly once each second. The receiver has a four-second frame deadline and a token bucket allowing 120 frames per second with bursts of 24. These are design limits. Actual speed and latency require measurements on hardware.

## Automated checks

For [the 0.7 test build](https://github.com/kirankumariq201/PhoneMouse/commit/8a67207b072cd41a95c88bcc7389ab6cb21ed28d), the [Windows run](https://github.com/kirankumariq201/PhoneMouse/actions/runs/51940796071) passed 25 tests and the packaged receiver self-test. The [Android run](https://github.com/kirankumariq201/PhoneMouse/actions/runs/51940796082) passed 24 JVM tests with none skipped and verified the debug APK signature. The hardware checklist below is still open.

- Windows CI runs Python unit tests, including a TLS loopback test, keyboard opt-in checks, text validation, Unicode event batches, drag release and rate limits. The native ABI test substitutes a recording function for SendInput, so it cannot move the runner's mouse.
- Android CI runs Kotlin JVM tests, including successful and rejected connections to a Python fixture on loopback. It checks movement, buttons, scrolling, shortcuts, Telugu, emoji, maximum-size drafts, Enter, disabled typing and a simulated window change with explicit resume. Gesture and editing tests cover taps, drag cancellation, repeat timing, multi-stroke selection, arrow mappings, line limits and queue ordering.
- Android CI also decodes grayscale QR pixels from the Python encoder at four rotations and checks invalid payloads. These tests cannot reproduce glare, camera focus or phone-specific permission dialogs.
- To run fixture tests locally, install `windows/requirements.txt` into the Python environment on PATH. Set `PHONEMOUSE_FIXTURE` to the absolute path to `tests/fixture.py` before starting Gradle. Without this variable, the six integration cases skip locally.

## Hardware acceptance

Record observations without IP addresses, codes or screenshots of the pairing screen.

- [ ] Extract the portable ZIP on a Windows PC without Python and launch MouseMobile.exe. Check the M² icon, status text and readable sizing at 100%, 125% and 150% display scaling.
- [ ] Test a real QR with the phone upright and sideways. Verify the camera indicator turns off after scan, cancel, timeout and leaving the app. Decline camera access and confirm manual pairing works.
- [ ] Cancel the address confirmation. Check that the laptop keeps waiting. Connect, then check that the QR disappears. Stop, start again and verify the code has changed.
- [ ] Test the emergency stop in two consecutive sessions. Check both the private Wi-Fi and personal hotspot paths.
- [ ] Local Windows SendInput test moves right once on a normal desktop.
- [ ] Wrong pairing code fails with no cursor movement.
- [ ] Correct code pairs over a private LAN. Finger direction matches movement.
- [ ] Try slow, fine movements and a long swipe at low and high speed.
- [ ] Rotate in both directions and try Rotate / Auto while connected. Confirm speed and session persist. Confirm a drag ends safely during rotation.
- [ ] In a scratch document, check single, double and right click, scrolling and text selection by drag. Test Copy, Paste, Delete and Backspace on disposable text.
- [ ] Hold **⌫** for two seconds, lift and check that deletion stops. Repeat with rotation and with the keyboard open. Confirm ordinary taps delete one character.
- [ ] Place the cursor at the first letter, tap **Select**, make two separate swipes, tap **Done** and move away. Verify only the desired text stays selected. Test **Copy** while selecting and the 20-second idle release.
- [ ] In Notepad, use **Keyboard** and type a sentence in Live. Confirm composition and spacing, check **Enter** once and hide the IME with its Done key. Try **Show keys** and **Close** in both orientations. Closing must not insert a draft.
- [ ] With an empty field, select **Draft**. Test suggestions and swipe typing, then insert "Hi తెలుగు 🙂" once. Test the Android keyboard's own Backspace with both pending and committed text.
- [ ] Restart with Windows option **4**, pair and confirm typing is unavailable while the touchpad and shortcuts still work.
- [ ] In two separate Notepad windows, try switching windows while typing or holding Backspace. Confirm a pause, zero text sent to the second window, no replay, and that a draft survives the pause. Verify Resume works only in the original window.
- [ ] Test word and character navigation, selection and Copy, including in landscape with the IME open. Check the last selected space in each Windows editor. Record trial results using the [comparison exercises](COMPARISON.md).
- [ ] Disconnect Wi-Fi during a drag and check the button releases after the receiver timeout.
- [ ] Disconnect, switch apps and interrupt Wi-Fi in separate sessions. Confirm the receiver closes and stale commands never replay.
- [ ] Test Ctrl+C and the registered Ctrl+Alt+F10 shortcut in separate sessions. The old code must not reconnect.
- [ ] Compare 5 minutes connected idle, 5 minutes moving the cursor and 5 minutes typing with consistent brightness. Record Windows Task Manager CPU and memory for Python, Android battery usage and any lag or lost input. Repeat before making performance claims.

The earlier standalone SetCursorPos experiment does not verify this SendInput or phone-to-PC path.
