# ZIPNEX

ZIPNEX is an original, fast Android file and archive utility built with Kotlin and Jetpack Compose.

## Features

- Fast Storage Access Framework browser
- Browse, search, rename, copy, move, delete, and open files
- Create folders
- Extract ZIP and inspect APK/ZIP entries
- Open and edit text, JSON, XML, Java, Kotlin, Markdown, and similar text files
- English and Arabic interface
- Light and dark themes
- GitHub Actions automatic APK builds

ZIPNEX does not include the proprietary assets or exact UI of ZArchiver or MT Manager. APK and ZIP inspection is intentionally limited to safe archive operations; it does not bypass APK signing, permissions, DRM, or application protections.

## Build

Requirements:

- Android SDK 35
- JDK 17

```bash
./gradlew assembleDebug
```

The APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

GitHub Actions builds the debug APK automatically for every push and pull request.
