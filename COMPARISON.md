# Can I finish an edit with just my phone?

PhoneMouse is for people who have a Windows screen in front of them and would rather type on their phone than carry a separate keyboard and mouse. The v0.5 experiment is simple. Can someone fix a few words in a document using a familiar mobile keyboard, even when another window interrupts them?

## What competing products already do

Checked on 26 December 2026. These are published capabilities from the developers and their store listings. They do not establish how well a feature works on any particular device. A feature absent from these pages may still be available.

| Product | Documented strengths | What to compare on the same PC |
| --- | --- | --- |
| [Remote Mouse](https://www.remotemouse.net/) · [Android listing](https://play.google.com/store/apps/details?id=com.hungrybolo.remotemouseandroid&hl=en_IN) | Multilingual input, gestures, gyroscope mouse, voice typing and clipboard sync. Google Play lists ads and in-app purchases. | How many steps does it take to correct a word and return to pointing? |
| [Unified Remote](https://www.unifiedremote.com/features) | Free mouse, keyboard, media controls, password protection and encryption. The developer lists automatic server detection and offers additional remotes in the full version. | How long from opening the app to the first usable click? |
| [WiFi Mouse](https://wifimouse.necta.us/) | Multi-touch, drag and drop, keyboard shortcuts, voice input and app controls. A PC server is required. | How precise is selection in a long sentence? |
| [Monect](https://www.monect.com/) | Custom game layouts, screen mirroring, annotation and remote desktop control. | How much setup does a simple text edit require? |
| [KDE Connect](https://github.com/KDE/kdeconnect-android) | Encrypted Wi-Fi input, touchpad, keyboard, file sharing, clipboard and notification integration. | Compare local typing with optional sharing features switched off. |
| [Bluetooth Keyboard & Mouse by Appground](https://play.google.com/store/apps/details?id=io.appground.blek&hl=en&gl=IN) | Direct Bluetooth input without a PC server on compatible devices. Includes a multi-touch trackpad and optional features. | Will the phone pair reliably and produce the exact desired Telugu text? |
| [Mousedroid](https://github.com/darusc/Mousedroid) | Android touchpad, keyboard and numpad, with Wi-Fi, Bluetooth and USB via ADB. | Compare Wi-Fi setup and editing. Leave USB debugging off. |

## Our bet

PhoneMouse combines movement by word or character, a selection toggle, mobile drafts and a check on the destination window. The Windows receiver compares a local handle, process ID and thread ID. It sends a status back without sending a window title, screenshot, clipboard or document text to the phone. There is no ad SDK or account requirement in the app.

This is a working hypothesis about convenience. Other products may support similar workflows. PhoneMouse still requires Python, a separate receiver, a fresh 32-character pairing code and debug APK installation. Those steps make the current test build harder to adopt. A competing app may already be the right choice for people who mainly want Bluetooth, games or media playback.

## A small, fair comparison

Use the same phone, keyboard, PC, Windows text editor, text size and private network. Start with PhoneMouse, KDE Connect and Remote Mouse in their free configurations. Try the built-in options of each app. Record any paid requirement separately. Run each exercise three times, rotate the starting app, and compare median times and errors. Avoid private documents, real messages and passwords.

1. **First connection.** Start with downloaded files and no active pairing. Time setup through the first successful click. Record additional installs, permissions and pairing steps. Time a second session separately.
2. **Replace two words.** In Notepad, start with “Please send the old copy today.” Put the caret after “copy”. Use the phone to replace “old copy” with “new draft”. Check spaces and punctuation. Count retries and mode changes.
3. **Mixed scripts.** Insert “Class at 4 • తెలుగు 🙂” once with the phone keyboard. Compare the exact result, including spaces, without enabling clipboard sync. Try a correction before insertion.
4. **Interruption.** Prepare harmless draft text. On the PC, switch to a second blank top-level window before inserting. Check whether text appears there or gets silently replayed later. Return to the original window and finish deliberately. Use separate windows, since tabs in one window can share an identity.
5. **Recovery.** Rotate the phone, then interrupt Wi-Fi during a drag. Check button release and time a fresh connection. Stop testing any build that leaves a key held or sends unexpected input.

| Measured outcome | PhoneMouse 0.5 | KDE Connect | Remote Mouse |
| --- | --- | --- | --- |
| First / repeat connection time | Pending | Pending | Pending |
| Median time to replace two words | Pending | Pending | Pending |
| Exact mixed-script inserts out of three | Pending | Pending | Pending |
| Wrong-window inserts or unexpected replays | Pending | Pending | Pending |
| Recovery time and held buttons | Pending | Pending | Pending |

The first priority is zero unintended text and stuck buttons in these trials. The next question is whether people finish the editing task faster with fewer corrections and choose to use it again. If setup takes longer than the time saved, prioritize packaging and pairing before expanding the feature list. Repeat on more phones and keyboards before making public performance claims.
