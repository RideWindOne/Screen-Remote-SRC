package com.screen.remote.android.debug

import android.util.Log
import android.view.View
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import java.util.concurrent.atomic.AtomicReference
import org.json.JSONArray
import org.json.JSONObject

/**
 * Debug-only bridge that exposes the running Compose semantics tree as JSON via
 * logcat. Compose content is not part of the Android View hierarchy, so classic
 * dumps (uiautomator / dumpsys activity top) cannot see it — and uiautomator
 * only targets the primary display. On the scrcpy virtual display this exporter
 * is the reliable way to obtain the real UI tree of this app.
 */
internal object DebugSemanticsExporter {
    private const val TAG = "ScreenRemoteSemantics"

    /** Single source of truth for the dump JSON schema version. */
    internal const val SCHEMA_VERSION = 1

    private val composeViewRef = AtomicReference<RootForTest?>()

    fun register(view: View) {
        if (view !is ViewRootForTest) return
        composeViewRef.set(view)
        Log.d(TAG, "registered compose root: $view")
    }

    fun unregister(view: View) {
        if (view !is ViewRootForTest) return
        composeViewRef.compareAndSet(view, null)
        Log.d(TAG, "unregistered compose root: $view")
    }

    /** Current compose root, if any (read from any thread). */
    fun currentRoot(): RootForTest? = composeViewRef.get()

    /** Dump the current semantics tree as a single-line JSON via Log.d. */
    fun dumpToLog() {
        val root = composeViewRef.get()
        if (root == null) {
            Log.d(TAG, "dump_begin: no compose root registered")
            return
        }
        val owner = root.semanticsOwner
        val nodes =
            runCatching<List<SemanticsNode>> {
                owner.getAllSemanticsNodes(mergingEnabled = false)
            }
                .getOrElse { error ->
                    Log.d(TAG, "dump_begin: failed ${error.message}")
                    return
                }
        // One node per log line so large trees are never truncated by the
        // logcat line buffer; `dump_end` marks a complete dump.
        Log.d(TAG, "dump_begin: schemaVersion=$SCHEMA_VERSION nodeCount=${nodes.size}")
        nodes.forEach { node -> Log.d(TAG, "node=${nodeJson(node)}") }
        Log.d(TAG, "dump_end: nodeCount=${nodes.size}")
    }

    /** Assemble the JSON envelope shared by the logcat dump and diagnostics provider. */
    internal fun assembleTreeJson(nodeJsons: List<JSONObject>): JSONObject =
        JSONObject()
            .put("schemaVersion", SCHEMA_VERSION)
            .put("nodeCount", nodeJsons.size)
            .put(
                "nodes",
                JSONArray().apply {
                    nodeJsons.forEach { node -> put(node) }
                },
            )

    /** Plain-data tree summary, unit-testable without Android org.json stubs. */
    internal data class TreeSummary(
        val schemaVersion: Int,
        val nodeCount: Int,
    )

    internal fun treeSummary(nodeCount: Int): TreeSummary =
        TreeSummary(
            schemaVersion = SCHEMA_VERSION,
            nodeCount = nodeCount,
        )

    /** Serialize one semantics node to JSON. Shared with the diagnostics provider. */
    internal fun nodeJson(node: SemanticsNode): JSONObject {
        val config = node.config
        val json =
            JSONObject()
                .put("id", node.id)
                .put(
                    "boundsInRoot",
                    JSONObject()
                        .put("left", node.boundsInRoot.left)
                        .put("top", node.boundsInRoot.top)
                        .put("right", node.boundsInRoot.right)
                        .put("bottom", node.boundsInRoot.bottom),
                )
        config.getOrNull(SemanticsProperties.Text)?.let { text ->
            json.put("text", text.joinToString(" ") { it.text })
        }
        config.getOrNull(SemanticsProperties.ContentDescription)?.let { desc ->
            json.put("contentDescription", desc.joinToString(" "))
        }
        config.getOrNull(SemanticsProperties.Role)?.let { role ->
            json.put("role", role.toString())
        }
        config.getOrNull(SemanticsProperties.StateDescription)?.let { state ->
            json.put("stateDescription", state)
        }
        config.getOrNull(SemanticsProperties.Disabled)?.let { disabled ->
            json.put("disabled", disabled)
        }
        config.getOrNull(SemanticsProperties.Selected)?.let { selected ->
            json.put("selected", selected)
        }
        return json
    }
}
