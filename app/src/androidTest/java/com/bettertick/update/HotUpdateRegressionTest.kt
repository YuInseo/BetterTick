package com.bettertick.update

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.bettertick.ui.theme.BetterTickTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HotUpdateRegressionTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun hotUiChangesMaterialTokensWithoutRecreatingEditor() {
        val hot = com.bettertick.update.HotUiUpdates
        val old = hot.current
        val skin = com.bettertick.ui.theme.ThemeState.styleSkin
        val raw = """{"schema":1,"cozyCorners":[12,22,24,26,32],"headerRadius":24,"stickerWidth":60,"stickerHeight":30}"""
        val revised = hot.parse(raw, 1)
        org.junit.Assert.assertTrue(runCatching { hot.parse(raw.replace("24,26", "99,26"), 2) }.isFailure)
        try {
            compose.runOnIdle {
                com.bettertick.ui.theme.ThemeState.applyStyleSkin(com.bettertick.ui.theme.StyleSkin.PEACH)
                hot.applyPack(com.bettertick.update.HotUiUpdates.Pack())
            }
            compose.setContent {
                BetterTickTheme {
                    val note = androidx.compose.runtime.remember { mutableStateOf("") }
                    Column {
                        val updated = androidx.compose.material3.MaterialTheme.shapes.small ==
                            androidx.compose.foundation.shape.RoundedCornerShape(22.dp)
                        androidx.compose.material3.Text(if (updated) "new radius" else "old radius")
                        androidx.compose.material3.TextField(note.value, { note.value = it }, modifier = Modifier.testTag("hot-editor"))
                    }
                }
            }
            compose.onNodeWithText("old radius").assertIsDisplayed()
            compose.onNodeWithTag("hot-editor").performTextInput("draft stays")
            compose.runOnIdle { hot.applyPack(revised) }
            compose.onNodeWithText("new radius").assertIsDisplayed()
            compose.onNodeWithText("draft stays").assertIsDisplayed()
        } finally {
            compose.runOnIdle {
                hot.applyPack(old)
                com.bettertick.ui.theme.ThemeState.applyStyleSkin(skin)
            }
        }
    }

    @Test fun deltaProgressAndFullFallbackStayInTheApp() {
        val state = mutableStateOf<UpdateStatus>(UpdateStatus.Downloading("1.2.3", bytes = 6, total = 10, delta = true))
        compose.setContent {
            BetterTickTheme {
                com.bettertick.ui.screens.more.UpdateCard("1.2.2", state.value) {}
            }
        }
        compose.onNodeWithText("변경 부분 받는 중 · 60%").assertIsDisplayed().assertIsNotEnabled()
        compose.runOnIdle { state.value = UpdateStatus.Downloading("1.2.3", bytes = 2, total = 10) }
        compose.onNodeWithText("다운로드 중 · 20%").assertIsDisplayed().assertIsNotEnabled()
    }
}
