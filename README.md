# Menu OS

A native Android launcher-style app for Meta Quest headsets.

## Current MVP

- Futuristic dark interface with neon-blue accents.
- Lists launchable apps installed on the headset.
- Search by app name or package name.
- Separate Unknown Sources view using Android installer metadata as a best-effort indicator.
- Favorites: long-press an app tile to add or remove it.
- Battery percentage and local time in the header.
- Attempts to register as a Home activity where the headset OS permits it.

## Important platform limits

Menu OS is an installable Android app, not a replacement for Meta's protected system software. Quest firmware may not allow third-party apps to replace the system Home environment or draw a global menu over other apps. The Home intent filter only makes Menu OS eligible where the operating system exposes that choice.

Android does not provide a universally reliable public flag that labels every Quest Store app versus every sideloaded app. The Unknown Sources tab therefore uses the installer package recorded by Android as a best-effort classification. Apps with no installer or an installer outside the known store installer list are marked as likely Unknown Sources. This can need adjustment for different Quest OS versions.

The app requests QUERY_ALL_PACKAGES so it can show installed launchable apps. This is appropriate for a dedicated sideloaded launcher, but distribution through Google Play would be subject to package-visibility policy review.

## Build

A GitHub Actions workflow builds a debug APK on every push to `main` and when manually dispatched.

1. Open the repository's **Actions** tab.
2. Select **Build Menu OS APK**.
3. Open the completed run.
4. Download the `Menu-OS-debug-apk` artifact.
5. Extract the ZIP to get `app-debug.apk`.

The debug APK is for testing and is not a release-signed production build.
