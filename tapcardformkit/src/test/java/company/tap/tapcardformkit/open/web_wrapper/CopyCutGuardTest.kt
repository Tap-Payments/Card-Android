package company.tap.tapcardformkit.open.web_wrapper

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CopyCutGuardTest {

    @Test
    fun offWhenDisabled() {
        assertEquals(CopyCutGuard.Mode.OFF, CopyCutGuard.mode(enabled = false, documentStartScriptSupported = true))
        assertEquals(CopyCutGuard.Mode.OFF, CopyCutGuard.mode(enabled = false, documentStartScriptSupported = false))
    }

    @Test
    fun documentStartScriptWhereSupported() {
        assertEquals(
            CopyCutGuard.Mode.DOCUMENT_START_SCRIPT,
            CopyCutGuard.mode(enabled = true, documentStartScriptSupported = true)
        )
    }

    @Test
    fun evaluatedScriptOnOlderWebViews() {
        assertEquals(
            CopyCutGuard.Mode.EVALUATED_SCRIPT,
            CopyCutGuard.mode(enabled = true, documentStartScriptSupported = false)
        )
    }

    @Test
    fun bothScriptsCancelCopyAndCutButNotPaste() {
        for (script in listOf(CopyCutGuard.DOCUMENT_SCRIPT, CopyCutGuard.EVALUATED_SCRIPT)) {
            assertTrue(script.contains("addEventListener('copy', block, true)"))
            assertTrue(script.contains("addEventListener('cut', block, true)"))
            assertTrue(script.contains("e.preventDefault(); e.stopImmediatePropagation();"))
            assertFalse(script.contains("paste"))
        }
    }

    @Test
    fun evaluatedScriptIsSafeToRunAgain() {
        // It is evaluated on every card event, so a second run must not add a second timer.
        assertTrue(CopyCutGuard.EVALUATED_SCRIPT.contains("if (window.__tapCopyCutGuard) return;"))
    }
}
