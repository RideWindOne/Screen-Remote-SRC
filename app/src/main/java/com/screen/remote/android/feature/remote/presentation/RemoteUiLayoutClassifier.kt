package com.screen.remote.android.feature.remote.presentation

import com.screen.remote.android.feature.remote.model.RemoteUiLayoutBounds
import com.screen.remote.android.feature.remote.model.RemoteUiLayoutLabelSource
import com.screen.remote.android.feature.remote.model.RemoteUiLayoutNode
import com.screen.remote.android.feature.remote.model.RemoteUiLayoutNodeKind
import org.w3c.dom.Element
import org.w3c.dom.Node

internal data class DescendantSummary(
    val hasInput: Boolean,
    val hasText: Boolean,
    val hasButton: Boolean,
    val hasCheckIndicator: Boolean,
    val firstTextLabel: ParsedLabel?,
    val firstContentDescriptionLabel: ParsedLabel?,
) {
    val primaryLabel: ParsedLabel?
        get() = firstTextLabel ?: firstContentDescriptionLabel
}

internal fun Element.childElements(): List<Element> {
    val result = mutableListOf<Element>()
    val nodeList = childNodes
    for (index in 0 until nodeList.length) {
        val child = nodeList.item(index)
        if (child.nodeType == Node.ELEMENT_NODE) {
            result += child as Element
        }
    }
    return result
}

internal fun looksLikeCheckableContainer(node: RemoteUiLayoutNode): Boolean {
    val lowered = node.resourceId.lowercase()
    return lowered.contains("check") ||
        lowered.contains("checkbox") ||
        lowered.contains("confirm") ||
        lowered.contains("agree") ||
        lowered.contains("accept") ||
        lowered.contains("consent") ||
        lowered.contains("policy") ||
        node.hasCheckIndicatorDescendant
}

internal fun classifyNode(
    className: String,
    resourceId: String,
    contentDescription: String,
    bounds: RemoteUiLayoutBounds,
    clickable: Boolean,
    focusable: Boolean,
    checkable: Boolean,
    inAgreementGroup: Boolean,
    descendantSummary: DescendantSummary,
): RemoteUiLayoutNodeKind {
    val shortName = className.substringAfterLast('.')
    return when {
        shortName.contains("EditText", ignoreCase = true) ||
            shortName.contains("TextInput", ignoreCase = true) ||
            shortName.contains("AutoComplete", ignoreCase = true) -> RemoteUiLayoutNodeKind.INPUT

        checkable ||
            shortName.contains("CompoundButton", ignoreCase = true) ||
            shortName.contains("CheckBox", ignoreCase = true) ||
            shortName.contains("Switch", ignoreCase = true) ||
            shortName.contains("Toggle", ignoreCase = true) ||
            shortName.contains("RadioButton", ignoreCase = true) -> RemoteUiLayoutNodeKind.TOGGLE

        looksLikeSemanticToggle(
            className = className,
            resourceId = resourceId,
            contentDescription = contentDescription,
            bounds = bounds,
            clickable = clickable,
            focusable = focusable,
            inAgreementGroup = inAgreementGroup,
        ) -> RemoteUiLayoutNodeKind.TOGGLE

        shortName.contains("Button", ignoreCase = true) ||
            shortName.contains("Chip", ignoreCase = true) -> RemoteUiLayoutNodeKind.BUTTON

        shortName.contains("Image", ignoreCase = true) -> RemoteUiLayoutNodeKind.IMAGE

        shortName.contains("TextView", ignoreCase = true) ||
            shortName.contains("Text", ignoreCase = true) -> RemoteUiLayoutNodeKind.TEXT

        looksLikeCustomToggleView(
            className = className,
            resourceId = resourceId,
            bounds = bounds,
            clickable = clickable,
            focusable = focusable,
        ) -> RemoteUiLayoutNodeKind.TOGGLE

        looksLikeCustomButton(
            resourceId = resourceId,
            bounds = bounds,
            clickable = clickable,
            descendantSummary = descendantSummary,
        ) -> RemoteUiLayoutNodeKind.BUTTON

        shortName.contains("Layout", ignoreCase = true) ||
            shortName.contains("ViewGroup", ignoreCase = true) ||
            shortName.contains("RecyclerView", ignoreCase = true) ||
            shortName.contains("ListView", ignoreCase = true) ||
            shortName.contains("ScrollView", ignoreCase = true) ||
            shortName.contains("WebView", ignoreCase = true) -> RemoteUiLayoutNodeKind.CONTAINER

        else -> RemoteUiLayoutNodeKind.OTHER
    }
}

