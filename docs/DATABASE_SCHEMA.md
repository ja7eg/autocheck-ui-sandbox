# Database Schema

Both Android (`HandleProbeDatabase.kt`, SQLite WAL mode) and Web (`src/core/storage.ts`, IndexedDB `HandleProbeDB`) implement 9 aligned tables/stores:

1. `SearchSessions`: Session lifecycle, platform, `SearchMode`, `SpeedMode`, current `EngineState`, and counters.
2. `CheckedUsernames`: Composite primary key `(platform, normalized_username)` for duplicate protection (`SKIP_CHECKED`).
3. `AvailableUsernames`: Composite primary key `(platform, normalized_username)`, length, `UsernameStatus`, `is_favorite`, `pattern_tag`, `verified_at`, notes. Indexed for unlimited pagination, search, filter, sort, and streaming export.
4. `SearchConfigurations`: Named generator presets per platform.
5. `GeneratorCheckpoints`: Per-platform resume state (`current_length`, `cursor_index`, `shuffle_seed`, `import_index`, `generated_count`).
6. `RetryQueue`: Transient `TIMEOUT` and `NETWORK_ERROR` handles scheduled for retry.
7. `ErrorLogs`: Timestamped diagnostic codes and messages.
8. `AppSettings`: Language (`uz`/`ru`/`en`), theme (`dark`/`light`), overlay preferences, notification toggles, and generator config snapshot.
9. `TargetConfigurations`: Per-platform `(x, y)` coordinates paired with `screen_width`, `screen_height`, `density_dpi`, and `orientation`.

`clearHistoryOnly()` deletes tables 1, 2, 5, 6, 7 while preserving `AvailableUsernames`. `clearResultsOnly()` deletes table 3 independently.
