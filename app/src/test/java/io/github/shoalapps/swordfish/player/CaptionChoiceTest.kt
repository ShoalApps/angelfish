package io.github.shoalapps.swordfish.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CaptionChoiceTest {
    private fun track(language: String, auto: Boolean = false) =
        CaptionTrack(language + if (auto) CaptionTrack.AUTOMATIC else "", language, auto)
    private val tracks = listOf(track("French"), track("Spanish"), track("English", auto = true))

    @Test fun theLanguageYouPickedComesFirst() =
        assertEquals("Spanish", Captions.choose(tracks, "Spanish", "English")?.language)

    @Test fun automaticCaptionsCountAsTheirLanguage() =
        assertEquals("English", Captions.choose(tracks, "English", "French")?.language)

    @Test fun withoutItYourPhonesLanguageIsUsed() {
        assertEquals("English", Captions.choose(tracks, "Korean", "English")?.language)
        assertEquals("English", Captions.choose(tracks, "", "English")?.language)
    }

    @Test fun someCaptionsAreBetterThanNone() {
        assertEquals("French", Captions.choose(tracks, "Korean", "Japanese")?.language)
        assertNull(Captions.choose(emptyList(), "Korean", "Japanese"))
    }

    @Test fun textGrowsWithTheVideoAndYourChoice() {
        assertEquals(15f, Captions.textSize(400f, 1)!!, 0.01f)
        assertEquals(20f, Captions.textSize(900f, 1)!!, 0.01f)
        assertTrue(Captions.textSize(400f, 3)!! > Captions.textSize(400f, 2)!!)
        assertEquals("an unknown size is normal", 15f, Captions.textSize(400f, 99)!!, 0.01f)
        assertNull("no room in the mini player", Captions.textSize(110f, 1))
    }
}
