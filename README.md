# ZIPNEX

ZIPNEX is an original, fast Android file and archive utility built with Kotlin and Jetpack Compose.

## Features

- Fast storage browser with Android 11+ all-files access; earlier Android versions grant access to a chosen folder
- Browse, search, rename, copy, move, delete, and open files
- Create folders
- Extract ZIP and inspect APK/ZIP entries
- Open and edit text, JSON, XML, Java, Kotlin, Markdown, and similar text files
- English and Arabic interface
- System / light / dark appearance; System follows Android automatically
- GitHub Actions debug APK builds on pushes and stable-signed release APKs on version tags

ZIPNEX does not include the proprietary assets or exact UI of ZArchiver or MT Manager. APK and ZIP inspection is intentionally limited to safe archive operations; it does not bypass APK signing, permissions, DRM, or application protections.

On Android 11 and later, tap **Allow file access** and enable **Allow access to manage all files** in Android Settings. This can access shared storage but Android still protects other apps’ private data, including most of `/Android/data` and `/Android/obb`; ZIPNEX does not bypass Android security. On older Android versions, select a folder to grant access to.

## Build

Requirements:

- Android SDK 35
- JDK 17

```bash
./gradlew assembleDebug
```

The APK is generated at `app/build/outputs/apk/debug/app-debug.apk` for local development.

GitHub Actions builds a debug APK on branch pushes and pull requests. Version-tag builds create a release APK using a stable signing key stored in repository Actions secrets (`ZIPNEX_KEYSTORE_BASE64`, `ZIPNEX_STORE_PASSWORD`, `ZIPNEX_KEY_PASSWORD`, `ZIPNEX_KEY_ALIAS`). Keep a secure backup of this signing key: every future install-over update must use the same package ID and signing key. ZIPNEX keeps its application ID stable and increments `versionCode` for updates, so Android preserves the app's private data for normal signed upgrades. Older debug APKs signed with a different key may not accept an in-place update; do not uninstall if you need to keep app-private data.
