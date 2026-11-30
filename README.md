# Jarves (Hands)

Hands is an early Android accessibility-service prototype. It provides a small test screen for inspecting the accessibility tree of the current window.

## Current scope

- Displays clickable, editable, and scrollable UI nodes with labels, IDs, and screen bounds.
- Includes service helper methods for tap, long-press, text entry, swipe, system navigation, and screenshot capture.
- The sample activity only requests and displays a tree dump. This stage does not include voice control, an AI agent, or automatic task execution.

## Requirements

- Android 11 (API 30) or later
- JDK 17
- Android SDK platform 35

## Build

From the repository root, run on Windows PowerShell:

    .\gradlew.bat :app:assembleDebug

The debug APK is created at app/build/outputs/apk/debug/app-debug.apk. Gradle downloads the required build plugins and distribution on the first run.

## Install and try the tree dump

1. Build the debug APK and install it on an Android 11+ test device (or emulator).
2. Open Hands and tap Open accessibility settings.
3. Enable Hands accessibility, then return to the app.
4. Tap Dump accessibility tree to display the active window's supported UI nodes.

## Accessibility and privacy

Android accessibility access is powerful: an enabled service can inspect on-screen UI and perform actions. Enable Hands only on a device you control and for testing; avoid using it with sensitive apps or data. The current prototype displays the requested tree locally and has no network client or INTERNET permission.

## Limitations

This is a minimal prototype, not a finished assistant. It has no voice interface, AI integration, background automation, or release build configuration. Accessibility trees vary by app, and some UI elements may not expose useful node information.
