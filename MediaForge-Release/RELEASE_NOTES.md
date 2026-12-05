# MediaForge 1.0.0 — Release Notes

| | |
|---|---|
| Application version | 1.0.0 (build 1) |
| Build date | 2026-12-05 |
| Backend URL | https://mediaforge-backend-ci1p.onrender.com/api/v1 |
| Flutter / Dart | Flutter 3.47.5 (stable), Dart 3.13.4 |
| Build status | Android: **success**, Windows: **success** |

## Contents

```
MediaForge-Release/
├── MediaForge-Android.apk      122.4 MB (128,325,621 bytes)
├── MediaForge-Setup-v1.0.0.exe 117.4 MB (123,110,609 bytes), Windows installer
├── Windows/                    315.6 MB (330,916,006 bytes), complete runtime bundle
│   ├── MediaForge.exe          78 KB (79,872 bytes)
│   ├── flutter_windows.dll, plugin DLLs, libmpv-2.dll, Visual C++ runtime DLLs
│   ├── data/                   app.so, icudtl.dat, flutter_assets/
│   └── tools/                  ffmpeg.exe, ffprobe.exe, yt-dlp.exe + licenses
└── RELEASE_NOTES.md
```

SHA-256:

- `MediaForge-Android.apk`: `8cbe8b6db3aceb99f4fe6f5d4eab5f6e0038ae2223b2fc4b7721a3f8abace372`
- `MediaForge-Setup-v1.0.0.exe`: `31173a6f1e41046c67e3943796d1c4d5e66da235e0b51463ec4dd25b78cc940a`
- `Windows/MediaForge.exe`: `74d3c5e05461f4a81e9d733d1098c8c71fc7a8d1272909c23c5a60df9427c8bb`

## Android APK

- Package `com.mediaforge.app`, label "MediaForge", version 1.0.0 (code 1).
- Supported Android versions: Android 8.0 and later (minSdk 26); targetSdk 36.
- ABIs: arm64-v8a, armeabi-v7a, x86_64.
- Permissions: INTERNET, ACCESS_NETWORK_STATE, WAKE_LOCK.
- Signed with the production keystore (alias `mediaforge`). It is **not** signed with the Android debug key.
- `apksigner verify` passed, and the signer matches the production certificate (SHA-256 `fbcb1a76…cf1aae`).
- Built with `--dart-define=MEDIAFORGE_ONLINE_API_BASE=https://mediaforge-backend-ci1p.onrender.com/api/v1`.

## Windows

- Release build. The window title and product name are "MediaForge", and it uses the app icon from `windows/runner/resources`.
- `flutter_windows.dll` was checked: it is the Flutter release engine.
- Built with `--dart-define=MEDIAFORGE_API_BASE=https://mediaforge-backend-ci1p.onrender.com/api/v1`.
- The executable was renamed from `mediaforge_desktop.exe` to `MediaForge.exe`. The app finds its `tools/` folder relative to its own location, so the rename is safe.

## Installation

- **Android:** copy `MediaForge-Android.apk` to the phone, open it, and allow "Install unknown apps" for the file manager or browser. It installs as an update over previous MediaForge builds signed with the same production key.
- **Windows (installer, recommended):** run `MediaForge-Setup-v1.0.0.exe` and follow the wizard.
  - It installs per user by default; no admin rights are needed. It can install for all users if you choose that.
  - It adds a Start Menu entry, an optional desktop shortcut, and an uninstaller under Settings → Apps.
  - It requires Windows 11 (build 22000) or later, 64-bit.
- **Windows (portable):** copy the whole `Windows/` folder, not just the `.exe`, to any location. Then run `MediaForge.exe`.
- Neither option needs a separate Visual C++ redistributable.

## Verification performed

- Flutter unit tests: 155 passed, 8 skipped, 0 failed.
- Backend `GET /actuator/health` returned HTTP 200 `{"status":"UP"}` at build time.
- The production API URL was confirmed in the compiled Dart kernel of both builds. The AOT binaries do not store strings as plain text, so the compiled kernel is the evidence.
- Windows portable: `MediaForge.exe` launched, opened the "MediaForge" window and kept running until it was stopped.
- Windows installer: a silent per-user test install completed (exit 0).
  - All 63 bundle files plus the uninstaller were installed, and the Start Menu shortcut was created.
  - The installed app launched and showed the "MediaForge" window.
  - The silent uninstall removed the app and its registry entry.
- Android: package, version, SDKs, permissions, ABIs and signature were checked with `aapt2` and `apksigner`.

## Not tested / known issues

- **Not tested:** downloads and conversions against the live backend from these builds, and installing the APK on a real device. Test these before distributing.
- **Render free tier:** the backend sleeps when idle. The first request can take about a minute, and the app may show a timeout once. If it does, retry.
- **YouTube on Render:** YouTube may still answer with `SOURCE_ACCESS_DENIED` from Render's datacenter IP. This is a server-side limitation, not an app problem.
- **Windows SmartScreen:** `MediaForge.exe` and the installer are not code-signed, so Windows SmartScreen may show "Windows protected your PC". Choose More info → Run anyway.
- **Two Windows names:** the installer installs the executable as `mediaforge_desktop.exe`, as the existing installer script defines it. The Start Menu entry is named "MediaForge". The portable folder uses `MediaForge.exe`.
- **Development builds:** these still default to `http://localhost:8081/api/v1` on Windows and `http://10.0.2.2:8081/api/v1` on the Android emulator. That fallback is only used when no dart-define is given.
- **Android 8 (minSdk 26):** the default emulator URL above is only used in debug builds.
