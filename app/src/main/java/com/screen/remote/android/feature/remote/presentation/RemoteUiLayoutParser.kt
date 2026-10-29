package com.screen.remote.android.feature.remote.presentation

import com.screen.remote.android.feature.remote.model.RemoteUiLayoutBounds
import com.screen.remote.android.feature.remote.model.RemoteUiLayoutNode
import com.screen.remote.android.feature.remote.model.RemoteUiLayoutSnapshot
import org.w3c.dom.Element
import org.xml.sax.InputSource
import java.io.StringReader
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory

internal object RemoteUiLayoutParser {
    fun parse(xml: String): List<RemoteUiLayoutNode> {
        return parseSnapshot(xml).nodes
    }

    fun parseSnapshot(xml: String): RemoteUiLayoutSnapshot {
        if (xml.isBlank()) {
            return RemoteUiLayoutSnapshot(
                viewportBounds = RemoteUiLayoutBounds(0, 0, 1, 1),
                nodes = emptyList(),
            )
        }

        val builderFactory = DocumentBuilderFactory.newInstance().apply { configureSecureParsing() }
        val document =
            builderFactory
                .newDocumentBuilder()
                .parse(InputSource(StringReader(xml.trim())))

        val rootNodeElement = findRootNodeElement(document.documentElement)
        val nodes = mutableListOf<RemoteUiLayoutNode>()
        traverse(
            element = document.documentElement,
            out = nodes,
            inheritedComponentKey = null,
            inAgreementGroup = false,
        )

        val sortedNodes = postProcess(nodes)
        val viewportBounds =
            rootNodeElement
                ?.getAttribute("bounds")
                ?.let(::parseBounds)
                ?: inferViewportBounds(sortedNodes)

        return RemoteUiLayoutSnapshot(
            viewportBounds = viewportBounds,
            nodes = sortedNodes,
        )
    }

    private fun DocumentBuilderFactory.configureSecureParsing() {
        isNamespaceAware = false
        isIgnoringComments = true
        isCoalescing = true
        runCatching { setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true) }
        runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
        runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
        runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
        runCatching { setAttribute("http://javax.xml.XMLConstants/property/accessExternalDTD", "") }
        runCatching { setAttribute("http://javax.xml.XMLConstants/property/accessExternalSchema", "") }
    }

    private fun traverse(
        element: Element?,
        out: MutableList<RemoteUiLayoutNode>,
        inheritedComponentKey: String?,
        inAgreementGroup: Boolean,
    ) {
        if (element == null) {
            return
        }

        val childNodeElements =
            element
                .childElements()
                .filter { it.tagName == "node" }

        if (element.tagName == "node") {
            val currentComponentKey = deriveComponentKey(element, inheritedComponentKey)
            val descendantSummary = summarizeDescendants(element)
            parseNode(
                element = element,
                isLeaf = childNodeElements.isEmpty(),
                componentKey = currentComponentKey,
                descendantSummary = descendantSummary,
                inAgreementGroup = inAgreementGroup,
            )?.takeIf(::shouldRender)?.let(out::add)

            val childrenAreInAgreementGroup = hasDirectAgreementLabel(element)
            childNodeElements.forEach { child ->
                traverse(
                    element = child,
                    out = out,
                    inheritedComponentKey = currentComponentKey,
                    inAgreementGroup = childrenAreInAgreementGroup,
                )
            }
            return
        }

        childNodeElements.forEach { child ->
            traverse(
                element = child,
                out = out,
                inheritedComponentKey = inheritedComponentKey,
                inAgreementGroup = false,
            )
        }
    }

    private fun findRootNodeElement(element: Element?): Element? {
        if (element == null) {
            return null
        }
        if (element.tagName == "node") {
            return element
        }
        return element.childElements().firstNotNullOfOrNull(::findRootNodeElement)
    }

    private fun parseNode(
        element: Element,
        isLeaf: Boolean,
        componentKey: String?,
        descendantSummary: DescendantSummary,
        inAgreementGroup: Boolean,
    ): RemoteUiLayoutNode? {
        val bounds = parseBounds(element.getAttribute("bounds")) ?: return null
        val className = element.getAttribute("class").trim()
        val packageName = element.getAttribute("package").trim()
        val resourceId = element.getAttribute("resource-id").trim()
        val text = normalizeLabel(element.getAttribute("text"))
        val contentDescription = normalizeLabel(element.getAttribute("content-desc"))
        val password = element.getAttribute("password").toBoolean()
        val clickable = element.getAttribute("clickable").toBoolean()
        val focusable = element.getAttribute("focusable").toBoolean()
        val checkable = element.getAttribute("checkable").toBoolean()
        val enabled = element.getAttribute("enabled").ifBlank { "true" }.toBoolean()
        val selected = element.getAttribute("selected").toBoolean()
        val kind =
            classifyNode(
                className = className,
                resourceId = resourceId,
                contentDescription = contentDescription,
                bounds = bounds,
                clickable = clickable,
                focusable = focusable,
                checkable = checkable,
                inAgreementGroup = inAgreementGroup,
                descendantSummary = descendantSummary,
            )
        val parsedLabel =
            buildLabel(
                kind = kind,
                text = text,
                contentDescription = contentDescription,
                resourceId = resourceId,
                password = password,
                descendantSummary = descendantSummary,
            )

        return RemoteUiLayoutNode(
            bounds = bounds,
            label = parsedLabel.text,
            labelSource = parsedLabel.source,
            componentKey = componentKey,
            kind = kind,
            packageName = packageName,
            className = className,
            resourceId = resourceId,
            text = text,
            contentDescription = contentDescription,
            isLeaf = isLeaf,
            clickable = clickable,
            enabled = enabled,
            focusable = focusable,
            focused = element.getAttribute("focused").toBoolean(),
            checkable = checkable,
            checked = element.getAttribute("checked").toBoolean(),
            selected = selected,
            scrollable = element.getAttribute("scrollable").toBoolean(),
            password = password,
            visibleToUser = element.getAttribute("visible-to-user").ifBlank { "true" }.toBoolean(),
            hasInputDescendant = descendantSummary.hasInput,
            hasTextDescendant = descendantSummary.hasText,
            hasButtonDescendant = descendantSummary.hasButton,
            hasCheckIndicatorDescendant = descendantSummary.hasCheckIndicator,
        )
    }

    private fun deriveComponentKey(
        element: Element,
        inheritedComponentKey: String?,
    ): String? {
        val clickable = element.getAttribute("clickable").toBoolean()
        val focusable = element.getAttribute("focusable").toBoolean()
        if (!clickable && !focusable) {
            return inheritedComponentKey
        }

        val packageName = element.getAttribute("package").trim()
        val resourceId = element.getAttribute("resource-id").trim()
        val className = element.getAttribute("class").trim()
        val bounds = element.getAttribute("bounds").trim()
        val identity =
            when {
                resourceId.isNotBlank() -> resourceId
                className.isNotBlank() -> className
                else -> "node"
            }
        return "$packageName|$identity|$bounds"
    }

    private fun parseBounds(rawBounds: String): RemoteUiLayoutBounds? {
        val values =
            BOUNDS_REGEX
                .find(rawBounds.trim())
                ?.groupValues
                ?.drop(1)
                ?.mapNotNull { it.toIntOrNull() }
                ?: return null

        if (values.size != 4) {
            return null
        }

        return RemoteUiLayoutBounds(
            left = values[0],
            top = values[1],
            right = values[2],
            bottom = values[3],
        )
    }

    private val BOUNDS_REGEX = Regex("""\[(\-?\d+),(\-?\d+)]\[(\-?\d+),(\-?\d+)]""")
}
