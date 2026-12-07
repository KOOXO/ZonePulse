package com.zonepulse.app.arsenal

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Test

class MetaCatalogReleasePackagingTest {
    @Test
    fun sharedCatalogClassDoesNotEmbedThirdPartySnapshotData() {
        val classBytes = javaClass.classLoader?.getResourceAsStream(
            "com/zonepulse/app/ui/arsenal/MetaWeaponCatalogKt.class",
        )?.use { it.readBytes() }

        assertNotNull("Shared catalog class should be present", classBytes)
        val bytecodeText = classBytes!!.toString(Charsets.ISO_8859_1)
        assertFalse(bytecodeText.contains("ggranked.com"))
        assertFalse(bytecodeText.contains("GGRanked community snapshot"))
        assertFalse(bytecodeText.contains("PPSh-41"))
    }
}
