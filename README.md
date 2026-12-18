# Wi-Fi usage (Android)

A small Android app that shows how much Wi-Fi data this phone has used today, this week and in the current billing month, with a monthly quota bar and a list of the top apps.

Note: the numbers cover only the phone the app is installed on, not every device on the router.

## Build

The GitHub Actions workflow in `.github/workflows/build.yml` builds `app-debug.apk` on every push and publishes it under the Releases page (latest release).

## Install

1. Download `app-debug.apk` on the phone.
2. Allow installs from this source when Android asks.
3. Open the app, tap the usage access button, and turn the app on in the list.
