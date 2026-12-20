package com.example.studychrono

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.runtime.Composable

private const val previewNow = 1766312400000L
private fun sample(): Session = beginSession(previewNow - 3_600_000L).let { s ->
    s.copy(title = "Data structures", note = "Practice graph traversal; revisit topological sorting.")
        .renameLap(s.current()!!.lapId, "Reading notes")
        .toggleBreakAt(previewNow - 2_400_000L).toggleBreakAt(previewNow - 2_100_000L)
        .nextLap(previewNow - 1_800_000L).let { it.renameLap(it.current()!!.lapId, "Practice problems") }
}
@Preview(name = "Chrono — active", widthDp = 393, heightDp = 852, showBackground = true)
@Composable private fun ActivePreview() {
    val s = remember { sample() }; val clock = remember { mutableLongStateOf(previewNow) }
    ChronoTheme { Box(Modifier.fillMaxSize().background(D.bg)) {
        StopwatchScreen(s, listOf(s), clock, Preferences(), false, {}, {}, {}, {}, { _, _ -> }, {}, {}, {}, {})
    } }
}
@Preview(name = "Chrono — detail", widthDp = 393, heightDp = 852, showBackground = true)
@Composable private fun DetailPreview() {
    val s = remember { sample().finishAt(previewNow) }
    ChronoTheme { Box(Modifier.fillMaxSize().background(D.bg)) {
        DetailScreen(s, Modifier, {}, {}, { _, _ -> }, {}, {}, {}, {}, {}, true)
    } }
}
