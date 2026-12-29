package com.dipti.ariwall

import com.dipti.ariwall.ui.editor.OpticalEffect
import com.dipti.ariwall.ui.editor.WallpaperEditParams
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WallpaperEditParamsTest {

    @Test
    fun `default params are unmodified`() {
        assertFalse(WallpaperEditParams().isModified)
    }

    @Test
    fun `changing color or optical effect marks params as modified`() {
        assertTrue(WallpaperEditParams(brightness = 0.25f).isModified)
        assertTrue(WallpaperEditParams(contrast = 1.3f).isModified)
        assertTrue(WallpaperEditParams(saturation = 0.5f).isModified)
        assertTrue(WallpaperEditParams(effect = OpticalEffect.ATMOSPHERE, effectIntensity = 0.4f).isModified)
        assertFalse(WallpaperEditParams(effect = OpticalEffect.NONE, effectIntensity = 0.9f).isModified)
        assertTrue(WallpaperEditParams(zoom = 1.5f).isModified)
    }
}
