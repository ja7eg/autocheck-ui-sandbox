package com.handleprobe.clicker

import android.os.Build
import android.view.accessibility.AccessibilityNodeInfo

data class UiInspectionSnapshot(
    val detected: Boolean,
    val packageName: String,
    val hasEditableInput: Boolean,
    val observedInputText: String,
    val visibleTexts: List<String>
)

interface PlatformUiAdapter {
    val platform: TargetPlatform
    fun inspect(root: AccessibilityNodeInfo): UiInspectionSnapshot
}

object PlatformUiAdapterRegistry {
    private val adapters: Map<TargetPlatform, PlatformUiAdapter> = mapOf(
        TargetPlatform.INSTAGRAM to InstagramUiAdapter(),
        TargetPlatform.TELEGRAM to TelegramUiAdapter()
    )

    fun forPlatform(platform: TargetPlatform): PlatformUiAdapter {
        return adapters[platform] ?: InstagramUiAdapter()
    }
}

private fun collectVisibleNodes(
    root: AccessibilityNodeInfo,
    maxNodes: Int = 200
): Pair<List<String>, List<AccessibilityNodeInfo>> {
    val texts = ArrayList<String>(48)
    val editables = ArrayList<AccessibilityNodeInfo>(4)
    var visited = 0

    fun walk(node: AccessibilityNodeInfo) {
        if (visited >= maxNodes) return
        visited++
        if (!node.isVisibleToUser) return

        if (node.isEditable) {
            editables.add(node)
        }
        node.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { texts.add(it) }
        node.contentDescription?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { texts.add(it) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            node.hintText?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { texts.add(it) }
        }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            walk(child)
        }
    }

    walk(root)
    return texts to editables
}

class InstagramUiAdapter : PlatformUiAdapter {
    override val platform: TargetPlatform = TargetPlatform.INSTAGRAM

    private val titleMarkers = listOf(
        "edit username",
        "изменить имя пользователя",
        "имя пользователя",
        "foydalanuvchi nomini tahrirlash",
        "username"
    )

    private val contextMarkers = listOf(
        "changing your username",
        "instagram profile address",
        "shared with threads",
        "профиль instagram",
        "имя пользователя в instagram",
        "instagram profil manzili",
        "choose a username to continue",
        "username is not available",
        "contains invalid characters"
    )

    override fun inspect(root: AccessibilityNodeInfo): UiInspectionSnapshot {
        val pkg = root.packageName?.toString().orEmpty()
        val (texts, editables) = collectVisibleNodes(root)
        val joined = texts.joinToString("\n").lowercase()
        val hasEditable = editables.isNotEmpty()
        val observedInput = editables.firstOrNull()?.text?.toString()?.trim().orEmpty()

        val hasTitle = titleMarkers.any { joined.contains(it) }
        val hasContext = contextMarkers.any { joined.contains(it) }
        val pkgLooksInstagram = pkg.contains("instagram", ignoreCase = true)

        val detected = hasEditable && hasTitle && (hasContext || pkgLooksInstagram)
        return UiInspectionSnapshot(
            detected = detected,
            packageName = pkg,
            hasEditableInput = hasEditable,
            observedInputText = observedInput,
            visibleTexts = texts
        )
    }
}

class TelegramUiAdapter : PlatformUiAdapter {
    override val platform: TargetPlatform = TargetPlatform.TELEGRAM

    private val titleMarkers = listOf(
        "username",
        "имя пользователя",
        "foydalanuvchi nomi"
    )

    private val contextMarkers = listOf(
        "https://t.me/",
        "minimum length is 5 characters",
        "you can choose a username on",
        "is available.",
        "this username is already taken",
        "sorry, this username is invalid",
        "минимальная длина — 5 символов",
        "эта ссылка откроет чат с вами",
        "kamida 5 ta belgi"
    )

    override fun inspect(root: AccessibilityNodeInfo): UiInspectionSnapshot {
        val pkg = root.packageName?.toString().orEmpty()
        val (texts, editables) = collectVisibleNodes(root)
        val joined = texts.joinToString("\n").lowercase()
        val hasEditable = editables.isNotEmpty()
        val observedInput = editables.firstOrNull()?.text?.toString()?.trim().orEmpty()

        val hasTitle = titleMarkers.any { joined.contains(it) }
        val hasContext = contextMarkers.any { joined.contains(it) }
        val pkgLooksTelegram = pkg.contains("telegram", ignoreCase = true) ||
            pkg.contains("messenger", ignoreCase = true) ||
            pkg.contains("novagram", ignoreCase = true) ||
            pkg.contains("nekogram", ignoreCase = true)

        val detected = hasEditable && hasTitle && (hasContext || pkgLooksTelegram)
        return UiInspectionSnapshot(
            detected = detected,
            packageName = pkg,
            hasEditableInput = hasEditable,
            observedInputText = observedInput,
            visibleTexts = texts
        )
    }
}
