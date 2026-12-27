package com.bettertick.ui.screens.custom

import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.PathNode
import androidx.compose.ui.graphics.vector.VectorPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkBagIconTest {
    @Test fun existingWorkKeyAndShiftBlockShareOneVector() {
        val work = customTabIcon("work")
        assertSame(work, CustomTabIcons.single { it.first == "work" }.second)
        assertSame(work, blockIcon(DashBlockType.WEEK_SHIFTS))
        assertSame(customTabIcon("dashboard"), customTabIcon("unknown"))
    }

    @Test fun handleBodyAndClaspUseOnlyThinRoundedStrokes() {
        val path = customTabIcon("work").root.single() as VectorPath
        assertNull(path.fill)
        assertNotNull(path.stroke)
        assertTrue(path.strokeLineWidth in 1.6f..1.75f)
        assertEquals(StrokeCap.Round, path.strokeLineCap)
        assertEquals(StrokeJoin.Round, path.strokeLineJoin)
        assertTrue(path.pathData.count { it is PathNode.MoveTo } >= 3)
        assertTrue(path.pathData.any { it is PathNode.QuadTo })
    }
}
