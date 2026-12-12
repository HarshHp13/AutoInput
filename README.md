# AutoInput

AutoInput is an Android [Tasker](https://tasker.joaoapps.com/) plugin that automates on-screen interactions. It uses an Android Accessibility Service to tap, type, swipe, scroll and read text in other apps, and it can detect multi-finger swipe gestures through [Shizuku](https://shizuku.rikka.app/).

> **Status:** early development (v1.0). Expect rough edges — see [Known limitations](#known-limitations).

## Features

### Perform Action (Tasker action)

Runs a UI action on the current screen:

| Action | What it does | Inputs |
| --- | --- | --- |
| Tap | Taps a UI element | Element text or resource-id |
| Long Tap | Long-presses a UI element | Element text or resource-id |
| Click by Text | Taps the element that shows the given text | Element text or resource-id |
| Text Input | Types text into a field | Text to type, optional resource-id |
| Swipe | Swipes between two screen points | Start X/Y, End X/Y |
| Scroll | Scrolls the first scrollable view | Forward or Backward |
| Home / Back / Recents | Presses the system navigation buttons | — |

Elements are matched by resource-id (for example `com.app:id/button_live`) when one is given, otherwise by their visible text. If the accessibility service is not running when Tasker fires the action, the command is queued and runs once the service connects.

### Get Text (Tasker action)

Tap **Start Capturing**, then tap any element on screen. AutoInput reads that element's text and returns it to Tasker in `%captured_text`.

### Wait for Element (Tasker state condition)

A condition that is true while an element with the given text is visible on screen.

### Gesture events (experimental)

A foreground service reads raw touch events with `getevent` through Shizuku and detects swipes such as `2_FINGER_SWIPE_UP` or `3_FINGER_SWIPE_LEFT`. Detected gestures are sent to Tasker as plugin events.

### Auto-dismiss dialogs

An optional switch in the app presses **Back** whenever a system `AlertDialog` appears.

## Requirements

- Android 8.0 (API 26) or newer
- [Tasker](https://tasker.joaoapps.com/)
- [Shizuku](https://shizuku.rikka.app/) — only for gesture events

## Build

You need Android Studio (or the Android SDK command-line tools) and JDK 17 or newer.

```bash
git clone https://github.com/HarshHp13/AutoInput.git
cd AutoInput
./gradlew assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. To install it on a connected device:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Setup

1. Open **Auto Input**. Allow it to ignore battery optimizations when asked, so Android does not stop the service.
2. Tap **Open Accessibility Settings** and turn on the **Auto Input** service.
3. Tap **Open Draw Over Other Apps Settings** and allow the permission.
4. *(Gestures only)* Start Shizuku, grant AutoInput access, then tap **Start GetEvent Service**.

## Using it in Tasker

- **Actions:** in a task, add an action → **Plugin** → **Auto Input**, then pick **AutoInput Perform Action** or **AutoInput Get Text**.
- **Condition:** in a profile, add a **State** → **Plugin** → **AutoInput Wait for Element**.

**Example:** to tap a "Live" button in an app, add *AutoInput Perform Action*, choose **Tap** and enter `Live` as the element text (or the button's resource-id).

> Tip: to find an element's resource-id, run `adb shell uiautomator dump` and open the resulting XML file.

## Project structure

```
app/src/main/java/com/tasker/autoinput/
├── MainActivity.kt          # Setup screen (permissions, gesture service, settings)
├── activity/                # Tasker configuration screens
├── reciever/                # Broadcast receivers that Tasker calls
├── service/                 # AutoInputAccessibilityService (does the UI work)
├── event/                   # Gesture event plugin and Shizuku getevent service
├── model/                   # Shared view model
└── ui/theme/                # Jetpack Compose theme
```

## Known limitations

- **Volume Up** and **Volume Down** in *Perform Action* currently toggle split-screen instead of changing the volume.
- The gesture event configuration screen in Tasker is not finished yet.
- Gesture detection uses a hard-coded touch-sensor range and screen size in `event/service/getEvent/GestureDetector.kt`. Adjust these values for your device.

## Built with

- [Kotlin](https://kotlinlang.org/) and [Jetpack Compose](https://developer.android.com/compose)
- [Tasker Plugin Library](https://github.com/joaomgcd/TaskerPluginSample) by João Dias
- [Shizuku](https://github.com/RikkaApps/Shizuku-API) by RikkaApps

## Contributing

Issues and pull requests are welcome. For larger changes, please open an issue first to discuss what you would like to change.

## License

This project is licensed under the MIT License — see [LICENSE](LICENSE) for details.

This is an independent project and is not affiliated with João Dias or the official AutoInput plugin.
