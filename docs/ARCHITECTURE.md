# HandleProbe Architecture

## Core Layers

1. **Generator Layer (`CandidateGenerator.kt` / `src/core/generator.ts`)**:
   - Uses `BigInteger` / `bigint` arithmetic so arbitrary wildcard masks never overflow 64-bit integers.
   - Uses a 4-round cycle-walking Feistel bijection for non-repeating random order in `O(1)` memory.
   - Enforces strict platform handle syntax (Telegram 5–32 chars starting with `a-z`, no trailing `_`, no `__`, no `.`; Instagram 1–30 chars forbidding all-numeric or leading/trailing/`..` dots).

2. **17-State Engine (`AppStateMachine.kt` / `src/core/stateMachine.ts`)**:
   - Transitions: `IDLE`, `INITIALIZING`, `WAITING_FOR_PERMISSION`, `WAITING_FOR_UI`, `UI_DETECTED`, `READY`, `RUNNING`, `VERIFYING`, `SAVING`, `PAUSED`, `UI_LOST`, `NETWORK_ERROR`, `RATE_LIMITED`, `RECOVERING`, `COMPLETED`, `STOPPED`, `ERROR`.
   - Enforces single active session guard and prevents automatic resume when `pausedByUser` or `stoppedByUser` is set.

3. **UI Adapter & Strict Verification (`PlatformUiAdapter.kt`, `ResultValidator.kt`)**:
   - Multi-signal inspection combining package identity, editable input binding (`observedInputText == checkedUsername`), localized UZ/RU/EN status messages, and dual-point pixel sampling.
   - Ambiguous, stale, or conflicting signals always resolve to `UNKNOWN`.

4. **Floating Overlay & Touch Shield (`FloatingClickerService.kt`)**:
   - Foreground service (`specialUse`) with single-instance cleanup, orientation-scoped coordinates, compact bubble minimization, real-time counters, and pass-through Touch-Lock Shield during active execution.
