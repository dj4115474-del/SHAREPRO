# SHAREPRO

SHAREPRO is an Android-first local file-sharing project with a browser companion concept.

## Current implementation

- Native Android application built with Kotlin and Jetpack Compose.
- Dark premium interface with Home, Send, Receive, History and Settings screens.
- Android system file picker for selecting multiple files.
- Local HTTP sharing server on port `8765`.
- Browser page served by the Android sender at its local network address.
- Browser can list and download files selected by the sender.
- GitHub Actions workflow builds a debug APK and uploads it as an artifact.

## Important current limitations

This is an initial engineering build, not a feature-complete Xender replacement.

- Android-to-browser downloading is implemented in the local sender server.
- Android receiving/downloading from another sender is not implemented yet.
- QR generation and scanning are not wired into the app yet.
- Device discovery, pairing/authentication, encrypted transport, resumable chunks, transfer history persistence, and persistent settings are not yet implemented.
- The sender server currently uses unauthenticated HTTP on the local network. Use only on a trusted private network and stop the app/server after use. Do not expose port 8765 to the public internet.
- Browser client files are included as a separately maintained companion UI; the Android server currently serves its own minimal browser page.
- File access depends on Android document-provider permissions and provider support for file length.

Do not treat these limitations as completed features.

## Build with GitHub Actions

1. Create a GitHub repository named `SHAREPRO`.
2. Push this project to the repository's `main` branch.
3. Open the repository's **Actions** tab.
4. Select **SHAREPRO Android Build**.
5. Open the latest successful run.
6. Download the `SHAREPRO-debug-apk` artifact.
7. Extract the ZIP and install `app-debug.apk` on an Android device.

## Build locally in Termux

Install a supported JDK and Git. Android SDK setup on Termux can be more involved, so GitHub Actions is the recommended build environment.

```bash
pkg update
pkg install git openjdk-17 zip unzip
java -version
```

After cloning the repository, use a Gradle installation compatible with Android Gradle Plugin 8.9.1 and run:

```bash
gradle --no-daemon :app:assembleDebug
```

The APK is normally created at:

`app/build/outputs/apk/debug/app-debug.apk`

## Network use

For the initial sender-to-browser flow:
1. Connect the Android sender and receiving phone/computer to the same Wi-Fi network, or connect the receiver to the sender phone's hotspot.
2. Select files in SHAREPRO.
3. Start the sharing session.
4. Open the displayed local address in the receiving device's browser.
5. Select a file to download it.

The local server is intended for trusted local networks only. This initial build does not provide secure pairing or encrypted transport.

## Project identity

- App: SHAREPRO
- Application ID: `com.sharepro.app`
- Minimum Android: 8.0 (API 26)
- Kotlin / Jetpack Compose
