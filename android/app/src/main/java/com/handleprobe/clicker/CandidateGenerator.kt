package com.handleprobe.clicker

import java.math.BigInteger
import java.text.NumberFormat
import java.util.Locale

enum class TargetPlatform {
    INSTAGRAM,
    TELEGRAM
}

enum class GenerationMode {
    FIXED_LENGTH,
    WILDCARD_PATTERN,
    CUSTOM_LIST
}

enum class OrderMode {
    SEQUENTIAL,
    SMART_RANDOM_SHUFFLE
}

enum class QuickPosition {
    PREFIX,
    SUFFIX,
    BOTH
}

enum class InputSpeedMode {
    INSTANT_PASTE,
    ULTRA_FAST_KEYSTROKES
}

data class CharSetConfig(
    val includeLowercase: Boolean = true,
    val includeDigits: Boolean = true,
    val includeUnderscore: Boolean = false,
    val includeDot: Boolean = false,
    val excludeChars: String = ""
) {
    fun buildCharset(platform: TargetPlatform = TargetPlatform.INSTAGRAM): String {
        val excluded = excludeChars.lowercase(Locale.US).toSet()
        return buildString {
            if (includeLowercase) {
                for (ch in 'a'..'z') if (ch !in excluded) append(ch)
            }
            if (includeDigits) {
                for (ch in '0'..'9') if (ch !in excluded) append(ch)
            }
            if (includeUnderscore && '_' !in excluded) append('_')
            if (platform == TargetPlatform.INSTAGRAM && includeDot && '.' !in excluded) append('.')
        }
    }
}

data class IndexedCandidate(
    val index: Long,
    val length: Int,
    val value: String,
    val categoryTag: String,
    val importIndex: Int = 0
)

object CandidateGenerator {

    private const val GOLDEN_RATIO_MIX = -7046029254386353131L // 0x9E3779B97F4A7C15L

    fun normalizeUsername(raw: String): String {
        return raw.trim().trimStart('@').lowercase(Locale.US)
    }

    fun sanitizeAffixInput(raw: String, platform: TargetPlatform = TargetPlatform.INSTAGRAM): String {
        return raw
            .lowercase(Locale.US)
            .filter {
                it in 'a'..'z' ||
                    it in '0'..'9' ||
                    it == '_' ||
                    (platform == TargetPlatform.INSTAGRAM && it == '.')
            }
            .take(20)
    }

    fun sanitizePatternInput(raw: String, platform: TargetPlatform = TargetPlatform.INSTAGRAM): String {
        return raw
            .lowercase(Locale.US)
            .filter {
                it == '*' ||
                    it in 'a'..'z' ||
                    it in '0'..'9' ||
                    it == '_' ||
                    (platform == TargetPlatform.INSTAGRAM && it == '.')
            }
            .take(32)
    }

    fun isWildcardSlot(ch: Char, underscoreAsWildcard: Boolean): Boolean {
        return ch == '*' || (underscoreAsWildcard && ch == '_')
    }

    fun minLengthForPlatform(platform: TargetPlatform): Int {
        return if (platform == TargetPlatform.TELEGRAM) 5 else 1
    }

    fun recommendedMinLengthForPlatform(platform: TargetPlatform): Int {
        return if (platform == TargetPlatform.TELEGRAM) 5 else 4
    }

    fun maxLengthForPlatform(platform: TargetPlatform): Int {
        return if (platform == TargetPlatform.TELEGRAM) 32 else 30
    }

    fun allowedLengthsForPlatform(platform: TargetPlatform): List<Int> {
        return if (platform == TargetPlatform.TELEGRAM) listOf(5, 6, 7) else listOf(4, 5, 6)
    }

    fun clampLengthForPlatform(length: Int, platform: TargetPlatform): Int {
        return length.coerceIn(minLengthForPlatform(platform), maxLengthForPlatform(platform))
    }

