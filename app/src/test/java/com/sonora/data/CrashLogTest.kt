package com.sonora.data

import org.junit.Assert.assertTrue
import org.junit.Test

class CrashLogTest {
    @Test fun reportHasHeaderAndTrace() {
        val text = CrashLog.format("2026-12-24T19:45", "0.5.0 (2)", "samsung SM-A175F", "16 (API 37)", "main", IllegalStateException("boom"))
        assertTrue(text.startsWith("Spindle crash report\n"))
        assertTrue(text.contains("App:     0.5.0 (2)"))
        assertTrue(text.contains("Thread:  main"))
        assertTrue(text.contains("java.lang.IllegalStateException: boom"))
        assertTrue(text.contains("at com.sonora.data.CrashLogTest"))
    }
}
