# ZIPNEX

ZIPNEX is an original, fast Android file and archive utility built with Kotlin and Jetpack Compose.

## Features

- Fast storage browser with Android 11+ all-files access; earlier Android versions grant access to a chosen folder
- Browse, search, rename, copy, move, delete, and open files
- Create folders
- Extract ZIP and inspect APK/ZIP entries
- Open and edit text, JSON, XML, Java, Kotlin, Markdown, and similar text files
- English and Arabic interface
- Light and dark themes
- GitHub Actions automatic APK builds

ZIPNEX does not include the proprietary assets or exact UI of ZArchiver or MT Manager. APK and ZIP inspection is intentionally limited to safe archive operations; it does not bypass APK signing, permissions, DRM, or application protections.

On Android 11 and later, tap **Allow file access** and enable **Allow access to manage all files** in Android Settings. The app then opens shared storage directly. On older Android versions, select the folder to grant access to.

## Build

Requirements:

- Android SDK 35
- JDK 17

```bash
./gradlew assembleDebug
```

The APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

GitHub Actions builds the debug APK automatically for every push and pull request.
