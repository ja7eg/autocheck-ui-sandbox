# Build Instructions

## Web Companion Console
```bash
npm install
./node_modules/.bin/tsx --test src/core/core.test.ts
npm run lint
npm run build
```

## Android Native App (`/android`)
> Note: The container environment does not include JDK 17, Gradle, or Android SDK 35, so APK compilation must be run locally in Android Studio or a machine with Android SDK installed.

### Requirements
- JDK 17
- Android SDK Platform 35 (`compileSdk = 35`, `minSdk = 30`, `targetSdk = 35`)
- Android Studio Ladybug (or newer) / Gradle 8.9

### Steps
1. Open the `/android` directory in Android Studio.
2. Allow Gradle Sync to resolve Compose BOM `2024.10.01`, Kotlin `2.0.21`, and JUnit `4.13.2`.
3. Run unit tests:
   ```bash
   ./gradlew testDebugUnitTest
   ```
4. Build APK:
   ```bash
   ./gradlew assembleDebug
   # or release:
   ./gradlew assembleRelease
   ```
