package com.example

import com.example.data.ActionDirectiveParser
import com.example.model.TacticalActionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class AriaParserUnitTest {

    @Test
    fun parseFinal_handlesDeviceControlDirectivesAndNotes() {
        val settingsReply = "Wi-Fi সেটিংস খুলছি।\n[[ACTION|OPEN_SETTINGS|Wi-Fi Settings|wifi|]]"
        val parsedSettings = ActionDirectiveParser.parseFinal(settingsReply)
        assertEquals("Wi-Fi সেটিংস খুলছি।", parsedSettings.displayText)
        assertNotNull(parsedSettings.directive)
        assertEquals(TacticalActionType.OPEN_SETTINGS, parsedSettings.directive?.type)
        assertEquals("wifi", parsedSettings.directive?.detail)

        val torchReply = "ফ্ল্যাশলাইট চালু করছি।\n[[ACTION|FLASHLIGHT|Flashlight|ON|]]"
        val parsedTorch = ActionDirectiveParser.parseFinal(torchReply)
        assertEquals(TacticalActionType.FLASHLIGHT, parsedTorch.directive?.type)
        assertEquals("ON", parsedTorch.directive?.detail)

        val noteReply = "নোট রাখা হলো।\n[[ACTION|NOTE|বাজার তালিকা|চাল, ডাল|]]"
        val parsedNote = ActionDirectiveParser.parseFinal(noteReply)
        assertEquals(TacticalActionType.NOTE, parsedNote.directive?.type)
        assertEquals("বাজার তালিকা", parsedNote.directive?.title)
        assertEquals("চাল, ডাল", parsedNote.directive?.detail)

        val mapsReply = "ম্যাপ খুলছি।\n[[ACTION|OPEN_MAPS|Dhaka|Dhaka University|]]"
        assertEquals(TacticalActionType.OPEN_MAPS, ActionDirectiveParser.parseFinal(mapsReply).directive?.type)
    }

    @Test
    fun stripForStreaming_hidesIncompleteActionTag() {
        assertEquals("হ্যালো", ActionDirectiveParser.stripForStreaming("হ্যালো [[ACTION|FLASHLIGHT|Tor"))
        assertEquals("তৈরি!", ActionDirectiveParser.stripForStreaming("তৈরি! [[ACTION|OPEN_CALCULATOR|Calc||]]"))
    }

    @Test
    fun parseFinal_ignoresEmptyOrInvalidDirectiveTags() {
        val plain = ActionDirectiveParser.parseFinal("নমস্কার, আমি সাহায্য করতে প্রস্তুত।")
        assertEquals("নমস্কার, আমি সাহায্য করতে প্রস্তুত।", plain.displayText)
        assertNull(plain.directive)
    }

    @Test
    fun cleanForSpeech_stripsMarkdownAndCodeBlocks() {
        val raw = "**হ্যালো** `code` বন্ধু\n```kotlin\nval x = 1\n```\n- প্রথম পয়েন্ট"
        val cleaned = ActionDirectiveParser.cleanForSpeech(raw)
        assertEquals("হ্যালো code বন্ধু প্রথম পয়েন্ট", cleaned)
    }

    @Test
    fun voiceProfile_migratesLegacyToSoftFemaleDefaults() {
        assertEquals(com.example.model.VoiceProfile.SULAFAT, com.example.model.VoiceProfile.fromApiName("Kore"))
        assertEquals(com.example.model.VoiceProfile.DESPINA, com.example.model.VoiceProfile.fromApiName("Vindemiatrix"))
        assertEquals(com.example.model.VoiceProfile.LEDA, com.example.model.VoiceProfile.fromApiName("Leda"))
        assertEquals(com.example.model.MemoryCategory.WORK_STYLE, com.example.model.MemoryCategory.fromWire("WORK_STYLE"))
        assertEquals(com.example.model.MemoryCategory.ROUTINE, com.example.model.MemoryCategory.fromWire("ROUTINE"))
        assertEquals(com.example.model.MemoryCategory.DISLIKE, com.example.model.MemoryCategory.fromWire("DISLIKE"))
    }
}
