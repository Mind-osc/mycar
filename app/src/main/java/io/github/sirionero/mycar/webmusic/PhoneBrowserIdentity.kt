package io.github.sirionero.mycar.webmusic

import android.webkit.WebSettings
import android.webkit.WebView
import androidx.webkit.UserAgentMetadata
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import io.github.sirionero.mycar.MyCarLog

/**
 * A sign-in page told the engine is the phone's own browser ([PhoneBrowser]). Spotify's sign-in
 * (issue #47) answered "Oops! Something went wrong" after the address to myCar's computer identity
 * (the car's player's), even with client hints that agreed with it - its reCAPTCHA still saw a phone -
 * and to WebView's own; to a phone browser's it goes on, as in the phone's browser. Seen in CI with a
 * made-up address: "Email isn't linked to a Spotify account". The sign-in's cookies are the car's
 * page's all the same. A WebView without client hints of its own keeps just the user agent.
 */
internal fun WebView.phoneBrowserIdentity() {
    val userAgent = PhoneBrowser.userAgent(WebSettings.getDefaultUserAgent(context))
    settings.userAgentString = userAgent
    if (!WebViewFeature.isFeatureSupported(WebViewFeature.USER_AGENT_METADATA)) return
    runCatching {
        val engine = WebSettingsCompat.getUserAgentMetadata(settings)
        val brands = PhoneBrowser.brands(engine.brandVersionList.map { HintBrand(it.brand, it.majorVersion, it.fullVersion) }, userAgent)
        WebSettingsCompat.setUserAgentMetadata(
            settings,
            UserAgentMetadata.Builder(engine)
                .setBrandVersionList(brands.map {
                    UserAgentMetadata.BrandVersion.Builder().setBrand(it.brand).setMajorVersion(it.major).setFullVersion(it.full).build()
                })
                .build(),
        )
    }.onFailure { MyCarLog.w("music: sign-in client hints left as they were (${it.javaClass.simpleName})") }
}
