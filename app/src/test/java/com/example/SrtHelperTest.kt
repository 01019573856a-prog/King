package com.example

import com.example.service.SrtHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.Charset

class SrtHelperTest {

    @Test
    fun parseSrt_extractsArabicCuesWithTimestamps() {
        val srt = """
            1
            00:00:01,500 --> 00:00:04,000
            مرحباً بكم في تطبيق الكينج

            2
            00:00:05,000 --> 00:00:08,250
            تشغيل الترجمة العربية <i>بوضوح</i>
        """.trimIndent()

        val cues = SrtHelper.parseSrt(srt)
        assertEquals(2, cues.size)
        assertEquals(1, cues[0].index)
        assertEquals(1500L, cues[0].startMs)
        assertEquals(4000L, cues[0].endMs)
        assertEquals("مرحباً بكم في تطبيق الكينج", cues[0].text)
        assertEquals("تشغيل الترجمة العربية بوضوح", cues[1].text)
    }

    @Test
    fun convertVttToSrt_convertsWebVttCleanly() {
        val vtt = """
            WEBVTT

            00:01.200 --> 00:04.500
            First line

            00:05.000 --> 00:07.000
            Second line
        """.trimIndent()

        val srt = SrtHelper.convertVttToSrt(vtt)
        assertTrue(srt.contains("00:00:01,200 --> 00:00:04,500"))
        assertTrue(srt.contains("First line"))
        val cues = SrtHelper.parseSrt(srt)
        assertEquals(2, cues.size)
    }

    @Test
    fun findActiveCue_matchesCurrentPlaybackTime() {
        val cues = SrtHelper.parseSrt(
            """
            1
            00:00:02,000 --> 00:00:05,000
            السطر الأول
            """.trimIndent(),
        )
        assertNull(SrtHelper.findActiveCue(cues, 1500L))
        assertEquals("السطر الأول", SrtHelper.findActiveCue(cues, 3200L)?.text)
        assertNull(SrtHelper.findActiveCue(cues, 5500L))
    }

    @Test
    fun decodeSubtitleBytes_fallsBackToWindows1256ForLegacyArabicFiles() {
        val expected = "ترجمة عربية واضحة"
        val legacyBytes = expected.toByteArray(Charset.forName("windows-1256"))
        val decoded = SrtHelper.decodeSubtitleBytes(legacyBytes)
        assertEquals(expected, decoded)
    }
}