    fun parseImportedList(rawText: String): List<String> {
        val seen = LinkedHashSet<String>()
        val tokens = rawText.split(Regex("[\\r\\n,;\\s]+"))
        for (tok in tokens) {
            val clean = normalizeUsername(tok)
            if (clean.isNotEmpty()) seen.add(clean)
        }
        return seen.toList()
    }

    fun resolveEffectivePattern(
        rawPattern: String,
        quickPosition: QuickPosition = QuickPosition.BOTH,
        targetTotalLength: Int = 5,
        underscoreAsWildcard: Boolean = true,
        platform: TargetPlatform = TargetPlatform.INSTAGRAM
    ): String {
        val clean = sanitizePatternInput(rawPattern, platform)
        if (clean.isEmpty()) return ""
        if (clean.any { isWildcardSlot(it, underscoreAsWildcard) }) return clean

        val safeTarget = clampLengthForPlatform(targetTotalLength, platform)
        val padNeeded = maxOf(1, safeTarget - clean.length)
        return when (quickPosition) {
            QuickPosition.PREFIX -> "*".repeat(padNeeded) + clean
            QuickPosition.SUFFIX -> clean + "*".repeat(padNeeded)
            QuickPosition.BOTH -> {
                val remaining = safeTarget - clean.length
                if (remaining >= 2) {
                    val left = remaining / 2
                    val right = remaining - left
                    "*".repeat(left) + clean + "*".repeat(right)
                } else {
                    "*$clean*"
                }
            }
        }
    }

    fun hasFourConsecutiveSameChars(candidate: String): Boolean {
        var consecutiveCount = 1
        for (i in 1 until candidate.length) {
            if (candidate[i] == candidate[i - 1]) {
                consecutiveCount++
                if (consecutiveCount >= 4) return true
            } else {
                consecutiveCount = 1
            }
        }
        return false
    }

    fun isValidHandle(
        candidate: String,
        allowFourRepeat: Boolean = false,
        platform: TargetPlatform = TargetPlatform.INSTAGRAM,
        minLength: Int? = null,
        maxLength: Int? = null,
        excludeChars: String = ""
    ): Boolean {
        val norm = normalizeUsername(candidate)
        if (norm.isEmpty()) return false

        val minBound = minLength ?: minLengthForPlatform(platform)
        val maxBound = maxLength ?: maxLengthForPlatform(platform)
        if (norm.length < minBound || norm.length > maxBound) return false

        if (excludeChars.isNotEmpty()) {
            val excluded = excludeChars.lowercase(Locale.US).toSet()
            if (norm.any { it in excluded }) return false
        }

        if (platform == TargetPlatform.TELEGRAM) {
            if (norm.length < 5) return false
            if (norm.contains('.')) return false
            if (norm.first() !in 'a'..'z') return false
            if (norm.endsWith('_') || norm.contains("__")) return false
            if (!norm.all { it in 'a'..'z' || it in '0'..'9' || it == '_' }) return false
            if (!allowFourRepeat && hasFourConsecutiveSameChars(norm)) return false
            return true
        }

        if (!norm.all { it in 'a'..'z' || it in '0'..'9' || it == '_' || it == '.' }) return false
        if (norm.all { it.isDigit() }) return false
        if (norm.startsWith('.') || norm.endsWith('.')) return false
        if (norm.contains("..")) return false
        if (!allowFourRepeat && hasFourConsecutiveSameChars(norm)) return false
        return true
    }

