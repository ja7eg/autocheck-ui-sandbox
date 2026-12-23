package com.handleprobe.clicker

import java.util.Locale

data class SignalValidationInput(
    val platform: TargetPlatform,
    val checkedUsername: String,
    val observedInputText: String,
    val accessibilityTexts: List<String>,
    val hasGreenIndicatorPixel: Boolean,
    val hasRedIndicatorPixel: Boolean,
    val timedOut: Boolean = false,
    val networkDisconnected: Boolean = false
)

data class ValidatedOutcome(
    val status: UsernameStatus,
    val reason: String,
    val shouldPersistAvailable: Boolean
)

object ResultValidator {

    private val rateLimitPatterns = listOf(
        "try again later",
        "too many requests",
        "rate limit",
        "please wait a few minutes",
        "flood",
        "captcha",
        "слишком много запросов",
        "попробуйте позже",
        "подождите",
        "juda ko‘p so‘rov",
        "keyinroq urinib ko‘ring"
    )

    private val networkErrorPatterns = listOf(
        "no internet",
        "network error",
        "couldn't connect",
        "connection lost",
        "offline",
        "нет подключения",
        "ошибка сети",
        "internet yo‘q",
        "tarmoq xatosi"
    )

    private val reservedPatterns = listOf(
        "available for purchase",
        "collectible",
        "reserved",
        "fragment",
        "зарезервировано",
        "доступно для покупки"
    )

    private val takenPatterns = listOf(
        "username is not available",
        "this username is already taken",
        "already taken",
        "isn't available",
        "имя пользователя недоступно",
        "имя пользователя уже занято",
        "bu foydalanuvchi nomi band"
    )

    private val invalidPatterns = listOf(
        "contains invalid characters",
        "sorry, this username is invalid",
        "choose a username to continue",
        "at least 5 characters",
        "недопустимые символы",
        "некорректное имя",
        "noto‘g‘ri belgilar"
    )

    /**
     * Strict multi-signal verification:
     * - Rejects stale UI readouts where observedInputText != checkedUsername (-> UNKNOWN).
     * - Never assumes AVAILABLE from a green pixel alone without semantic handle match.
     * - Rejects conflicting positive & negative signals (-> UNKNOWN).
     */
    fun validate(input: SignalValidationInput): ValidatedOutcome {
        val checkedNorm = CandidateGenerator.normalizeUsername(input.checkedUsername)
        val observedNorm = CandidateGenerator.normalizeUsername(input.observedInputText)

        if (input.networkDisconnected) {
            return ValidatedOutcome(
                status = UsernameStatus.NETWORK_ERROR,
                reason = "Network disconnected during verification",
                shouldPersistAvailable = false
            )
        }

        if (checkedNorm.isEmpty() || observedNorm != checkedNorm) {
            return ValidatedOutcome(
                status = UsernameStatus.UNKNOWN,
                reason = "Observed input mismatch (stale UI readout blocked)",
                shouldPersistAvailable = false
            )
        }

        if (!CandidateGenerator.isValidHandle(checkedNorm, allowFourRepeat = true, platform = input.platform)) {
            return ValidatedOutcome(
                status = UsernameStatus.INVALID,
                reason = "Failed platform handle rules",
                shouldPersistAvailable = false
            )
        }

        val joined = input.accessibilityTexts.joinToString("\n").lowercase(Locale.US)

        if (rateLimitPatterns.any { joined.contains(it) }) {
            return ValidatedOutcome(
                status = UsernameStatus.RATE_LIMITED,
                reason = "Rate limit or challenge banner detected",
                shouldPersistAvailable = false
            )
        }

        if (networkErrorPatterns.any { joined.contains(it) }) {
            return ValidatedOutcome(
                status = UsernameStatus.NETWORK_ERROR,
                reason = "Network error notice detected",
                shouldPersistAvailable = false
            )
        }

        if (input.timedOut) {
            return ValidatedOutcome(
                status = UsernameStatus.TIMEOUT,
                reason = "Verification timed out",
                shouldPersistAvailable = false
            )
        }

        val textReserved = reservedPatterns.any { joined.contains(it) }
        val textTaken = takenPatterns.any { joined.contains(it) }
        val textInvalid = invalidPatterns.any { joined.contains(it) }

        val tgAvailable = input.platform == TargetPlatform.TELEGRAM &&
            joined.contains("$checkedNorm is available")
        val igAvailable = input.platform == TargetPlatform.INSTAGRAM &&
            input.hasGreenIndicatorPixel &&
            !input.hasRedIndicatorPixel &&
            !textTaken &&
            !textInvalid &&
            !textReserved &&
            input.accessibilityTexts.any { it.trim().lowercase(Locale.US) == checkedNorm }

        if ((tgAvailable || igAvailable) && (input.hasRedIndicatorPixel || textTaken || textInvalid)) {
            return ValidatedOutcome(
                status = UsernameStatus.UNKNOWN,
                reason = "Conflicting availability signals",
                shouldPersistAvailable = false
            )
        }

        if (textReserved) {
            return ValidatedOutcome(
                status = UsernameStatus.RESERVED,
                reason = "Collectible or reserved username",
                shouldPersistAvailable = false
            )
        }

        if (textInvalid) {
            return ValidatedOutcome(
                status = UsernameStatus.INVALID,
                reason = "Platform rejected format/characters",
                shouldPersistAvailable = false
            )
        }

        if (textTaken || (input.hasRedIndicatorPixel && !input.hasGreenIndicatorPixel)) {
            return ValidatedOutcome(
                status = UsernameStatus.TAKEN,
                reason = "Confirmed unavailable",
                shouldPersistAvailable = false
            )
        }

        if (tgAvailable || igAvailable) {
            return ValidatedOutcome(
                status = UsernameStatus.AVAILABLE,
                reason = "Multi-signal availability verified",
                shouldPersistAvailable = true
            )
        }

        return ValidatedOutcome(
            status = UsernameStatus.UNKNOWN,
            reason = if (input.hasGreenIndicatorPixel) {
                "Green pixel without semantic confirmation -> UNKNOWN"
            } else {
                "Insufficient confirmation signals"
            },
            shouldPersistAvailable = false
        )
    }
}
