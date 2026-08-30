package com.screen.remote.android.debug

import org.junit.Assert.assertEquals
import org.junit.Test

class DebugSemanticsTreeSummaryTest {

    @Test
    fun `tree summary carries schema version and node count`() {
        val summary = DebugSemanticsExporter.treeSummary(nodeCount = 42)

        assertEquals(DebugSemanticsExporter.SCHEMA_VERSION, summary.schemaVersion)
        assertEquals(42, summary.nodeCount)
    }

    @Test
    fun `empty tree has zero node count`() {
        val summary = DebugSemanticsExporter.treeSummary(nodeCount = 0)

        assertEquals(DebugSemanticsExporter.SCHEMA_VERSION, summary.schemaVersion)
        assertEquals(0, summary.nodeCount)
    }
}