internal fun looksLikeSemanticToggle(
    className: String,
    resourceId: String,
    contentDescription: String,
    bounds: RemoteUiLayoutBounds,
    clickable: Boolean,
    focusable: Boolean,
    inAgreementGroup: Boolean,
): Boolean {
    val width = bounds.width
    val height = bounds.height
    if (width !in 16..200 || height !in 16..200) {
        return false
    }

    val larger = maxOf(width, height).toFloat()
    val smaller = minOf(width, height).coerceAtLeast(1).toFloat()
    if (larger / smaller > 3.2f) {
        return false
    }

    val loweredResource = resourceId.lowercase()
    val loweredDescription = contentDescription.lowercase()
    val hasToggleResource =
        loweredResource.contains(":id/scb_") ||
            loweredResource.contains("/scb_") ||
            loweredResource.contains("checkbox") ||
            loweredResource.contains("check_box") ||
            loweredResource.contains("protocol_checkbox") ||
            loweredResource.contains("confirm_container") ||
            loweredResource.contains("agree") ||
            loweredResource.contains("consent") ||
            loweredResource.contains("toggle") ||
            loweredResource.contains("radio")
    val hasToggleDescription =
        loweredDescription.contains("勾选") ||
            loweredDescription.contains("复选") ||
            loweredDescription.contains("已选中") ||
            loweredDescription.contains("未选中") ||
            loweredDescription.contains("同意协议") ||
            loweredDescription.contains("checkbox") ||
            loweredDescription.contains("checked") ||
            loweredDescription.contains("unchecked") ||
            loweredDescription.contains("selected") ||
            loweredDescription.contains("unselected")

    if (hasToggleResource || hasToggleDescription) {
        return clickable || focusable || contentDescription.isNotBlank()
    }

    val shortName = className.substringAfterLast('.')
    val canBeAgreementIndicator =
        shortName.contains("Image", ignoreCase = true) ||
            shortName.contains("Button", ignoreCase = true) ||
            shortName.equals("View", ignoreCase = true)
    return inAgreementGroup &&
        canBeAgreementIndicator &&
        (clickable || focusable) &&
        width <= 96 &&
        height <= 96
}

internal fun looksLikeCustomButton(
    resourceId: String,
    bounds: RemoteUiLayoutBounds,
    clickable: Boolean,
    descendantSummary: DescendantSummary,
): Boolean {
    if (!clickable || descendantSummary.hasInput || descendantSummary.primaryLabel == null) {
        return false
    }
    if (bounds.width < 180 || bounds.height !in 60..240) {
        return false
    }

    val loweredResource = resourceId.lowercase()
    return loweredResource.contains("button") ||
        loweredResource.contains("_btn") ||
        loweredResource.contains("btn_") ||
        loweredResource.contains("login") ||
        loweredResource.contains("submit") ||
        loweredResource.contains("continue") ||
        loweredResource.contains("next") ||
        loweredResource.contains("verify") ||
        loweredResource.contains("confirm")
}

internal fun looksLikeCustomToggleView(
    className: String,
    resourceId: String,
    bounds: RemoteUiLayoutBounds,
    clickable: Boolean,
    focusable: Boolean,
): Boolean {
    if (!clickable && !focusable) {
        return false
    }

    val shortName = className.substringAfterLast('.')
    if (!shortName.equals("View", ignoreCase = true)) {
        return false
    }

    val loweredResourceId = resourceId.lowercase()
    val matchesToggleResource =
        loweredResourceId.contains(":id/scb_") ||
            loweredResourceId.contains("/scb_") ||
            loweredResourceId.contains("check") ||
            loweredResourceId.contains("toggle") ||
            loweredResourceId.contains("switch") ||
            loweredResourceId.contains("radio")
    if (!matchesToggleResource) {
        return false
    }

    val width = bounds.width
    val height = bounds.height
    if (width !in 16..96 || height !in 16..96) {
        return false
    }

    val larger = maxOf(width, height).toFloat()
    val smaller = minOf(width, height).coerceAtLeast(1).toFloat()
    return larger / smaller <= 1.8f
}

