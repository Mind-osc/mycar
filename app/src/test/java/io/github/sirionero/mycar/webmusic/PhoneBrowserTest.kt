package io.github.sirionero.mycar.webmusic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PhoneBrowserTest {
    // WebView's own, on Android 17 in the emulator and as an older WebView writes it.
    private val reduced = "Mozilla/5.0 (Linux; Android 10; K; wv) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/145.0.0.0 Mobile Safari/537.36"
    private val older = "Mozilla/5.0 (Linux; Android 14; Pixel 8 Build/AP2A.240805.005; wv) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/128.0.6613.127 Mobile Safari/537.36"
    private val browser = "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/145.0.0.0 Mobile Safari/537.36"

    @Test
    fun theBrowsersUserAgentWithTheEnginesChrome() {
        assertEquals(browser, PhoneBrowser.userAgent(reduced))
        assertEquals(
            "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Mobile Safari/537.36",
            PhoneBrowser.userAgent(older),
        )
        assertNull(PhoneBrowser.userAgent("Mozilla/5.0 (Linux; Android 14) Firefox/120.0"))
        assertNull(PhoneBrowser.userAgent(null))
    }

    @Test
    fun theWebViewBrandGoesTheRestStaysInOrder() {
        val engine = listOf(
            HintBrand("Not:A-Brand", "99", "99.0.0.0"),
            HintBrand("Android WebView", "145", "145.0.7632.218"),
            HintBrand("Chromium", "145", "145.0.7632.218"),
        )
        assertEquals(
            listOf(HintBrand("Not:A-Brand", "99", "99.0.0.0"), HintBrand("Chromium", "145", "145.0.7632.218")),
            PhoneBrowser.brands(engine, browser),
        )
    }

    @Test
    fun noChromiumBrandGetsOneFromTheUserAgent() {
        val engine = listOf(HintBrand("Android WebView", "145", "145.0.7632.218"), HintBrand("Not_A Brand", "8", "8.0.0.0"))
        assertEquals(
            listOf(HintBrand("Chromium", "145", "145.0.0.0"), HintBrand("Not_A Brand", "8", "8.0.0.0")),
            PhoneBrowser.brands(engine, browser),
        )
    }

    @Test
    fun nothingFromTheEngineStillAgreesWithTheUserAgent() {
        assertEquals(
            listOf(HintBrand("Chromium", "145", "145.0.0.0"), HintBrand("Not_A Brand", "24", "24.0.0.0")),
            PhoneBrowser.brands(emptyList(), browser),
        )
    }

    @Test
    fun noUserAgentLeavesTheEngineBrandsButTheWebViews() {
        val engine = listOf(HintBrand("Android WebView", "145", "145.0.1.2"), HintBrand("Not_A Brand", "8", "8.0.0.0"))
        assertEquals(listOf(HintBrand("Not_A Brand", "8", "8.0.0.0")), PhoneBrowser.brands(engine, null))
    }
}
