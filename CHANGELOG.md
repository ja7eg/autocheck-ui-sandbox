# Changelog

## 2.0.0
- Removed all demo/mock checking logic and fake Web overlay simulations.
- Introduced centralized 17-state `AppStateMachine` / `stateMachine.ts` with manual Pause/Stop guard and single-session enforcement.
- Replaced SharedPreferences JSON storage on Android with 9-table WAL-mode SQLite (`HandleProbeDatabase`), plus matching 9-store IndexedDB (`HandleProbeDB`) on Web.
- Added multi-signal `PlatformUiAdapter` (UZ/RU/EN, Dark/Light) and strict `ResultValidator` rejecting stale input readouts and green-only false positives.
- Added `TargetManager` resolution/DPI/orientation validation, `PermissionMonitor`, `NetworkMonitor`, `StorageMonitor`, `NotificationHelper`, and `BootReceiver`.
- Upgraded floating overlay with single-instance cleanup, orientation-saved coordinates, minimize bubble, real-time stats strip, Stop/Restart/Close controls, and Touch-Lock Shield.
- Added Trilingual (UZ / RU / EN) and Dark / Light Material3 Compose UI & Web Companion Console with independent `Clear History` and `Clear Results` confirmation dialogs.
