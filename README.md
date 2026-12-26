# KyloMod APK

An unofficial Android wrapper for **KyloMod** (PenguinMod's event), built with **Capacitor 6** and automated via **GitHub Actions**.

This app is designed to fix file download limitations in standard web wrappers so you can import files, and save `.pmp`, `.sb3`, and other project files directly to your Android device's **Downloads** folder.

## Features
- **Native Android Downloads:** Custom `JavascriptInterface` bridge using `MediaStore.Downloads` to intercept `blob:` and `data:` URLs (compatible with Android 10+).
- **Custom App Icon:** Automatically generated adaptive Android icons from `assets/kylomodicon.png`.
- **Login & Popup Support:** Configured with `WebChromeClient` and multiple-window handling for authentication flows.
- **Automated Builds & Releases:** Every push to `main` compiles the APK and publishes it directly as `KyloMod.apk` in GitHub Releases.

## Download & Installation
1. Go to the [**Releases**](https://github.com/CocreaBFDIA/KyloMod-Apk/releases) tab.
2. Download **`KyloMod.apk`** from the latest release.
3. Open the file on your Android device to install it (allow installs from unknown sources if prompted).

## Project Structure
- `package.json` — Capacitor dependencies and icon generator (`@capacitor/assets`).
- `capacitor.config.json` — App configuration (`io.github.cocreabfdia.kylomod`).
- `www/index.html` — Fallback entry point required by Capacitor.
- `assets/kylomodicon.png` — Source icon for the Android app.
- `android/app/src/main/java/io/github/cocreabfdia/kylomod/MainActivity.java` — Native download bridge and WebView configuration.
- `.github/workflows/build-apk.yml` — CI/CD workflow that builds and releases `KyloMod.apk`.

## Notes
To apply addons or if you got accidentaly on it (or the footer or external links), leave the app, swipe it away / dismiss it from the recents / open-apps history, and re-enter to return to the editor.
To upload a project on the KyloMod website (not in the editor), you need to save the project ( to save a project, go to `file`, then `save as separate file` if saving from the first time ), go to your browser, sign in to KyloMod, go to the editor, press `file`, press `load from your computer`, select your project, wait it to load, click `Upload`, give information of the project, and done!

## Disclaimer
KyloMod is a PenguinMod event of Kylomask takeover. This repository only provides an Android WebView wrapper and is not affiliated with PenguinMod.
