# Protocol and test plan

## Connection

The receiver binds to loopback by default. Use `--choose` or `--host` with the Windows adapter's private IPv4 address for a real phone. The app accepts numeric RFC 1918 addresses only. The receiver listens for one foreground session on TCP 5050. There is no automatic network scan.

Each receiver launch generates a fresh P-256 key and self-signed certificate using the Python cryptography package. The TLS context loads an encrypted temporary key file. The temporary directory is removed before listening. The code displayed in Windows consists of the following parts, encoded separately as unpadded RFC 4648 Base32.

| Characters | Content |
| --- | --- |
| 1–24 | First 15 bytes of SHA-256 of the leaf certificate DER |
| 25–32 | Five random bytes encoded as eight characters for this session |

The user transfers the code directly between their own screens. The Android client validates the pin and certificate dates before sending the last eight characters through TLS 1.2 or 1.3. The receiver compares the secret with a constant-time comparison. On a failed handshake, check the code and clocks. Never bypass the certificate check. The phone does not persist the code to app storage. The terminal may retain it in scrollback even after it expires.

## Messages

One JSON object per UTF-8 line, at most 512 bytes before LF. The first object contains `type` (auth), `token` and `protocol` (pad4). The receiver replies with `{"status":"kbd4"}` only for a v0.4 session where the Windows user chose option 1 or passed `--keyboard`. Otherwise it replies with `{"status":"pad4"}` and rejects text and Enter. Protocol pad3 clients retain only touchpad and shortcut support. Earlier clients that omit the protocol receive `{"status":"ok"}` and remain restricted to movement and heartbeat. The remaining messages share a strictly increasing positive integer sequence number below 2^63.

```json
{"type":"move","seq":1,"dx":43,"dy":-12}
{"type":"action","seq":2,"name":"left"}
{"type":"scroll","seq":3,"steps":-2}
{"type":"ping","seq":4}
{"type":"text","seq":5,"data":"SGk="}
{"type":"action","seq":6,"name":"enter"}
```

The receiver accepts left, right, down, up, copy, paste, delete and backspace, plus enter when typing is enabled. Scroll accepts nonzero integer wheel steps from −6 to +6. The action limiter allows 18/s with a burst of 12. Each repeated Backspace is an independent press and release. During a drag, only motion, heartbeat and release are accepted. The receiver sends a left-button release in the session cleanup path if the socket fails, times out or is stopped while dragging.

Text frames carry Base64 of UTF-8 inside TLS. The last two example frames require typing permission. The receiver checks the encoded size (384 characters), decoded length (1–96 Unicode code points), UTF-8 validity, control characters and line separators. The Android client caps each insert at 384 UTF-16 units and queues all chunks together. Each chunk has at most 96 UTF-16 units and preserves surrogate pairs. A text bucket allows 192 code points/s with a burst of 512. Very rapid large inserts can end the session. Windows sends one batch of Unicode key events per chunk without reading or changing the clipboard. No delivery acknowledgement or replay is attempted if the link fails.

The receiver accepts only integer movements from −200 to 200 on each axis. It sends `{"status":"pong"}` for a ping. There are no per-move acknowledgements. The app coalesces motion samples, caps pending travel and sends a heartbeat roughly once each second. The receiver has a four-second frame deadline and a token bucket allowing 120 frames per second with bursts of 24. These are design limits. Actual speed and latency require measurements on hardware.

## Automated checks

- Windows CI runs Python unit tests, including a TLS loopback test, keyboard opt-in checks, text validation, Unicode event batches, drag release and rate limits. The native ABI test substitutes a recording function for SendInput, so it cannot move the runner's mouse.
- Android CI runs Kotlin JVM tests, including successful and rejected connections to a Python fixture on loopback. The fixture records movement, buttons, scrolling and the four named shortcuts, Telugu, emoji and Enter without injecting local input. A second session verifies that typing can be disabled. Gesture tests cover tap count, two-finger contact, drag cancellation, repeat timing, selection across strokes, safe text chunking and queue ordering. The remaining tests check address validation, pairing format, certificate encoding and fractional motion.
- To run fixture tests locally, install `windows/requirements.txt` into the Python environment on PATH. Set `PHONEMOUSE_FIXTURE` to the absolute path to `tests/fixture.py` before starting Gradle. Without this variable, the four integration cases skip locally.

## Hardware acceptance

Record observations without IP addresses, codes or screenshots of the pairing screen.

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
- [ ] Disconnect Wi-Fi during a drag and check the button releases after the receiver timeout.
- [ ] Disconnect, switch apps and interrupt Wi-Fi in separate sessions. Confirm the receiver closes and stale commands never replay.
- [ ] Test Ctrl+C and the registered Ctrl+Alt+F10 shortcut in separate sessions. The old code must not reconnect.
- [ ] Compare 5 minutes connected idle, 5 minutes moving the cursor and 5 minutes typing with consistent brightness. Record Windows Task Manager CPU and memory for Python, Android battery usage and any lag or lost input. Repeat before making performance claims.

The earlier standalone SetCursorPos experiment does not verify this SendInput or phone-to-PC path.