    fun computeExactCombinations(
        mode: GenerationMode,
        fixedLength: Int,
        patternMask: String,
        charsetSize: Int,
        quickPosition: QuickPosition = QuickPosition.BOTH,
        underscoreAsWildcard: Boolean = true,
        platform: TargetPlatform = TargetPlatform.INSTAGRAM,
        minLength: Int = fixedLength,
        maxLength: Int = fixedLength,
        prefix: String = "",
        suffix: String = "",
        importedListSize: Int = 0
    ): BigInteger {
        if (mode == GenerationMode.CUSTOM_LIST) {
            return BigInteger.valueOf(importedListSize.coerceAtLeast(0).toLong())
        }
        if (charsetSize <= 0) return BigInteger.ZERO
        val base = BigInteger.valueOf(charsetSize.toLong())

        if (mode == GenerationMode.WILDCARD_PATTERN) {
            val effective = resolveEffectivePattern(
                rawPattern = patternMask,
                quickPosition = quickPosition,
                targetTotalLength = fixedLength,
                underscoreAsWildcard = underscoreAsWildcard,
                platform = platform
            )
            if (effective.isEmpty()) return BigInteger.ZERO
            val wildcards = effective.count { isWildcardSlot(it, underscoreAsWildcard) }
            return if (wildcards == 0) BigInteger.ONE else base.pow(wildcards)
        }

        val low = clampLengthForPlatform(minLength, platform)
        val high = clampLengthForPlatform(maxOf(low, maxLength), platform)
        var total = BigInteger.ZERO
        val affixLen = prefix.length + suffix.length
        for (len in low..high) {
            if (affixLen > len) continue
            val freeSlots = len - affixLen
            total = total.add(if (freeSlots == 0) BigInteger.ONE else base.pow(freeSlots))
        }
        return total
    }

    fun formatVariantPreview(
        mode: GenerationMode,
        fixedLength: Int,
        patternMask: String,
        charsetSize: Int,
        quickPosition: QuickPosition = QuickPosition.BOTH,
        underscoreAsWildcard: Boolean = true,
        platform: TargetPlatform = TargetPlatform.INSTAGRAM,
        minLength: Int = fixedLength,
        maxLength: Int = fixedLength,
        prefix: String = "",
        suffix: String = "",
        importedListSize: Int = 0
    ): String {
        if (mode == GenerationMode.CUSTOM_LIST) {
            return "Import -> $importedListSize items"
        }
        if (charsetSize <= 0) return "Select [a-z] or [0-9]"

        val count = computeExactCombinations(
            mode = mode,
            fixedLength = fixedLength,
            patternMask = patternMask,
            charsetSize = charsetSize,
            quickPosition = quickPosition,
            underscoreAsWildcard = underscoreAsWildcard,
            platform = platform,
            minLength = minLength,
            maxLength = maxLength,
            prefix = prefix,
            suffix = suffix,
            importedListSize = importedListSize
        )
        val formatted = NumberFormat.getIntegerInstance(Locale.US).format(count)
        return if (mode == GenerationMode.WILDCARD_PATTERN) {
            val effective = resolveEffectivePattern(
                rawPattern = patternMask,
                quickPosition = quickPosition,
                targetTotalLength = fixedLength,
                underscoreAsWildcard = underscoreAsWildcard,
                platform = platform
            )
            if (effective.isEmpty()) "Enter pattern (e.g. uzb**, *uzb*)" else "$effective -> $formatted"
        } else {
            val low = clampLengthForPlatform(minLength, platform)
            val high = clampLengthForPlatform(maxOf(low, maxLength), platform)
            val rangeLabel = if (low == high) "${low}-Char" else "${low}–${high} Char"
            "$rangeLabel -> $formatted"
        }
    }

    fun categoryLabel(
        mode: GenerationMode,
        length: Int,
        effectiveMask: String = "",
        platform: TargetPlatform = TargetPlatform.INSTAGRAM
    ): String {
        val prefix = if (platform == TargetPlatform.TELEGRAM) "TG · " else "IG · "
        return when (mode) {
            GenerationMode.FIXED_LENGTH -> "$prefix${length}-Char"
            GenerationMode.WILDCARD_PATTERN -> {
                if (effectiveMask.isNotEmpty()) "${prefix}Pattern ($effectiveMask)" else "${prefix}Pattern"
            }
            GenerationMode.CUSTOM_LIST -> "${prefix}Import"
        }
    }

