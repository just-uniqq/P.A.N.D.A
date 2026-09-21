package com.jaswanth.panda

import com.jaswanth.panda.matcher.AppMatchResult
import com.jaswanth.panda.matcher.AppMatcher
import com.jaswanth.panda.matcher.InstalledApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AppMatcherTest {

    private lateinit var matcher: AppMatcher
    private lateinit var installedApps: List<InstalledApp>

    @Before
    fun setup() {
        val aliases = mapOf(
            "you tube" to "youtube",
            "u tube" to "youtube",
            "yt" to "youtube",
            "whats app" to "whatsapp",
            "watsapp" to "whatsapp",
            "wat zap" to "whatsapp",
            "crome" to "chrome",
            "g mail" to "gmail",
            "spot if eye" to "spotify",
            "spotfy" to "spotify",
            "insta" to "instagram",
            "insta gram" to "instagram",
            "tick tock" to "tiktok",
            "play store" to "google play store",
            "face book" to "facebook",
            "calc" to "calculator"
        )

        matcher = AppMatcher(aliases = aliases, similarityThreshold = 0.60, ambiguityDelta = 0.08)

        installedApps = listOf(
            InstalledApp("YouTube", "com.google.android.youtube"),
            InstalledApp("Google Chrome", "com.android.chrome"),
            InstalledApp("Chrome", "com.android.chrome"),
            InstalledApp("WhatsApp", "com.whatsapp"),
            InstalledApp("Gmail", "com.google.android.gm"),
            InstalledApp("Spotify", "com.spotify.music"),
            InstalledApp("Instagram", "com.instagram.android"),
            InstalledApp("TikTok", "com.zhiliaoapp.musically"),
            InstalledApp("Facebook", "com.facebook.katana"),
            InstalledApp("Calculator", "com.google.android.calculator"),
            InstalledApp("Settings", "com.android.settings"),
            InstalledApp("Camera", "com.android.camera"),
            InstalledApp("Phone", "com.google.android.dialer"),
            InstalledApp("Messages", "com.google.android.apps.messaging"),
            InstalledApp("Messenger", "com.facebook.orca"),
            InstalledApp("Telegram", "org.telegram.messenger"),
            InstalledApp("Twitter", "com.twitter.android"),
            InstalledApp("Gallery", "com.android.gallery3d"),
            InstalledApp("Clock", "com.google.android.deskclock"),
            InstalledApp("Amazon", "in.amazon.mShop.android.shopping"),
            InstalledApp("Google Maps", "com.google.android.apps.maps"),
            InstalledApp("Google Photos", "com.google.android.apps.photos"),
            InstalledApp("VLC", "org.videolan.vlc"),
            InstalledApp("Netflix", "com.netflix.mediaclient"),
            InstalledApp("Drive", "com.google.android.apps.docs"),
            InstalledApp("Slack", "com.Slack")
        )
    }

    private fun assertMatchesApp(query: String, expectedPkg: String) {
        val res = matcher.match(query, installedApps)
        assertTrue("Expected Success for '$query' but got $res", res is AppMatchResult.Success)
        val success = res as AppMatchResult.Success
        assertEquals("Failed match for '$query'", expectedPkg, success.app.packageName)
    }

    @Test fun test01_you_tube() = assertMatchesApp("you tube", "com.google.android.youtube")
    @Test fun test02_u_tube() = assertMatchesApp("u tube", "com.google.android.youtube")
    @Test fun test03_yt() = assertMatchesApp("yt", "com.google.android.youtube")
    @Test fun test04_crome() = assertMatchesApp("crome", "com.android.chrome")
    @Test fun test05_chrom() = assertMatchesApp("chrom", "com.android.chrome")
    @Test fun test06_krome() = assertMatchesApp("krome", "com.android.chrome")
    @Test fun test07_wat_zap() = assertMatchesApp("wat zap", "com.whatsapp")
    @Test fun test08_whats_app() = assertMatchesApp("whats app", "com.whatsapp")
    @Test fun test09_watsapp() = assertMatchesApp("watsapp", "com.whatsapp")
    @Test fun test10_g_mail() = assertMatchesApp("g mail", "com.google.android.gm")
    @Test fun test11_jmail() = assertMatchesApp("jmail", "com.google.android.gm")
    @Test fun test12_spot_if_eye() = assertMatchesApp("spot if eye", "com.spotify.music")
    @Test fun test13_spotfy() = assertMatchesApp("spotfy", "com.spotify.music")
    @Test fun test14_insta() = assertMatchesApp("insta", "com.instagram.android")
    @Test fun test15_insta_gram() = assertMatchesApp("insta gram", "com.instagram.android")
    @Test fun test16_tick_tock() = assertMatchesApp("tick tock", "com.zhiliaoapp.musically")
    @Test fun test17_tiktoc() = assertMatchesApp("tiktoc", "com.zhiliaoapp.musically")
    @Test fun test18_face_book() = assertMatchesApp("face book", "com.facebook.katana")
    @Test fun test19_fasbook() = assertMatchesApp("fasbook", "com.facebook.katana")
    @Test fun test20_calc() = assertMatchesApp("calc", "com.google.android.calculator")
    @Test fun test21_kalculator() = assertMatchesApp("kalculator", "com.google.android.calculator")
    @Test fun test22_settins() = assertMatchesApp("settins", "com.android.settings")
    @Test fun test23_camra() = assertMatchesApp("camra", "com.android.camera")
    @Test fun test24_kamra() = assertMatchesApp("kamra", "com.android.camera")
    @Test fun test25_fone() = assertMatchesApp("fone", "com.google.android.dialer")
    @Test fun test26_mesages() = assertMatchesApp("mesages", "com.google.android.apps.messaging")
    @Test fun test27_messanger() = assertMatchesApp("messanger", "com.facebook.orca")
    @Test fun test28_telgram() = assertMatchesApp("telgram", "org.telegram.messenger")
    @Test fun test29_twiter() = assertMatchesApp("twiter", "com.twitter.android")
    @Test fun test30_galery() = assertMatchesApp("galery", "com.android.gallery3d")
    @Test fun test31_clok() = assertMatchesApp("clok", "com.google.android.deskclock")
    @Test fun test32_amazn() = assertMatchesApp("amazn", "in.amazon.mShop.android.shopping")
    @Test fun test33_netfliks() = assertMatchesApp("netfliks", "com.netflix.mediaclient")
    @Test fun test34_slak() = assertMatchesApp("slak", "com.Slack")

    @Test
    fun test35_random_gibberish_returns_no_match() {
        val res = matcher.match("xyzqwertypal", installedApps)
        assertTrue("Expected NoMatch for gibberish but got $res", res is AppMatchResult.NoMatch)
    }

    @Test
    fun test36_ambiguous_names_rejected_instead_of_guessed() {
        val ambiguousApps = listOf(
            InstalledApp("Bank App Pro", "com.bank.pro"),
            InstalledApp("Bank App Lite", "com.bank.lite")
        )
        val res = matcher.match("Bank App", ambiguousApps)
        assertTrue("Expected Ambiguous match for tie but got $res", res is AppMatchResult.Ambiguous)
    }
}