internal fun summarizeDescendants(element: Element): DescendantSummary {
    var hasInput = false
    var hasText = false
    var hasButton = false
    var hasCheckIndicator = false
    var firstTextLabel: ParsedLabel? = null
    var firstContentDescriptionLabel: ParsedLabel? = null

    val childNodeElements =
        element
            .childElements()
            .filter { it.tagName == "node" }

    childNodeElements.forEach { child ->
        val childClassName = child.getAttribute("class").trim()
        val childKind = classifyDescendantKind(childClassName)
        when (childKind) {
            RemoteUiLayoutNodeKind.INPUT -> hasInput = true
            RemoteUiLayoutNodeKind.TEXT -> hasText = true
            RemoteUiLayoutNodeKind.BUTTON -> hasButton = true
            else -> Unit
        }

        val childText = normalizeLabel(child.getAttribute("text"))
        val childContentDescription = normalizeLabel(child.getAttribute("content-desc"))
        val sanitizedChildText = sanitizePrimaryLabel(childText, childKind)
        val sanitizedChildContentDescription =
            sanitizePrimaryLabel(childContentDescription, childKind)
        if (firstTextLabel == null && sanitizedChildText.isNotBlank()) {
            firstTextLabel =
                ParsedLabel(
                    text = sanitizedChildText,
                    source = RemoteUiLayoutLabelSource.TEXT,
                )
        }
        if (firstContentDescriptionLabel == null && sanitizedChildContentDescription.isNotBlank()) {
            firstContentDescriptionLabel =
                ParsedLabel(
                    text = sanitizedChildContentDescription,
                    source = RemoteUiLayoutLabelSource.CONTENT_DESCRIPTION,
                )
        }

        val childResourceId = child.getAttribute("resource-id").trim().lowercase()
        val loweredChildDescription = childContentDescription.lowercase()
        if (
            childResourceId.contains("check") ||
            childResourceId.contains("checkbox") ||
            childResourceId.contains("confirm") ||
            childResourceId.contains("tick") ||
            childClassName.contains("CheckBox", ignoreCase = true) ||
            childClassName.contains("Toggle", ignoreCase = true) ||
            loweredChildDescription.contains("勾选") ||
            loweredChildDescription.contains("已选中") ||
            loweredChildDescription.contains("未选中")
        ) {
            hasCheckIndicator = true
        }

        val childSummary = summarizeDescendants(child)
        hasInput = hasInput || childSummary.hasInput
        hasText = hasText || childSummary.hasText
        hasButton = hasButton || childSummary.hasButton
        hasCheckIndicator = hasCheckIndicator || childSummary.hasCheckIndicator
        if (firstTextLabel == null) {
            firstTextLabel = childSummary.firstTextLabel
        }
        if (firstContentDescriptionLabel == null) {
            firstContentDescriptionLabel = childSummary.firstContentDescriptionLabel
        }
    }

    return DescendantSummary(
        hasInput = hasInput,
        hasText = hasText,
        hasButton = hasButton,
        hasCheckIndicator = hasCheckIndicator,
        firstTextLabel = firstTextLabel,
        firstContentDescriptionLabel = firstContentDescriptionLabel,
    )
}

internal fun classifyDescendantKind(className: String): RemoteUiLayoutNodeKind {
    val shortName = className.substringAfterLast('.')
    return when {
        shortName.contains("EditText", ignoreCase = true) ||
            shortName.contains("TextInput", ignoreCase = true) ||
            shortName.contains("AutoComplete", ignoreCase = true) -> RemoteUiLayoutNodeKind.INPUT

        shortName.contains("CompoundButton", ignoreCase = true) ||
            shortName.contains("CheckBox", ignoreCase = true) ||
            shortName.contains("Switch", ignoreCase = true) ||
            shortName.contains("Toggle", ignoreCase = true) ||
            shortName.contains("RadioButton", ignoreCase = true) -> RemoteUiLayoutNodeKind.TOGGLE

        shortName.contains("Button", ignoreCase = true) ||
            shortName.contains("Chip", ignoreCase = true) -> RemoteUiLayoutNodeKind.BUTTON

        shortName.contains("Image", ignoreCase = true) -> RemoteUiLayoutNodeKind.IMAGE
        shortName.contains("Text", ignoreCase = true) -> RemoteUiLayoutNodeKind.TEXT
        else -> RemoteUiLayoutNodeKind.OTHER
    }
}

internal fun hasDirectAgreementLabel(element: Element): Boolean =
    element
        .childElements()
        .asSequence()
        .filter { it.tagName == "node" }
        .any { child ->
            isAgreementLabel(child.getAttribute("text")) ||
                isAgreementLabel(child.getAttribute("content-desc"))
        }

internal fun isAgreementLabel(value: String): Boolean {
    val normalized = normalizeLabel(value).lowercase()
    return normalized.contains("阅读并同意") ||
        normalized.contains("已阅读并同意") ||
        normalized.contains("服务协议") ||
        normalized.contains("用户协议") ||
        normalized.contains("隐私政策") ||
        normalized.contains("个人信息保护") ||
        normalized.contains("privacy policy") ||
        normalized.contains("terms of service")
}