    fun createSequence(
        mode: GenerationMode,
        fixedLength: Int,
        patternMask: String,
        charSetConfig: CharSetConfig,
        orderMode: OrderMode,
        shuffleSeed: Long,
        startIndex: Long = 0L,
        quickPosition: QuickPosition = QuickPosition.BOTH,
        underscoreAsWildcard: Boolean = true,
        platform: TargetPlatform = TargetPlatform.INSTAGRAM,
        minLength: Int = fixedLength,
        maxLength: Int = fixedLength,
        startLength: Int = minLength,
        prefix: String = "",
        suffix: String = "",
        contains: String = "",
        importedList: List<String> = emptyList(),
        startImportIndex: Int = 0
    ): Sequence<IndexedCandidate> {
        if (mode == GenerationMode.CUSTOM_LIST) {
            val cleanList = importedList
                .map { normalizeUsername(it) }
                .distinct()
            val safeIdx = startImportIndex.coerceIn(0, cleanList.size)
            val category = categoryLabel(mode, 0, "", platform)
            return sequence {
                for (i in safeIdx until cleanList.size) {
                    val item = cleanList[i]
                    if (isValidHandle(
                            candidate = item,
                            allowFourRepeat = false,
                            platform = platform,
                            excludeChars = charSetConfig.excludeChars
                        ) && (contains.isEmpty() || item.contains(contains, ignoreCase = true))
                    ) {
                        yield(
                            IndexedCandidate(
                                index = i.toLong(),
                                length = item.length,
                                value = item,
                                categoryTag = category,
                                importIndex = i + 1
                            )
                        )
                    }
                }
            }
        }

        val charset = charSetConfig.buildCharset(platform)
        if (charset.isEmpty()) return emptySequence()

        val safeLength = clampLengthForPlatform(fixedLength, platform)
        val cleanPrefix = sanitizeAffixInput(prefix, platform)
        val cleanSuffix = sanitizeAffixInput(suffix, platform)
        val cleanContains = sanitizeAffixInput(contains, platform)

        if (mode == GenerationMode.WILDCARD_PATTERN) {
            val effectiveMask = resolveEffectivePattern(
                rawPattern = patternMask,
                quickPosition = quickPosition,
                targetTotalLength = safeLength,
                underscoreAsWildcard = underscoreAsWildcard,
                platform = platform
            )
            if (effectiveMask.isEmpty()) return emptySequence()
            if (platform == TargetPlatform.TELEGRAM && effectiveMask.length < 5) return emptySequence()

            val wildcardPositions = effectiveMask.indices.filter {
                isWildcardSlot(effectiveMask[it], underscoreAsWildcard)
            }
            val exactTotal = computeExactCombinations(
                mode = GenerationMode.WILDCARD_PATTERN,
                fixedLength = safeLength,
                patternMask = effectiveMask,
                charsetSize = charset.length,
                quickPosition = quickPosition,
                underscoreAsWildcard = underscoreAsWildcard,
                platform = platform
            )
            if (exactTotal <= BigInteger.ZERO) return emptySequence()

            val maxSupported = BigInteger.ONE.shiftLeft(62)
            val totalLong = if (exactTotal >= maxSupported) maxSupported.toLong() else exactTotal.toLong()
            val fixedTextOnly = buildString {
                for (ch in effectiveMask) {
                    if (!isWildcardSlot(ch, underscoreAsWildcard)) append(ch)
                }
            }
            val allowFourRepeat = hasFourConsecutiveSameChars(fixedTextOnly)
            val category = categoryLabel(mode, effectiveMask.length, effectiveMask, platform)
            val safeStart = startIndex.coerceIn(0L, totalLong)

            return sequence {
                var cursor = safeStart
                while (cursor < totalLong) {
                    val mapped = if (orderMode == OrderMode.SEQUENTIAL) {
                        cursor
                    } else {
                        feistelPermute(cursor, totalLong, shuffleSeed)
                    }
                    val candidate = decodeWildcardMask(mapped, effectiveMask, wildcardPositions, charset)
                    if ((cleanContains.isEmpty() || candidate.contains(cleanContains)) &&
                        isValidHandle(
                            candidate = candidate,
                            allowFourRepeat = allowFourRepeat,
                            platform = platform,
                            minLength = minLengthForPlatform(platform),
                            maxLength = maxLengthForPlatform(platform),
                            excludeChars = charSetConfig.excludeChars
                        )
                    ) {
                        yield(
                            IndexedCandidate(
                                index = cursor,
                                length = candidate.length,
                                value = candidate,
                                categoryTag = category
                            )
                        )
                    }
                    cursor++
                }
            }
        }

        // FIXED_LENGTH across [minLength .. maxLength]
        val low = clampLengthForPlatform(minLength, platform)
        val high = clampLengthForPlatform(maxOf(low, maxLength), platform)
        val resumeLen = startLength.coerceIn(low, high)
        val base = BigInteger.valueOf(charset.length.toLong())
        val maxSupported = BigInteger.ONE.shiftLeft(62)

        return sequence {
            for (len in resumeLen..high) {
                if (cleanPrefix.length + cleanSuffix.length > len) continue
                val freeSlots = len - cleanPrefix.length - cleanSuffix.length
                val mask = cleanPrefix + "*".repeat(freeSlots) + cleanSuffix
                val wildcardPositions = mask.indices.filter { mask[it] == '*' }
                val exactLenTotal = if (freeSlots == 0) BigInteger.ONE else base.pow(freeSlots)
                val totalLong = if (exactLenTotal >= maxSupported) maxSupported.toLong() else exactLenTotal.toLong()
                var cursor = if (len == resumeLen) startIndex.coerceIn(0L, totalLong) else 0L
                val category = categoryLabel(GenerationMode.FIXED_LENGTH, len, "", platform)

                while (cursor < totalLong) {
                    val mapped = if (orderMode == OrderMode.SEQUENTIAL) {
                        cursor
                    } else {
                        feistelPermute(cursor, totalLong, shuffleSeed xor len.toLong())
                    }
                    val candidate = decodeWildcardMask(mapped, mask, wildcardPositions, charset)
                    if ((cleanContains.isEmpty() || candidate.contains(cleanContains)) &&
                        isValidHandle(
                            candidate = candidate,
                            allowFourRepeat = hasFourConsecutiveSameChars(cleanPrefix + cleanSuffix),
                            platform = platform,
                            minLength = len,
                            maxLength = len,
                            excludeChars = charSetConfig.excludeChars
                        )
                    ) {
                        yield(
                            IndexedCandidate(
                                index = cursor,
                                length = len,
                                value = candidate,
                                categoryTag = category
                            )
                        )
                    }
                    cursor++
                }
            }
        }
    }

