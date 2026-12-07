package com.zonepulse.app.arsenal

import com.zonepulse.app.data.GameMode
import com.zonepulse.app.ui.arsenal.MetaRoleFilter
import com.zonepulse.app.ui.arsenal.metaWeaponBoard
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseMetaCatalogTest {
    @Test
    fun releaseMetaBoardStaysEmptyWithoutThirdPartySnapshot() {
        GameMode.entries.forEach { mode ->
            MetaRoleFilter.entries.forEach { role ->
                val board = metaWeaponBoard(mode, role)
                assertTrue("Release topFive must be empty for $mode/$role", board.topFive.isEmpty())
                assertTrue("Release remaining must be empty for $mode/$role", board.remaining.isEmpty())
                assertNull("Release snapshot must stay null for $mode/$role", board.snapshot)
                assertFalse(board.hasCurrentSnapshot)
            }
        }
    }

    @Test
    fun releaseCatalogDataClassDoesNotEmbedSampleStrings() {
        val classBytes = javaClass.classLoader?.getResourceAsStream(
            "com/zonepulse/app/ui/arsenal/MetaWeaponCatalogDataKt.class",
        )?.use { it.readBytes() }

        assertNotNull("Release MetaWeaponCatalogDataKt class should exist", classBytes)
        val bytecodeText = classBytes!!.toString(Charsets.ISO_8859_1)
        assertFalse(bytecodeText.contains("ggranked.com"))
        assertFalse(bytecodeText.contains("GGRanked"))
        assertFalse(bytecodeText.contains("PPSh-41"))
    }
}
