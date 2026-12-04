# NEXUS VPN — Android client prototype

An Android client prototype built with Kotlin, Jetpack Compose and the WireGuard tunnel library.

## Automated build and checks

GitHub Actions runs on pushes to `main`/ `master`, pull requests and manual dispatch. It runs unit tests, Android lint and a debug APK build. Successful APKs and available reports are attached to the workflow run as artifacts.

## Build locally

Open the project in Android Studio with JDK 17 and Android SDK 35 installed, sync Gradle, then run `:app:testDebugUnitTest`, `:app:lintDebug` and `:app:assembleDebug`.

## Connect

1. Obtain a WireGuard client `.conf` profile for a server you administer or are authorized to use.
2. Install the APK, open NEXUS VPN and import the `.conf` file.
3. Tap connect and approve Android's VPN permission prompt.

The profile contains a private key. Keep it secret. Never send it in chat or commit it to GitHub. `.conf`, keystore and APK files are ignored by Git.

## Current limitations

- This is an early prototype, not a production-hardened VPN service.
- The profile is held in memory only and must be imported again after restarting the app.
- A reachable WireGuard server is required. The app does not create or host VPN servers.
- Server setup, public endpoint/CGNAT checks, persistent profile storage, robust state recovery and connection diagnostics remain to be implemented.