    private fun decodeWildcardMask(
        index: Long,
        mask: String,
        wildcardPositions: List<Int>,
        charset: String
    ): String {
        if (wildcardPositions.isEmpty()) return mask
        val base = charset.length.toLong()
        val chars = mask.toCharArray()
        var remainder = index
        for (i in wildcardPositions.size - 1 downTo 0) {
            val slot = wildcardPositions[i]
            val digit = (remainder % base).toInt()
            chars[slot] = charset[digit]
            remainder /= base
        }
        return String(chars)
    }

    private fun feistelPermute(index: Long, total: Long, seed: Long): Long {
        if (total <= 1L) return 0L
        var bits = 2
        while (bits < 62 && (1L shl bits) < total) {
            bits += 2
        }
        val halfBits = bits / 2
        val halfMask = (1L shl halfBits) - 1L

        var current = index
        do {
            var left = (current ushr halfBits) and halfMask
            var right = current and halfMask
            for (round in 0 until 4) {
                val roundKey = seed xor (round.toLong() * GOLDEN_RATIO_MIX)
                val f = mix64(right xor roundKey) and halfMask
                val nextLeft = right
                val nextRight = left xor f
                left = nextLeft
                right = nextRight
            }
            current = (left shl halfBits) or right
        } while (current >= total)

        return current
    }

    private fun mix64(zInput: Long): Long {
        var z = zInput + GOLDEN_RATIO_MIX
        z = (z xor (z ushr 30)) * -4658895280553007687L // 0xBF58476D1CE4E5B9L
        z = (z xor (z ushr 27)) * -7723592293110705685L // 0x94D049BB133111EBL
        return z xor (z ushr 31)
    }
}
