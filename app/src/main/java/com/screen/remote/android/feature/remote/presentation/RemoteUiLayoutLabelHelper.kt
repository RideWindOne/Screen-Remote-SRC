package com.screen.remote.android.feature.remote.presentation

import com.screen.remote.android.feature.remote.model.RemoteUiLayoutLabelSource
import com.screen.remote.android.feature.remote.model.RemoteUiLayoutNodeKind

internal data class ParsedLabel(
    val text: String,
    val source: RemoteUiLayoutLabelSource,
)

internal val WHITESPACE_REGEX = Regex("""\s+""")
private val CAMEL_CASE_REGEX = Regex("([a-z])([A-Z])")
private val RESOURCE_SEPARATOR_REGEX = Regex("""[_\-.]+""")
private val COMMON_RESOURCE_GENERIC_TOKENS =
    setOf(
        "btn",
        "iv",
        "img",
        "icon",
        "layout",
        "view",
        "container",
        "item",
        "tv",
        "et",
        "ll",
        "rl",
        "fl",
        "ali",
        "user",
        "guide",
        "image",
        "navigation",
        "bar",
        "label",
        "labels",
        "group",
        "small",
    )
private val GENERIC_LABELS =
    setOf(
        "divider",
        "separator",
        "icon",
        "image",
        "background",
        "lottie",
        "animation",
        "button",
        "toggle",
        "checkbox",
        "radio",
        "switch",
        "view",
        "layout",
        "container",
        "prefix",
        "suffix",
        "start",
        "end",
        "left",
        "right",
    )
private val SYMBOL_ONLY_LABELS = setOf("✓", "✔", "☑", "√", "v", "V")

internal fun normalizeLabel(rawValue: String): String = rawValue.replace(WHITESPACE_REGEX, " ").trim()

internal fun buildLabel(
    kind: RemoteUiLayoutNodeKind,
    text: String,
    contentDescription: String,
    resourceId: String,
    password: Boolean,
    descendantSummary: DescendantSummary,
): ParsedLabel {
    val sanitizedText = sanitizePrimaryLabel(text, kind)
    if (sanitizedText.isNotBlank()) {
        return ParsedLabel(sanitizedText.take(48), RemoteUiLayoutLabelSource.TEXT)
    }

    val sanitizedContentDescription = sanitizePrimaryLabel(contentDescription, kind)
    if (sanitizedContentDescription.isNotBlank()) {
        return ParsedLabel(sanitizedContentDescription.take(48), RemoteUiLayoutLabelSource.CONTENT_DESCRIPTION)
    }

    if (kind in setOf(RemoteUiLayoutNodeKind.INPUT, RemoteUiLayoutNodeKind.BUTTON)) {
        descendantSummary.primaryLabel?.let { descendantLabel ->
            return descendantLabel.copy(text = descendantLabel.text.take(48))
        }
    }

    val resourceName =
        resourceId
            .substringAfterLast('/')
            .substringAfterLast(':')
            .trim()

    if (
        resourceName.isNotBlank() &&
        !isObfuscatedResourceName(resourceName) &&
        shouldUseResourceFallback(kind)
    ) {
        if (isArrowLikeResourceName(resourceName) && kind in setOf(
                RemoteUiLayoutNodeKind.IMAGE,
                RemoteUiLayoutNodeKind.OTHER,
                RemoteUiLayoutNodeKind.BUTTON
            )
        ) {
            return ParsedLabel("", RemoteUiLayoutLabelSource.FALLBACK)
        }
        val humanized = humanizeResourceName(resourceName)
        if (isMeaningfulFallbackLabel(humanized)) {
            return ParsedLabel(humanized.take(48), RemoteUiLayoutLabelSource.RESOURCE_ID)
        }
    }

    if (password) {
        return ParsedLabel("Password", RemoteUiLayoutLabelSource.FALLBACK)
    }

    return ParsedLabel("", RemoteUiLayoutLabelSource.FALLBACK)
}

