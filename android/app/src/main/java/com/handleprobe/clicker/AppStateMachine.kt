package com.handleprobe.clicker

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class EngineState {
    IDLE,
    INITIALIZING,
    WAITING_FOR_PERMISSION,
    WAITING_FOR_UI,
    UI_DETECTED,
    READY,
    RUNNING,
    VERIFYING,
    SAVING,
    PAUSED,
    UI_LOST,
    NETWORK_ERROR,
    RATE_LIMITED,
    RECOVERING,
    COMPLETED,
    STOPPED,
    ERROR
}

data class StateSnapshot(
    val state: EngineState = EngineState.IDLE,
    val activeSessionId: String? = null,
    val pausedByUser: Boolean = false,
    val stoppedByUser: Boolean = false,
    val lastReason: String = "Initialized",
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class TransitionOutcome(
    val ok: Boolean,
    val snapshot: StateSnapshot,
    val errorMessage: String? = null
)

class AppStateMachine {

    companion object {
        val ALLOWED_TRANSITIONS: Map<EngineState, Set<EngineState>> = mapOf(
            EngineState.IDLE to setOf(
                EngineState.INITIALIZING,
                EngineState.WAITING_FOR_PERMISSION,
                EngineState.WAITING_FOR_UI,
                EngineState.READY,
                EngineState.STOPPED,
                EngineState.ERROR
            ),
            EngineState.INITIALIZING to setOf(
                EngineState.WAITING_FOR_PERMISSION,
                EngineState.WAITING_FOR_UI,
                EngineState.READY,
                EngineState.STOPPED,
                EngineState.ERROR
            ),
            EngineState.WAITING_FOR_PERMISSION to setOf(
                EngineState.WAITING_FOR_UI,
                EngineState.READY,
                EngineState.IDLE,
                EngineState.STOPPED,
                EngineState.ERROR
            ),
            EngineState.WAITING_FOR_UI to setOf(
                EngineState.UI_DETECTED,
                EngineState.WAITING_FOR_PERMISSION,
                EngineState.PAUSED,
                EngineState.STOPPED,
                EngineState.IDLE,
                EngineState.ERROR
            ),
            EngineState.UI_DETECTED to setOf(
                EngineState.READY,
                EngineState.RUNNING,
                EngineState.WAITING_FOR_UI,
                EngineState.UI_LOST,
                EngineState.PAUSED,
                EngineState.STOPPED,
                EngineState.ERROR
            ),
            EngineState.READY to setOf(
                EngineState.RUNNING,
                EngineState.WAITING_FOR_PERMISSION,
                EngineState.WAITING_FOR_UI,
                EngineState.UI_LOST,
                EngineState.PAUSED,
                EngineState.STOPPED,
                EngineState.ERROR
            ),
            EngineState.RUNNING to setOf(
                EngineState.VERIFYING,
                EngineState.PAUSED,
                EngineState.UI_LOST,
                EngineState.NETWORK_ERROR,
                EngineState.RATE_LIMITED,
                EngineState.WAITING_FOR_PERMISSION,
                EngineState.COMPLETED,
                EngineState.STOPPED,
                EngineState.ERROR
            ),
            EngineState.VERIFYING to setOf(
                EngineState.SAVING,
                EngineState.RUNNING,
                EngineState.PAUSED,
                EngineState.UI_LOST,
                EngineState.NETWORK_ERROR,
                EngineState.RATE_LIMITED,
                EngineState.WAITING_FOR_PERMISSION,
                EngineState.COMPLETED,
                EngineState.STOPPED,
                EngineState.ERROR
            ),
            EngineState.SAVING to setOf(
                EngineState.RUNNING,
                EngineState.PAUSED,
                EngineState.UI_LOST,
                EngineState.COMPLETED,
                EngineState.STOPPED,
                EngineState.ERROR
            ),
            EngineState.PAUSED to setOf(
                EngineState.RUNNING,
                EngineState.READY,
                EngineState.WAITING_FOR_UI,
                EngineState.WAITING_FOR_PERMISSION,
                EngineState.RECOVERING,
                EngineState.STOPPED,
                EngineState.IDLE,
                EngineState.ERROR
            ),
            EngineState.UI_LOST to setOf(
                EngineState.UI_DETECTED,
                EngineState.WAITING_FOR_UI,
                EngineState.PAUSED,
                EngineState.RECOVERING,
                EngineState.STOPPED,
                EngineState.IDLE,
                EngineState.ERROR
            ),
            EngineState.NETWORK_ERROR to setOf(
                EngineState.RECOVERING,
                EngineState.PAUSED,
                EngineState.RUNNING,
                EngineState.STOPPED,
                EngineState.ERROR
            ),
            EngineState.RATE_LIMITED to setOf(
                EngineState.PAUSED,
                EngineState.RECOVERING,
                EngineState.STOPPED,
                EngineState.ERROR
            ),
            EngineState.RECOVERING to setOf(
                EngineState.READY,
                EngineState.RUNNING,
                EngineState.WAITING_FOR_UI,
                EngineState.WAITING_FOR_PERMISSION,
                EngineState.PAUSED,
                EngineState.STOPPED,
                EngineState.ERROR
            ),
            EngineState.COMPLETED to setOf(
                EngineState.IDLE,
                EngineState.INITIALIZING,
                EngineState.READY,
                EngineState.STOPPED
            ),
            EngineState.STOPPED to setOf(
                EngineState.IDLE,
                EngineState.INITIALIZING,
                EngineState.READY
            ),
            EngineState.ERROR to setOf(
                EngineState.IDLE,
                EngineState.RECOVERING,
                EngineState.STOPPED
            )
        )

        fun canTransition(from: EngineState, to: EngineState): Boolean {
            if (from == to) return true
            return ALLOWED_TRANSITIONS[from]?.contains(to) == true
        }
    }

    private val lock = Any()
    private val _snapshot = MutableStateFlow(StateSnapshot())
    val snapshot: StateFlow<StateSnapshot> = _snapshot.asStateFlow()

    val currentState: EngineState
        get() = _snapshot.value.state

    fun transitionTo(
        target: EngineState,
        reason: String = target.name,
        sessionId: String? = null,
        clearSessionId: Boolean = false,
        manualUserAction: Boolean = false,
        nowMs: Long = System.currentTimeMillis()
    ): TransitionOutcome {
        synchronized(lock) {
            val current = _snapshot.value

            if (target == EngineState.INITIALIZING &&
                current.activeSessionId != null &&
                (current.state == EngineState.RUNNING ||
                    current.state == EngineState.VERIFYING ||
                    current.state == EngineState.SAVING)
            ) {
                return TransitionOutcome(
                    ok = false,
                    snapshot = current,
                    errorMessage = "Active session ${current.activeSessionId} already running"
                )
            }

            if ((target == EngineState.RUNNING || target == EngineState.READY) &&
                !manualUserAction &&
                (current.pausedByUser || current.stoppedByUser) &&
                (current.state == EngineState.PAUSED ||
                    current.state == EngineState.STOPPED ||
                    current.state == EngineState.UI_LOST)
            ) {
                return TransitionOutcome(
                    ok = false,
                    snapshot = current,
                    errorMessage = "Auto-resume blocked after manual user Pause/Stop"
                )
            }

            if (!canTransition(current.state, target)) {
                return TransitionOutcome(
                    ok = false,
                    snapshot = current,
                    errorMessage = "Illegal transition: ${current.state} -> $target"
                )
            }

            var nextPausedByUser = current.pausedByUser
            var nextStoppedByUser = current.stoppedByUser
            var nextSessionId = when {
                clearSessionId -> null
                sessionId != null -> sessionId
                else -> current.activeSessionId
            }

            when {
                target == EngineState.PAUSED && manualUserAction -> {
                    nextPausedByUser = true
                }
                target == EngineState.STOPPED -> {
                    nextStoppedByUser = manualUserAction
                    nextPausedByUser = false
                    nextSessionId = null
                }
                target == EngineState.IDLE -> {
                    nextPausedByUser = false
                    nextStoppedByUser = false
                    nextSessionId = null
                }
                target == EngineState.COMPLETED -> {
                    nextPausedByUser = false
                    nextStoppedByUser = false
                }
                target == EngineState.RUNNING && manualUserAction -> {
                    nextPausedByUser = false
                    nextStoppedByUser = false
                }
                target == EngineState.INITIALIZING -> {
                    nextPausedByUser = false
                    nextStoppedByUser = false
                }
            }

            val updated = StateSnapshot(
                state = target,
                activeSessionId = nextSessionId,
                pausedByUser = nextPausedByUser,
                stoppedByUser = nextStoppedByUser,
                lastReason = reason,
                updatedAtMs = nowMs
            )
            _snapshot.value = updated
            return TransitionOutcome(ok = true, snapshot = updated)
        }
    }

    fun isActiveExecutionState(): Boolean {
        val s = _snapshot.value.state
        return s == EngineState.RUNNING || s == EngineState.VERIFYING || s == EngineState.SAVING
    }
}
