package com.voswinck.gazemaze.gaze

import com.voswinck.gazemaze.Vec2
import org.junit.Assert.assertEquals
import org.junit.Test

class EyePreviewCropTest {
    @Test
    fun squareCropFollowsEyesInsteadOfFrameCentre() {
        val crop = EyePreviewCrop.aroundEyes(
            480, 640, Vec2(100f, 180f), Vec2(220f, 180f)
        )

        assertEquals(EyePreviewCrop(79, 99, 162), crop)
    }

    @Test
    fun mirroredAndRolledEyesKeepTheSameCrop() {
        val first = Vec2(100f, 180f)
        val second = Vec2(196f, 252f)
        val crop = EyePreviewCrop.aroundEyes(480, 640, first, second)

        assertEquals(EyePreviewCrop(67, 135, 162), crop)
        assertEquals(crop, EyePreviewCrop.aroundEyes(480, 640, second, first))
    }

    @Test
    fun cropStaysInsideFrameAtOppositeCorners() {
        assertEquals(
            EyePreviewCrop(0, 0, 135),
            EyePreviewCrop.aroundEyes(480, 640, Vec2(-20f, 10f), Vec2(80f, 10f))
        )
        assertEquals(
            EyePreviewCrop(345, 505, 135),
            EyePreviewCrop.aroundEyes(480, 640, Vec2(400f, 630f), Vec2(500f, 630f))
        )
    }

    @Test
    fun closeFaceIsLimitedByTheShorterFrameDimension() {
        assertEquals(
            EyePreviewCrop(60, 0, 480),
            EyePreviewCrop.aroundEyes(640, 480, Vec2(0f, 200f), Vec2(600f, 200f))
        )
    }
}