internal fun sanitizePrimaryLabel(
    rawLabel: String,
    kind: RemoteUiLayoutNodeKind,
): String {
    val label = rawLabel.trim()
    if (label.isBlank()) {
        return ""
    }

    if (isPrivateUseGlyphLabel(label)) {
        return ""
    }

    if (kind == RemoteUiLayoutNodeKind.BUTTON && isKeyboardLikeButtonLabel(label)) {
        return label
    }

    val lowered = label.lowercase()
    if (lowered in GENERIC_LABELS || (label in SYMBOL_ONLY_LABELS && kind !in setOf(
            RemoteUiLayoutNodeKind.TEXT,
            RemoteUiLayoutNodeKind.INPUT,
            RemoteUiLayoutNodeKind.BUTTON
        ))
    ) {
        return ""
    }

    if (kind == RemoteUiLayoutNodeKind.TOGGLE || kind == RemoteUiLayoutNodeKind.IMAGE || kind == RemoteUiLayoutNodeKind.OTHER) {
        if (label.length <= 1 || isSuspiciousShortCodeLabel(label)) {
            return ""
        }
    }

    return label
}

internal fun shouldUseResourceFallback(kind: RemoteUiLayoutNodeKind): Boolean =
    kind == RemoteUiLayoutNodeKind.INPUT ||
        kind == RemoteUiLayoutNodeKind.TEXT ||
        kind == RemoteUiLayoutNodeKind.BUTTON ||
        kind == RemoteUiLayoutNodeKind.IMAGE

internal fun isMeaningfulFallbackLabel(label: String): Boolean {
    val lowered = label.trim().lowercase()
    return lowered.isNotBlank() &&
        lowered !in GENERIC_LABELS &&
        !isSuspiciousShortCodeLabel(label)
}

internal fun isObfuscatedResourceName(resourceName: String): Boolean {
    val lowered = resourceName.lowercase()
    return lowered == "obfuscated" ||
        lowered.contains("resource_name_obfuscated") ||
        lowered.contains("resource-name-obfuscated")
}

internal fun isPrivateUseGlyphLabel(label: String): Boolean {
    val visibleCharacters = label.filterNot(Char::isWhitespace)
    return visibleCharacters.isNotEmpty() &&
        visibleCharacters.all { character ->
            character.code in 0xE000..0xF8FF
        }
}

internal fun humanizeResourceName(resourceName: String): String {
    val normalized =
        resourceName
            .replace(CAMEL_CASE_REGEX, "$1 $2")
            .replace(RESOURCE_SEPARATOR_REGEX, " ")
            .trim()

    val tokens =
        normalized
            .split(' ')
            .map { it.trim() }
            .filter { it.isNotBlank() }

    val meaningfulTokens =
        tokens.filterNot { token -> token.lowercase() in COMMON_RESOURCE_GENERIC_TOKENS }

    if (tokens.isNotEmpty() && meaningfulTokens.isEmpty()) {
        return ""
    }

    return meaningfulTokens
        .ifEmpty { tokens }
        .joinToString(" ") { token ->
            when (token.lowercase()) {
                "qq" -> "QQ"
                "wx" -> "WX"
                "wechat" -> "WeChat"
                "alipay" -> "Alipay"
                "tb" -> "TB"
                "onekey" -> "OneKey"
                "ctid" -> "CTID"
                else -> token.replaceFirstChar { char -> char.uppercase() }
            }
        }.ifBlank { resourceName }
}

internal fun isArrowLikeResourceName(resourceName: String): Boolean {
    val lowered = resourceName.lowercase()
    return lowered.contains("arrow") ||
        lowered.contains("dropdown") ||
        lowered.contains("expand") ||
        lowered.contains("chevron") ||
        lowered.contains("caret") ||
        lowered.contains("spinner") ||
        lowered.contains("region_image") ||
        lowered.contains("regionimage")
}

internal fun isSuspiciousShortCodeLabel(label: String): Boolean {
    if (label.any { it.code in 0x4E00..0x9FFF }) {
        return false
    }

    val tokens =
        label
            .lowercase()
            .split(' ')
            .map { it.trim() }
            .filter { it.isNotBlank() }

    if (tokens.isEmpty()) {
        return false
    }

    return if (tokens.size >= 2) {
        tokens.all { it.length <= 4 && it.any(Char::isLetter) }
    } else {
        tokens.single().length <= 3 && tokens.single().any(Char::isLetter)
    }
}

internal fun isKeyboardLikeButtonLabel(label: String): Boolean =
    label.length == 1 && (label.first().isDigit() || label in setOf(".", ",", "*", "#")) ||
        label in setOf("删除", "退格", "完成", "确定", "下一步", "ABC", "123")
