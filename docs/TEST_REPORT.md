# Test & Verification Report

## Container Environment Reality
- Verified installed tools: Node.js, `npm`, `tsx`, `tsc`, `vite`, `playwright-cli`.
- Absent from container: `java`, `javac`, `kotlinc`, `gradle`, `adb`, `sqlite3`.

## Executed & Verified
- **Web Core Unit Tests (`./node_modules/.bin/tsx --test src/core/core.test.ts`)**: Passed (9/9 tests, including BigInt generator, Feistel bijection, state machine, ResultValidator false-positive guards, trilingual key parity, TXT/CSV/JSON exporters, and 100K/1M offline synthetic benchmarks).
- **Web TypeScript Check (`npm run lint`)**: Passed (`tsc --noEmit`, 0 errors).
- **Web Production Build (`npm run build`)**: Passed (`vite build`).
- **Browser UI Verification (`playwright-cli`)**: Inspected rendered views across Dark & Light modes, language switches (UZ/RU/EN), Generator batch creation -> Save as `UNKNOWN`, Results filter/search/favorite/export, History view, and Settings `Clear History` confirmation modal + reload persistence.

## Not Executed in Container
- Android Gradle build (`assembleDebug` / `assembleRelease`) and Android JUnit tests (`CandidateGeneratorTest`, `AppStateMachineTest`, `ResultValidatorTest`, `StringsLocalizationTest`) could not be executed inside this container because JDK/Gradle/Android SDK are not installed.
