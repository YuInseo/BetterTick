package com.bettertick.ui.screens.calendar.photos

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Test

class PhotoZoomTest {
    @Test fun pinchKeepsTheTouchedImagePointUnderTheFingerAndBoundsPan() {
        val zoom = PhotoZoom()
        zoom.layout(IntSize(400, 600), aspect = 1f)
        zoom.transform(2f, Offset(250f, 300f), Offset(10f, 0f))
        assertEquals(Offset(-40f, 0f), zoom.offset)
        zoom.transform(1f, Offset.Zero, Offset(800f, -500f))
        assertEquals(Offset(200f, -100f), zoom.offset)
        zoom.transform(10f, Offset.Zero, Offset.Zero)
        assertEquals(5f, zoom.scale, 0f)
        zoom.transform(.01f, Offset.Zero, Offset.Zero)
        assertEquals(1f, zoom.scale, 0f)
        assertEquals(Offset.Zero, zoom.offset)
    }

    @Test fun wideAndTallPhotosCannotDriftIntoTheLetterbox() {
        val zoom = PhotoZoom()
        zoom.layout(IntSize(400, 400), aspect = 4f)
        zoom.transform(2f, Offset(200f, 200f), Offset(100f, 100f))
        assertEquals(0f, zoom.offset.y, 0f)
        zoom.layout(aspect = .25f)
        zoom.transform(1f, Offset.Zero, Offset(100f, 100f))
        assertEquals(0f, zoom.offset.x, 0f)
        assertEquals(100f, zoom.offset.y, 0f)
    }
}
