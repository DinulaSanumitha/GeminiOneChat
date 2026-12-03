# Gemini One Chat

A lightweight Kotlin Android chat app with a One UI-inspired dark interface, Gemini API integration, encrypted local API-key storage, and automatic key fallback for quota/rate-limit errors.

## Requirements
- Android Studio (current stable)
- JDK 17
- Android SDK Platform 35
- Internet connection
- One to five Gemini API keys from Google AI Studio

## Open and build
1. Extract this ZIP.
2. Open the `GeminiOneChat` folder in Android Studio.
3. Allow Gradle sync and install any requested SDK components.
4. Connect your Android phone with USB debugging enabled, or select an emulator.
5. Press **Run**. To create an APK, choose **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
6. Android Studio normally places the debug APK at `app/build/outputs/apk/debug/app-debug.apk`.

## Add API keys
Open the app, tap **Keys**, paste up to five Gemini API keys, and tap **Save**. Keys are encrypted using Android Keystore AES-GCM and stored only on this device.

## Fallback behavior
The app tries keys in the order entered. It moves to the next key on HTTP 429, 500, 503, and quota/rate-limit-related HTTP 403 errors. It does not rotate keys for ordinary invalid-key or malformed-request errors. This does not increase a shared project/account quota or bypass Google's limits; keys should be used in accordance with Google's terms and quotas.

## Model
The app currently requests `gemini-2.5-flash`. Change the `model` property in `MainActivity.kt` if you want another model available to your API project.

## Notes
- Minimum Android version: Android 6.0 (API 23). This should cover many older/entry-level phones, but actual performance depends on the phone's Android version and available RAM.
- This is a client-side prototype. For a public release, do not distribute a build containing your own API keys. Users should provide their own keys. A production app should ideally proxy requests through a backend to avoid exposing keys in app memory during requests.
- The app uses a lightweight native view UI rather than Jetpack Compose to reduce overhead on low-memory devices.


## Build an APK without installing Android Studio (GitHub Actions)
This project includes `.github/workflows/build-apk.yml`.
1. On GitHub, create a **new public or private repository**.
2. Extract this ZIP on your PC.
3. In the new repository, choose **Add file → Upload files** and upload the extracted project contents, including the hidden `.github` folder. If Windows hides it, enable **View → Show → Hidden items** in File Explorer.
4. Commit the upload to the `main` branch.
5. Open the repository's **Actions** tab and select **Build Gemini One Chat APK**.
6. Wait for the workflow to finish successfully.
7. Open the completed workflow run and download the **GeminiOneChat-debug-apk** artifact. Extract the downloaded artifact ZIP to get `app-debug.apk`.

This uses GitHub's hosted build machine; Android Studio is not needed on your PC. The first build may take several minutes.
