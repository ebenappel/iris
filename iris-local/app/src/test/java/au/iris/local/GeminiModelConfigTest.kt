package au.iris.local

import au.iris.local.online.GeminiOnlineClient
import au.iris.local.online.geminiOutputTokenBudget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiModelConfigTest {

    @Test
    fun endpointUsesTheConfiguredModelOverHttps() {
        assertTrue(GeminiOnlineClient.ENDPOINT_URL.startsWith("https://"))
        assertTrue(
            GeminiOnlineClient.ENDPOINT_URL.endsWith("/models/${GeminiOnlineClient.MODEL_NAME}:generateContent"),
        )
    }

    @Test
    fun modelIsTheCurrentFlashLite() {
        assertEquals("gemini-3.5-flash-lite", GeminiOnlineClient.MODEL_NAME)
        assertFalse(GeminiOnlineClient.MODEL_NAME.startsWith("gemini-2."))
    }

    @Test
    fun outputBudgetLeavesRoomSoRepliesAreNotCutOffEmpty() {
        assertTrue(geminiOutputTokenBudget(lowEnergyMode = true) >= 1024)
        assertTrue(geminiOutputTokenBudget(lowEnergyMode = false) > geminiOutputTokenBudget(lowEnergyMode = true))
    }
}
