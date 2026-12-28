package com.megaplayer.android.tiktok

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [34])
class TikTokLinksTest {
    private val video = "https://www.tiktok.com/@user/video/7106594312292453675"

    @Test
    fun linksOfTheSiteAreRecognised() {
        assertEquals(video, TikTokLinks.incoming(video))
        assertEquals("https://vm.tiktok.com/ZMabc/", TikTokLinks.incoming("http://vm.tiktok.com/ZMabc/"))
        assertNull(TikTokLinks.incoming("https://eviltiktok.com/@user"))
        assertNull(TikTokLinks.incoming("https://tiktok.com.evil.example/"))
        assertNull(TikTokLinks.incoming("https://evil.example\\@www.tiktok.com/"))
        assertNull(TikTokLinks.incoming("просто текст"))
    }

    @Test
    fun wayToTheAppIsClosed() {
        val opener = "https://snssdk1233.onelink.me/bIdt/abc?af_dp=snssdk1233%3A%2F%2Ffeed"
        assertEquals(TikTokStep.Ignore, TikTokLinks.step(opener, tapped = false))
        assertEquals(TikTokStep.Ignore, TikTokLinks.step(opener, tapped = true))
        assertEquals(TikTokStep.Ignore, TikTokLinks.step("snssdk1233://aweme/detail/1", tapped = true))
        assertEquals(TikTokStep.Ignore, TikTokLinks.step("market://details?id=com.zhiliaoapp.musically", tapped = true))
        assertEquals(TikTokStep.Ignore, TikTokLinks.step("https://play.google.com/store/apps/details?id=a", tapped = true))
    }

    @Test
    fun pageBehindTheWayToTheAppOpensInstead() {
        val encoded = "https%3A%2F%2Fwww.tiktok.com%2F%40user%2Fvideo%2F7106594312292453675"
        val expected = TikTokStep.Instead(video)
        assertEquals(expected, TikTokLinks.step("https://snssdk1233.onelink.me/bIdt?af_web_dp=$encoded", tapped = false))
        assertEquals(expected, TikTokLinks.step("intent://a#Intent;scheme=x;S.browser_fallback_url=$encoded;end", tapped = false))
        assertEquals(
            TikTokStep.Ignore,
            TikTokLinks.step("intent://a#Intent;scheme=x;S.browser_fallback_url=https%3A%2F%2Fevil.example;end", tapped = true),
        )
    }

    @Test
    fun otherSitesOpenOutsideOnlyAfterATap() {
        assertEquals(TikTokStep.Outside("https://example.com/"), TikTokLinks.step("https://example.com/", tapped = true))
        assertEquals(TikTokStep.Ignore, TikTokLinks.step("https://example.com/", tapped = false))
        assertEquals(
            TikTokStep.Outside("https://example.com/"),
            TikTokLinks.step("https://www.tiktok.com/link/v2?target=https%3A%2F%2Fexample.com%2F", tapped = true),
        )
    }

    @Test
    fun signInStaysInside() {
        assertEquals(TikTokStep.Stay, TikTokLinks.step("https://accounts.google.com/o/oauth2/auth", tapped = false))
        assertTrue(TikTokLinks.isSignIn("https://www.tiktok.com/login/phone-or-email"))
        assertTrue(TikTokLinks.isSignIn("https://www.facebook.com/dialog/oauth"))
        assertFalse(TikTokLinks.isSignIn(video))
        assertFalse(TikTokLinks.isSignIn("https://www.tiktok.com/@author/video/1"))
        assertFalse(TikTokLinks.isSignIn("https://notfacebook.com/dialog/oauth"))
    }
}
