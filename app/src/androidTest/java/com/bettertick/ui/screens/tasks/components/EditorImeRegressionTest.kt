package com.bettertick.ui.screens.tasks.components

import android.accessibilityservice.AccessibilityServiceInfo
import android.graphics.Bitmap
import android.graphics.Rect
import android.view.View
import android.view.ViewGroup
import androidx.core.graphics.drawable.toBitmap
import androidx.core.view.descendants
import android.view.accessibility.AccessibilityWindowInfo
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.compose
import com.bettertick.widget.QuickAddWidget
import com.bettertick.widget.calendar.ReminderWidget
import com.bettertick.widget.calendar.WeeklyCalendarWidget
import com.bettertick.widget.theme.WidgetPalette
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.verticalScroll
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.bettertick.ui.navigation.BottomNavItem
import com.bettertick.ui.navigation.BottomNavTab
import com.bettertick.ui.navigation.MainTabBar
import com.bettertick.ui.navigation.ReadyUpdateBar
import com.bettertick.ui.navigation.openMainTab
import com.bettertick.ui.navigation.quickAddContext
import com.bettertick.ui.screens.tasks.TaskFilter
import com.bettertick.ui.theme.DefaultDueDate
import com.bettertick.data.repository.memoPageFields
import com.bettertick.update.UpdateStatus
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.text.TextLayoutResult
import com.bettertick.ui.screens.calendar.components.TaskDateLookup
import com.bettertick.ui.screens.calendar.CalendarPrefs
import com.bettertick.ui.screens.calendar.MonthWithAgenda
import com.bettertick.ui.screens.calendar.photos.DaydriftUsage
import com.bettertick.ui.screens.calendar.photos.DriveStorage
import com.bettertick.ui.screens.calendar.photos.DriveStorageCache
import com.bettertick.ui.screens.more.DriveStorageContent
import com.bettertick.ui.screens.calendar.photos.CalendarAlbum
import com.bettertick.ui.screens.calendar.photos.PhotoUploadGuide
import com.bettertick.ui.screens.calendar.photos.CalendarGallery
import com.bettertick.ui.screens.calendar.photos.GalleryLayout
import com.bettertick.ui.screens.calendar.photos.CalendarPhoto
import com.bettertick.ui.screens.calendar.photos.LocalCalendarAlbum
import com.bettertick.ui.screens.calendar.photos.PhotoViewer
import com.bettertick.ui.screens.calendar.photos.rememberPhotoAlbum
import com.bettertick.ui.screens.calendar.photos.PhotoStrip
import com.bettertick.ui.screens.calendar.photos.PhotoEdits
import com.bettertick.ui.screens.calendar.photos.GroupDetails
import com.bettertick.ui.screens.calendar.photos.PhotoGroup
import com.bettertick.ui.screens.calendar.photos.DayPhotoSheet
import com.bettertick.ui.screens.calendar.photos.calendarJpeg
import com.bettertick.ui.screens.calendar.DragAwareWeekStrip
import com.bettertick.ui.screens.calendar.components.SelectedDatePanel
import com.bettertick.ui.screens.calendar.expandDayOnDrag
import com.bettertick.ui.screens.calendar.expandMonthOnDrag
import com.bettertick.ui.screens.calendar.components.WeekRow
import com.bettertick.ui.screens.custom.DashBlock
import com.bettertick.ui.screens.custom.DashBlockType
import com.bettertick.ui.screens.custom.CustomTab
import com.bettertick.ui.screens.custom.CustomTabHeader
import com.bettertick.ui.screens.custom.DashboardPeriodDialog
import com.bettertick.ui.screens.custom.planDashboardPeriod
import com.bettertick.ui.screens.custom.DashboardToday
import com.bettertick.ui.screens.custom.RosterPosition
import com.bettertick.ui.screens.custom.isRosterPair
import com.bettertick.ui.screens.custom.DashboardRosterBlock
import com.bettertick.ui.screens.custom.DashboardShiftEditor
import com.bettertick.ui.screens.custom.dashboardShiftDraft
import com.bettertick.data.repository.registerDashboardShift
import com.bettertick.data.repository.putWorkplaceShifts
import com.bettertick.data.repository.patchDashboardShift
import com.bettertick.data.repository.dashboardSkipFields
import com.bettertick.ui.screens.calendar.components.calendarLeaveInk
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.bettertick.data.model.Task
import com.bettertick.data.model.TabBarConfig
import com.bettertick.ui.screens.more.SettingsCategory
import com.bettertick.ui.screens.more.tabCatalog
import com.bettertick.ui.screens.tasks.SmartList
import com.bettertick.ui.screens.tasks.SmartListPrefs
import com.bettertick.ui.screens.tasks.SmartVisibility
import com.bettertick.data.model.TaskList
import com.bettertick.data.model.Tag
import com.bettertick.data.model.DiaryEntry
import com.bettertick.data.repository.putOverlayTask
import com.bettertick.data.repository.skipScheduledDay
import com.bettertick.data.repository.skipScheduledTree
import com.bettertick.data.repository.moveScheduledDayWithUndo
import com.bettertick.data.repository.restoreScheduledOccurrence
import com.bettertick.data.repository.moveScheduledDay
import com.bettertick.data.repository.toSavedList
import com.bettertick.data.repository.createLocalList
import com.bettertick.ui.screens.tasks.toTask
import com.bettertick.ui.theme.StyleSkin
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import com.bettertick.data.model.NoteRecord
import com.bettertick.data.model.TaskMemo
import com.bettertick.data.model.noteGrid
import com.bettertick.data.model.occursOn
import com.bettertick.ui.theme.BetterTickTheme
import com.bettertick.ui.theme.ThemeState
import com.bettertick.ui.theme.PlannerTitle
import com.bettertick.ui.theme.skinHeader
import com.bettertick.ui.theme.TickBlue
import com.google.firebase.Timestamp
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestName
import org.junit.runner.RunWith
import java.io.File
import java.util.Date
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs

@RunWith(AndroidJUnit4::class)
class EditorImeRegressionTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    @get:Rule val testName = TestName()
    private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
    private var saved: Task? = null

    @org.junit.Before fun clearEmulatorSystemDialog() {
        // The stock launcher or Messages can stall during a CI cold boot. Never acknowledge
        // Daydrift crashes, permission prompts, or dialogs on real devices.
        if (!android.os.Build.HARDWARE.startsWith("ranchu")) return
        val root = instrumentation.uiAutomation.rootInActiveWindow ?: return
        if (root.packageName?.toString() != "android") return
        val titles = setOf("Pixel Launcher isn't responding", "Messages isn't responding")
        if (root.findAccessibilityNodeInfosByText("responding").none {
                it.text?.toString()?.replace('’', '\'') in titles
            }) return
        root.findAccessibilityNodeInfosByText("Close app").firstOrNull { it.isClickable }?.performAction(
            android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK
        )
        instrumentation.waitForIdleSync()
    }

    private fun observeKeyboardWindows() {
        val automation = instrumentation.uiAutomation
        automation.serviceInfo = automation.serviceInfo.apply {
            flags = flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
        }
    }

    private fun showEditor(page: Boolean) {
        observeKeyboardWindows()
        val open = mutableStateOf(true)
        compose.runOnUiThread { ThemeState.applyTheme("어둠", TickBlue, true) }
        compose.setContent {
            BetterTickTheme {
                if (open.value) TaskDetailSheet(
                    task = Task(id = "fixture", title = "Editor fixture", notes = "first\nsecond\nthird",
                        dueDate = Timestamp(java.util.Date.from(LocalDate.of(2026, 11, 15).atTime(13, 0).atZone(ZoneId.systemDefault()).toInstant())),
                        memos = listOf(TaskMemo(id = "first", kind = "text", text = "first\n\n"),
                            TaskMemo(id = "second", kind = com.bettertick.data.model.NoteBlockKind.TODO, text = "second\n"),
                            TaskMemo(id = "third", kind = "text", text = "third"))),
                    listName = "기본함", parentTitle = "야간",
                    occurrenceDate = LocalDate.of(2026, 11, 15),
                    onDismiss = { open.value = false }, onUpdateTask = { saved = it }, onToggleComplete = {})
            }
        }
        // Full page: drag the handle up (there is no expand button any more).
        if (page) {
            fun surfaceHeight() = compose.onNodeWithTag("task-detail-surface").fetchSemanticsNode().boundsInRoot.height
            val drawerHeight = surfaceHeight()
            compose.onNodeWithTag("task-detail-header").performTouchInput {
                swipe(center, androidx.compose.ui.geometry.Offset(center.x, center.y - 3000f), durationMillis = 250L)
            }
            // The drawer is 78 % of the page height; wait for the full page.
            compose.waitUntil(5_000) { surfaceHeight() >= drawerHeight / 0.78f - 4f }
        }
        compose.waitForIdle()
    }

    @Test fun photoStartViewSurvivesRestartAndTemporaryMenuChanges() {
        val context = compose.activity.applicationContext
        // EditorUiTestRunner uses a plain Application, so initialise the same
        // preference store as BetterTickApplication before the first write.
        val original = compose.runOnUiThread {
            CalendarPrefs.init(context)
            CalendarPrefs.defaultPhotoLayout
        }
        val day = LocalDate.of(2035, 4, 10)
        val album = CalendarAlbum(mapOf(day to listOf(CalendarPhoto("ocean", day, "1"))),
            { com.bettertick.R.drawable.skin_ocean_whale }) { _, _ -> }
        val showing = mutableStateOf(false)
        try {
            compose.runOnUiThread { CalendarPrefs.updateDefaultPhotoLayout(null) }
            compose.setContent {
                BetterTickTheme {
                    com.bettertick.ui.screens.calendar.photos.CalendarPhotoHost(
                        showing.value, { showing.value = it }, {}, photos = {
                            CalendarGallery(album, true, null, null, {}, { showing.value = false }, editsFor = {
                                PhotoEdits(emptyList(), null, null, { _, _, _, _ -> }, { _, _, _ -> },
                                    { _, _ -> }, { _, _, _ -> })
                            }, onRemove = {}, addDate = day)
                        }
                    ) { com.bettertick.ui.screens.more.DefaultPhotoViewRow() }
                }
            }
            val setting = compose.onNodeWithText("사진 기본 보기")
            val options = compose.onNodeWithContentDescription("사진 보기 옵션")
            val photos = compose.onNodeWithTag("calendar-photos")
            val agenda = compose.onNodeWithTag("calendar-agenda")
            val date = compose.onNodeWithTag("gallery-layout-DATE")
            val month = compose.onNodeWithTag("gallery-layout-MONTH")
            val albums = compose.onNodeWithTag("gallery-layout-ALBUM")
            setting.performClick()
            month.assertIsSelected()
            date.performClick()
            compose.runOnIdle {
                assertEquals("selected view", GalleryLayout.DATE, CalendarPrefs.defaultPhotoLayout)
                CalendarPrefs.init(context)
                assertEquals("reloaded view", GalleryLayout.DATE, CalendarPrefs.defaultPhotoLayout)
            }
            photos.performClick()
            compose.waitUntil(5_000) {
                compose.onAllNodesWithContentDescription("4월 10일 사진 1 크게 보기")
                    .fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithContentDescription("4월 10일 사진 1 크게 보기").assertIsDisplayed()
            options.performClick()
            date.assertIsSelected()
            month.performClick()
            agenda.performClick().assertIsSelected()
            photos.performClick()
            options.performClick()
            date.assertIsSelected().performClick()
            agenda.performClick()
            setting.performClick()
            albums.performClick()
            photos.performClick()
            compose.onNodeWithText("월별 앨범").assertIsDisplayed()
            compose.onNodeWithContentDescription("4월 10일 사진 추가 및 관리").assertIsDisplayed()
            instrumentation.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
            compose.waitUntil(5_000) { !showing.value }
            agenda.assertIsSelected()
            setting.performClick()
            albums.assertIsSelected()
            month.performClick()
            photos.performClick()
            options.performClick()
            month.assertIsSelected().performClick()
        } finally {
            compose.runOnUiThread { CalendarPrefs.updateDefaultPhotoLayout(original) }
        }
    }

    @Test fun calendarPhotosSwitchInlineAndPreserveTheAgenda() {
        val day = LocalDate.of(2037, 5, 4)
        val images = listOf(com.bettertick.R.drawable.skin_peach_kitten, com.bettertick.R.drawable.skin_moon_bunny,
            com.bettertick.R.drawable.skin_garden_bear, com.bettertick.R.drawable.skin_letter)
        val fixtures = (0..28).map { i -> CalendarPhoto("inline-$i", day.minusDays(i / 4L), "1") }
        var added: LocalDate? = null
        val album = CalendarAlbum(fixtures.groupBy { it.date }, { image ->
            images[image.id.substringAfter('-').toInt() % images.size]
        }) { date, _ -> added = date }
        val showing = mutableStateOf(false)
        val compact = mutableStateOf(false)
        var hideCalendarButtons = false
        compose.setContent {
            BetterTickTheme {
                Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                    val width = if (compact.value) 264.dp else androidx.compose.ui.unit.Dp.Infinity
                    Box(Modifier.widthIn(max = width).fillMaxSize().testTag("inline-calendar")) {
                        com.bettertick.ui.screens.calendar.photos.CalendarPhotoHost(
                            showing.value, { showing.value = it }, { hideCalendarButtons = it },
                            photos = {
                                CalendarGallery(album, true, null, null, { fail("unexpected refresh") },
                                    { showing.value = false }, editsFor = {
                                        PhotoEdits(emptyList(), null, null, { _, _, _, _ -> }, { _, _, _ -> },
                                            { _, _ -> }, { _, _, _ -> })
                                    }, onRemove = { fail("unexpected delete") }, addDate = day)
                            }
                        ) {
                            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                                repeat(40) { androidx.compose.material3.Text("일정 $it", Modifier.padding(16.dp)) }
                            }
                        }
                        if (!showing.value) Box(Modifier.fillMaxSize().padding(16.dp)) {
                            com.bettertick.ui.navigation.CalendarLeaveButton(
                                Modifier.align(androidx.compose.ui.Alignment.BottomStart)) {}
                            com.bettertick.ui.navigation.CalendarAddButtons(day, {}, {},
                                Modifier.align(androidx.compose.ui.Alignment.BottomEnd).testTag("inline-fabs"))
                        }
                    }
                }
            }
        }
        val agenda = compose.onNodeWithTag("calendar-agenda")
        val photos = compose.onNodeWithTag("calendar-photos")
        fun checkSwitchBounds() {
            val parent = compose.onNodeWithTag("inline-calendar").getUnclippedBoundsInRoot()
            val left = agenda.assertIsDisplayed().assertWidthIsAtLeast(48.dp).getUnclippedBoundsInRoot()
            val right = photos.assertIsDisplayed().assertWidthIsAtLeast(48.dp).getUnclippedBoundsInRoot()
            val buttons = compose.onNodeWithTag("inline-fabs").getUnclippedBoundsInRoot()
            assertEquals(48f, (left.bottom - left.top).value, 1f)
            assertEquals(left.top.value, right.top.value, 1f)
            assertEquals(left.bottom.value, right.bottom.value, 1f)
            assertEquals((parent.bottom - 16.dp).value, right.bottom.value, 1f)
            assertEquals(buttons.bottom.value, right.bottom.value, 1f)
            assertTrue(left.left >= parent.left + 71.dp && right.right <= parent.right - 71.dp)
            assertTrue(right.right < buttons.left && right.right - left.left <= 189.dp)
            assertEquals((parent.left + parent.right).value / 2f, left.right.value, 1f)
            assertEquals(left.right.value, right.left.value, 1f)
        }
        val item = compose.onNodeWithText("일정 35").performScrollTo().assertIsDisplayed()
        val before = item.fetchSemanticsNode().boundsInRoot.top
        agenda.assertIsSelected()
        checkSwitchBounds()
        compose.waitForIdle()
        capture("photo_inline_agenda")
        photos.performClick().assertIsSelected()
        compose.onAllNodes(isDialog()).assertCountEquals(0)
        compose.onNodeWithText("월별").assertDoesNotExist()
        compose.onNodeWithText("날짜별").assertDoesNotExist()
        compose.onNodeWithText("앨범").assertDoesNotExist()
        val grid = compose.onNodeWithTag("gallery-pages").getUnclippedBoundsInRoot()
        assertEquals(photos.getUnclippedBoundsInRoot().top.value, grid.bottom.value, 1f)
        compose.onNodeWithContentDescription("5월 4일 사진 추가 및 관리").performClick()
        compose.runOnIdle { assertTrue(hideCalendarButtons); assertEquals(day, added) }
        compose.waitForIdle()
        capture("photo_inline")
        val options = compose.onNodeWithContentDescription("사진 보기 옵션")
        options.assertIsDisplayed().performClick()
        val month = compose.onNodeWithTag("gallery-layout-MONTH")
        val date = compose.onNodeWithTag("gallery-layout-DATE")
        val albumView = compose.onNodeWithTag("gallery-layout-ALBUM")
        month.assertIsSelected().assertTextEquals("월별")
        date.assertIsNotSelected().assertTextEquals("날짜별")
        albumView.assertIsNotSelected().assertTextEquals("앨범")
        capture("photo_view_options")
        instrumentation.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("gallery-layout-MONTH").fetchSemanticsNodes().isEmpty() }
        photos.assertIsSelected()
        compose.onNodeWithTag("gallery-pages").performTouchInput { swipeLeft() }
        compose.onNodeWithContentDescription("5월 4일 사진 1 크게 보기").assertIsDisplayed()
        compose.waitForIdle()
        capture("photo_inline_dates")
        options.performClick()
        date.assertIsSelected()
        albumView.performClick()
        compose.onNodeWithText("월별 앨범").assertIsDisplayed()
        options.performClick()
        albumView.assertIsSelected()
        month.performClick()
        compose.onNodeWithText("월별 앨범").assertDoesNotExist()
        agenda.performClick()
        assertEquals(before, item.assertIsDisplayed().fetchSemanticsNode().boundsInRoot.top, 1f)
        compose.runOnIdle { assertFalse(hideCalendarButtons) }
        agenda.performTouchInput { swipeLeft() }
        photos.assertIsSelected()
        instrumentation.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
        compose.waitUntil(5_000) { !showing.value }
        agenda.assertIsSelected()
        compose.runOnIdle { compact.value = true }
        checkSwitchBounds()
        agenda.assertContentDescriptionEquals("일정").performTouchInput { swipeLeft() }
        photos.assertIsSelected().assertContentDescriptionEquals("사진").performTouchInput { swipeRight() }
        agenda.assertIsSelected()
    }

    @Test fun quickAddDismissSavesSeparateDraftsAndRestoresFromSettings() {
        val owner = "quick-test-${java.util.UUID.randomUUID()}"
        val files = compose.activity.noBackupFilesDir
        val store = com.bettertick.data.repository.QuickDraftStore(files, owner)
        val visible = mutableStateOf(true)
        val requested = mutableStateOf<String?>(null)
        val day = LocalDate.now().plusYears(2).withMonth(3).withDayOfMonth(15)
        val sent = mutableListOf<com.bettertick.ui.screens.tasks.QuickAddDraft>()
        val attempts = mutableListOf<String>()
        fun waitFor(matcher: SemanticsMatcher) = compose.waitUntil(8_000) {
            compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
        }
        val input = hasImeAction(androidx.compose.ui.text.input.ImeAction.Done)
        val distance = 92f * compose.activity.resources.displayMetrics.density
        fun dismiss() {
            compose.onNodeWithTag("quick-add-handle").performTouchInput {
                swipe(center, center + Offset(0f, distance), durationMillis = 280)
            }
            compose.waitUntil(8_000) { !visible.value }
        }
        try {
            compose.setContent {
                BetterTickTheme {
                    if (visible.value) {
                        QuickDraftEditor(store, day, "plants", "준비", emptyList(), emptyList(), requested.value,
                            onClose = {
                                assertSame(android.os.Looper.getMainLooper(), android.os.Looper.myLooper())
                                visible.value = false
                            }) { task, base, submissionId ->
                            assertEquals("준비", base.kanbanColumn)
                            attempts.add(submissionId)
                            if (attempts.size == 1) throw java.io.IOException("offline fixture")
                            sent.add(task)
                        }
                    } else {
                        QuickDraftsScreen(owner, onPick = { requested.value = it; visible.value = true }, onBack = {})
                    }
                }
            }
            waitFor(input)
            compose.onNodeWithTag("quick-drafts").assertDoesNotExist()
            dismiss()
            assertTrue(store.list().isEmpty())
            compose.runOnIdle { visible.value = true }
            waitFor(input)
            compose.onNode(input).performTextInput("화분 고르기")
            dismiss()
            val first = store.list().single()
            val revised = store.save(first.copy(manualDate = day.toString(), manualTime = "14:20",
                dateTouched = true, duration = 85, priority = 2, reminders = emptyList(),
                blocks = listOf(TaskMemo(text = "높이 재기", kind = "todo", checked = true))))
            assertFalse(store.remove(first))
            assertTrue(com.bettertick.data.repository.QuickDraftStore(files, "another-$owner").list().isEmpty())
            compose.runOnIdle { visible.value = true }
            waitFor(hasTestTag("quick-drafts"))
            compose.onNodeWithText("화분 고르기").assertDoesNotExist()
            compose.onNode(input).performTextInput("씨앗 나누기")
            compose.onNodeWithTag("quick-drafts").performClick()
            waitFor(hasText("화분 고르기"))
            compose.onNodeWithText("화분 고르기").performClick()
            waitFor(input)
            compose.onNode(input).assertTextContains("화분 고르기")
            assertEquals(2, store.list().size)
            dismiss()
            waitFor(hasText("씨앗 나누기"))
            compose.onNodeWithText("화분 고르기").assertIsDisplayed()
            capture("draft_picker")
            compose.onNodeWithText("화분 고르기").performClick()
            waitFor(input)
            compose.onNode(input).assertTextContains("화분 고르기")
            compose.onNodeWithText("${day.year}/3/15 14:20").assertIsDisplayed()
            compose.onNodeWithContentDescription("추가").assertIsDisplayed().assertWidthIsAtLeast(48.dp)
            capture("draft_restored")
            compose.onNodeWithContentDescription("추가").performClick()
            waitFor(input)
            compose.onNode(input).assertTextContains("화분 고르기")
            assertTrue(revised in store.list())
            compose.onNodeWithContentDescription("추가").performClick()
            compose.waitUntil(8_000) { !visible.value }
            assertEquals(2, attempts.size)
            assertEquals(1, attempts.distinct().size)
            assertEquals("씨앗 나누기", store.list().single().text)
            val task = sent.single()
            assertEquals(day, task.date)
            assertEquals(java.time.LocalTime.of(14, 20), task.time)
            assertEquals(85, task.durationMinutes)
            assertEquals(2, task.priority)
            assertTrue(task.reminders.isEmpty())
            assertEquals(revised.blocks, task.memos)
            assertEquals("plants", task.listId)
            val remove = hasContentDescription("씨앗 나누기 임시 저장 삭제")
            waitFor(remove)
            compose.onNode(remove).performClick()
            compose.onNodeWithText("취소").performClick()
            compose.onNode(remove).performClick()
            compose.onNodeWithText("삭제").performClick()
            waitFor(hasText("임시 저장한 할 일이 없어요."))
            assertTrue(store.list().isEmpty())
        } finally {
            store.directory.deleteRecursively()
        }
    }

    @Test fun installedUpdateHasCompressedDexPayload() {
        // Inspect the installed application, not the instrumentation APK. Avoid
        // a hard size cap that would also fail on unrelated image or font assets.
        java.util.zip.ZipFile(instrumentation.targetContext.applicationInfo.sourceDir).use { apk ->
            val dexName = Regex("""classes\d*\.dex""")
            val dex = apk.entries().asSequence().filter { dexName.matches(it.name) }.toList()
            assertTrue(dex.any { it.name == "classes.dex" })
            for (entry in dex) assertEquals(entry.name, java.util.zip.ZipEntry.DEFLATED, entry.method)
            val raw = dex.sumOf { it.size }
            val packed = dex.sumOf { it.compressedSize }
            assertTrue("DEX bytes on the wire: $packed of $raw", packed in 1 until raw)
        }
    }

    @Test fun updateManifestChecksAssetSizeOnlyForNewerValidatedReleases() = kotlinx.coroutines.runBlocking {
        val manifest = "https://github.com/YuInseo/BetterTick/releases/download/latest-debug/version.json"
        val api = "https://api.github.com/repos/YuInseo/BetterTick/releases/tags/latest-debug"
        val requests = mutableListOf<String>()
        suspend fun lookup(
            code: Long, apiStatus: Int = 200, apkUrl: String = com.bettertick.update.AppUpdater.APK_URL
        ): com.bettertick.update.AppUpdater.Release? {
            requests.clear()
            val fake = com.bettertick.update.UpdateTransport { endpoint ->
                val target = endpoint.toExternalForm()
                requests.add(target)
                val body = when (target) {
                    manifest -> """{"versionCode":$code,"versionName":"test","apkUrl":"$apkUrl"}"""
                    api -> """{"assets":[{"name":"version.json","size":50},{"name":"Daydrift.apk","size":45678}]}"""
                    else -> throw AssertionError("Unexpected update request: $target")
                }
                object : java.net.HttpURLConnection(endpoint) {
                    override fun connect() {}
                    override fun disconnect() {}
                    override fun usingProxy() = false
                    override fun getResponseCode() = if (target == api) apiStatus else 200
                    override fun getInputStream() = body.byteInputStream()
                }
            }
            return com.bettertick.update.AppUpdater.fetchLatest(fake, installedCode = 123)
        }

        for (code in listOf(122L, 123L)) {
            val release = requireNotNull(lookup(code))
            assertEquals(code, release.versionCode)
            assertEquals(0L, release.sizeBytes)
            assertEquals(listOf(manifest), requests)
        }
        org.junit.Assert.assertNull(lookup(124, apkUrl = "https://example.invalid/wrong.apk"))
        assertTrue(requests.isNotEmpty() && requests.all { it == manifest })
        assertEquals(45678L, requireNotNull(lookup(124)).sizeBytes)
        assertEquals(listOf(manifest, api), requests)
        assertEquals(0L, requireNotNull(lookup(124, apiStatus = 403)).sizeBytes)
        assertEquals(listOf(manifest, api), requests)
    }

    @Test fun automaticUpdateOffersInstallWithoutInterruptingEditorsOrRepeatingDismissedVersions() {
        val release = com.bettertick.update.AppUpdater.Release(123, "1.2.3",
            com.bettertick.update.AppUpdater.APK_URL, "Daydrift.apk", 32_000_000)
        val ready = UpdateStatus.Ready(File("fixture.apk"), release, automatic = true)
        val updates = kotlinx.coroutines.flow.MutableStateFlow<UpdateStatus>(UpdateStatus.Downloading("1.2.3"))
        val editors = com.bettertick.update.InstallWindow.editors
        val dismissed = mutableStateOf<Long?>(null)
        var taps = 0
        val pages = listOf(com.bettertick.data.repository.newMemoPage(false).copy(title = "여행 노트", isPinned = true),
            com.bettertick.data.repository.newMemoPage(false).copy(title = "주말에 읽을 책"))
        compose.setContent {
            BetterTickTheme {
                Column(Modifier.fillMaxSize().background(ThemeState.palette.background).statusBarsPadding()) {
                    Box(Modifier.weight(1f)) {
                        com.bettertick.ui.screens.pages.MemoPages(pages, emptyMap(), null,
                            onChange = { _, _ -> }, flush = { true }, create = { error("Unexpected edit") },
                            pin = {}, archive = {}, onBack = {})
                    }
                    ReadyUpdateBar(updates, editors, dismissed) {
                        taps++
                        updates.value = UpdateStatus.Preparing("1.2.4")
                    }
                    MainTabBar(TabBarConfig(listOf("tasks", "calendar", "diary", "pages", "more")),
                        tabCatalog(), { it == "pages" }) {}
                }
            }
        }
        val install = compose.onNodeWithText("지금 설치")
        val close = compose.onNodeWithContentDescription("이 버전의 설치 안내 닫기")
        install.assertDoesNotExist()
        compose.runOnIdle { updates.value = ready.copy(automatic = false) }
        install.assertDoesNotExist()
        compose.onNodeWithText("여행 노트").performClick()
        compose.onNodeWithTag("memo-page-title").assertIsDisplayed()
        compose.runOnIdle {
            assertTrue(editors.value > 0)
            updates.value = ready
        }
        install.assertDoesNotExist()
        compose.onNodeWithContentDescription("페이지 목록으로").performClick()
        compose.runOnIdle { assertEquals(0, editors.value) }
        install.assertIsDisplayed().assertIsEnabled()
        compose.onAllNodes(isDialog()).assertCountEquals(0)
        compose.onNodeWithText("여행 노트").assertIsDisplayed()
        compose.onRoot().captureToImage()
        capture("automatic_update_ready")
        close.performClick()
        install.assertDoesNotExist()
        compose.runOnIdle { updates.value = UpdateStatus.Checking }
        compose.runOnIdle { updates.value = ready }
        install.assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(0, taps)
            updates.value = ready.copy(release = release.copy(versionCode = 124, versionName = "1.2.4"))
        }
        compose.onNodeWithText("업데이트 v1.2.4").assertIsDisplayed()
        install.performClick()
        install.assertDoesNotExist()
        compose.runOnIdle { assertEquals(1, taps) }
    }

    @Test fun updatesShowTransferProgressThenOfferOneTapInstallAndRetry() {
        val state = mutableStateOf<UpdateStatus>(
            UpdateStatus.Downloading("1.2.3", bytes = 48_000_000, total = 80_000_000)
        )
        val release = com.bettertick.update.AppUpdater.Release(123, "1.2.3",
            com.bettertick.update.AppUpdater.APK_URL, "Daydrift.apk", 80_000_000)
        var taps = 0
        compose.setContent {
            BetterTickTheme {
                Column(
                    Modifier.fillMaxSize().background(com.bettertick.ui.theme.GroupedBackground)
                        .statusBarsPadding().padding(16.dp),
                    verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)
                ) {
                    com.bettertick.ui.screens.more.SettingsSectionLabel("앱 관리")
                    com.bettertick.ui.screens.more.SettingsCard {
                        com.bettertick.ui.screens.more.AutomaticUpdateOptions(com.bettertick.update.AutoUpdates()) {}
                    }
                    com.bettertick.ui.screens.more.UpdateCard("1.2.2", state.value) { taps++ }
                }
            }
        }
        compose.onNodeWithText("다운로드 중 · 60%").assertIsDisplayed().assertIsNotEnabled()
        compose.onNodeWithText("v1.2.3 · 48.0 / 80.0 MB").assertIsDisplayed()
        compose.onRoot().captureToImage()
        capture("update_progress")
        compose.runOnIdle { state.value = UpdateStatus.Verifying("1.2.3") }
        compose.onNodeWithText("파일 확인 중").assertIsNotEnabled()
        compose.runOnIdle { state.value = UpdateStatus.Ready(java.io.File("test.apk"), release, false) }
        compose.onNodeWithText("v1.2.3 · 다운로드 완료").assertIsDisplayed()
        compose.onRoot().captureToImage()
        capture("update_ready")
        compose.onNodeWithText("지금 설치").assertIsEnabled().performClick()
        compose.runOnIdle { state.value = UpdateStatus.Preparing("1.2.3", sessionId = 5) }
        compose.onNodeWithText("Android 설치 확인 중").assertIsNotEnabled()
        compose.runOnIdle { state.value = UpdateStatus.Failed("네트워크를 확인해 주세요.") }
        compose.onNodeWithText("업데이트 다시 시도").assertIsEnabled().performClick()
        compose.runOnIdle { assertEquals(2, taps) }
    }

    @Test fun memoPagesStayOutsideOrdinaryTaskQueriesInTheDisposableCache() {
        org.junit.Assume.assumeTrue(InstrumentationRegistry.getArguments().getString("undoFirestore") == "true")
        val options = FirebaseOptions.Builder().setProjectId("demo-daydrift-undo")
            .setApplicationId("1:123456789:android:1234567890abcdef").setApiKey("demo-only").build()
        val app = FirebaseApp.initializeApp(compose.activity.applicationContext, options, "memo-page-cache")
        val db = FirebaseFirestore.getInstance(app)
        try {
            db.useEmulator("10.0.2.2", 8181)
            runBlocking {
                withTimeout(30_000) {
                    val collection = db.collection("undoCases").document().collection("tasks")
                    val page = com.bettertick.data.repository.newMemoPage(false).copy(title = "도서 목록")
                    collection.document("ordinary").set(Task(id = "ordinary", title = "Read")).await()
                    val ref = collection.document(page.id)
                    ref.set(page.memoPageFields()).await()
                    db.disableNetwork().await()
                    val cache = com.google.firebase.firestore.Source.CACHE
                    val pending = ref.update("title", "읽을 책")
                    val notes = collection.whereEqualTo("listId", page.listId).get(cache).await()
                    assertEquals("읽을 책", notes.documents.single().toObject(Task::class.java)?.title)
                    assertEquals(listOf("ordinary"), collection.orderBy("sortOrder").get(cache).await().documents.map { it.id })
                    db.enableNetwork().await()
                    pending.await()
                    assertEquals("읽을 책", ref.get(com.google.firebase.firestore.Source.SERVER).await().getString("title"))
                }
            }
        } finally {
            runBlocking { db.terminate().await(); db.clearPersistence().await() }
            app.delete()
        }
    }

    @Test fun memoPagesSaveBeforeFollowingLinksAndRestoreArchivedNotes() {
        val data = androidx.compose.runtime.mutableStateListOf<Task>()
        fun put(page: Task) {
            val index = data.indexOfFirst { it.id == page.id }
            if (index == -1) data.add(page) else data[index] = page
        }
        compose.setContent {
            BetterTickTheme {
                Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                    com.bettertick.ui.screens.pages.MemoPages(
                        pages = data.toList(), pending = emptyMap(), saveError = null,
                        onChange = { _, next -> put(next) }, flush = { true },
                        create = { database -> com.bettertick.data.repository.newMemoPage(database).also(::put) },
                        pin = { put(it.copy(isPinned = !it.isPinned)) },
                        archive = { put(it.copy(isAbandoned = !it.isAbandoned)) }, onBack = {}
                    )
                }
            }
        }
        compose.onNodeWithText("첫 페이지 만들기").performClick()
        val title = compose.onNodeWithTag("memo-page-title")
        title.performTextReplacement("여행 노트")
        compose.onNodeWithText("내용을 적거나 블록을 추가하세요").performClick()
        val field = compose.onNode(hasSetTextAction() and !hasTestTag("memo-page-title"))
        field.performTextReplacement("초안")
        field.assertTextContains("초안", substring = true)
        field.performTextReplacement("토요일에 도서관 들르기")
        compose.onNodeWithContentDescription("하위 페이지 추가").performClick()
        compose.onNodeWithContentDescription("이전 페이지로").assertIsDisplayed()
        title.performTextReplacement("준비물")
        compose.onNodeWithContentDescription("이전 페이지로").performClick()
        compose.onNodeWithText("준비물").assertIsDisplayed()
        field.assertIsDisplayed().assertTextContains("토요일에 도서관 들르기", substring = true)
        compose.runOnIdle {
            assertEquals("토요일에 도서관 들르기", data.first().memos.first().text)
        }
        capture("memo_editor")
        compose.onNodeWithText("준비물").performClick()
        title.assertTextContains("준비물")
        compose.onNodeWithContentDescription("이전 페이지로").performClick()
        compose.onNodeWithContentDescription("페이지 목록으로").performClick()
        compose.onNodeWithContentDescription("여행 노트 옵션").performClick()
        compose.onNodeWithText("상단 고정").performClick()
        compose.onNodeWithText("고정한 페이지").assertIsDisplayed()
        capture("memo_pages")
        compose.onNodeWithTag("memo-search").performTextReplacement("도서관")
        compose.onNodeWithText("준비물").assertDoesNotExist()
        compose.onNodeWithContentDescription("여행 노트 옵션").performClick()
        compose.onNodeWithText("보관함으로 이동").performClick()
        compose.onNodeWithContentDescription("메모 보관함").performClick()
        compose.onNodeWithText("복원").performClick()
        compose.runOnIdle {
            assertEquals(2, data.size)
            assertTrue(data.none { it.isAbandoned || it.dueDate != null || it.parentId.isNotEmpty() })
            assertTrue(data.first().memos.any { it.pageId == data.last().id })
        }
    }

    @Test fun headerSettingsKeepPageOrderAndNativeActionsWhenShortcutsAreHidden() {
        val calendar = requireNotNull(com.bettertick.ui.header.headerPage("calendar"))
        val custom = com.bettertick.ui.header.customHeaderPage(
            com.bettertick.ui.screens.custom.CustomTab("custom-test", "내 근무표", blocks = listOf(
                com.bettertick.ui.screens.custom.DashBlock(type = com.bettertick.ui.screens.custom.DashBlockType.WEEK_SHIFTS)
            ))
        )
        val saved = androidx.compose.runtime.mutableStateMapOf<String, List<com.bettertick.ui.header.HeaderTool>>()
        compose.setContent {
            BetterTickTheme {
                Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                    com.bettertick.ui.header.HeaderSettingsContent(
                        pages = listOf(calendar, custom), onBack = {},
                        selected = { saved[it.key] ?: it.defaults },
                        save = { page, tools -> saved[page.key] = tools },
                        reset = { saved.remove(it.key) }, customized = { saved.containsKey(it) }
                    )
                }
            }
        }
        val today = com.bettertick.ui.header.HeaderTool.TODAY
        val views = com.bettertick.ui.header.HeaderTool.VIEWS
        val photos = com.bettertick.ui.header.HeaderTool.PHOTOS
        val search = com.bettertick.ui.header.HeaderTool.SEARCH
        fun change(tool: com.bettertick.ui.header.HeaderTool, action: String) {
            compose.onNodeWithContentDescription("${tool.label} $action").performScrollTo().performClick()
        }
        compose.onNodeWithText("기본값으로").assertIsNotEnabled()
        compose.onNodeWithContentDescription("${today.label} 위로").assertIsNotEnabled()
        compose.onNodeWithContentDescription("${views.label} 아래로").assertIsNotEnabled()
        change(photos, "추가")
        change(photos, "위로")
        change(today, "아래로")
        change(views, "숨기기")
        compose.onNodeWithContentDescription("달력 상단 미리보기. ${photos.label}, ${today.label}")
            .performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("더보기 · ${views.label}", substring = true).assertExists()
        capture("header_settings")
        change(search, "추가")
        compose.onNodeWithText("더보기 · ${search.label}", substring = true).assertExists()
        change(search, "숨기기")
        compose.onNodeWithText("더보기 · ${search.label}", substring = true).assertDoesNotExist()
        compose.onNodeWithText("편집할 화면").performScrollTo().performClick()
        compose.onNodeWithText(custom.label).performClick()
        custom.defaults.forEach { change(it, "숨기기") }
        compose.onNodeWithContentDescription("${custom.label} 상단 미리보기. 없음").assertExists()
        compose.runOnIdle { assertTrue(saved.getValue(custom.key).isEmpty()) }
        compose.onNodeWithText("기본값으로").performScrollTo().performClick()
        compose.onNodeWithContentDescription("${custom.defaults.first().label} 위로").assertIsNotEnabled()
        compose.runOnIdle {
            assertFalse(saved.containsKey(custom.key))
            assertEquals(listOf(photos, today), saved.getValue(calendar.key))
        }
    }

    @Test fun automaticUpdateOptionsRememberWifiChoiceWhenDisabled() {
        val options = mutableStateOf(com.bettertick.update.AutoUpdates())
        compose.setContent {
            BetterTickTheme {
                androidx.compose.foundation.layout.Column {
                    com.bettertick.ui.screens.more.AutomaticUpdateOptions(options.value) { options.value = it }
                }
            }
        }
        val auto = compose.onNodeWithText("자동 업데이트")
        val wifi = compose.onNodeWithText("Wi-Fi에서만 자동 다운로드")
        wifi.performClick()
        auto.performClick()
        wifi.assertDoesNotExist()
        compose.runOnIdle { assertFalse(options.value.enabled) }
        auto.performClick()
        wifi.assertIsDisplayed()
        compose.runOnIdle { assertTrue(options.value.enabled && options.value.wifiOnly) }
    }

    @Test fun settingsOverviewKeepsAllDestinationsAndSignOutConfirmation() {
        val oldSkin = ThemeState.styleSkin
        val oldDark = ThemeState.darkTheme
        val oldFollow = ThemeState.followSystemDark
        val oldName = ThemeState.themeName
        val oldAccent = ThemeState.colorThemeAccent
        val displayName = mutableStateOf("서하늘")
        var opened = ""
        var signedOut = false
        fun snapshot(name: String) {
            compose.onRoot().captureToImage()
            capture("settings_$name")
        }
        try {
            compose.runOnUiThread {
                ThemeState.updateFollowSystemDark(false)
                ThemeState.applyStyleSkin(StyleSkin.CLASSIC)
                ThemeState.applyTheme("진주색", androidx.compose.ui.graphics.Color(0xFFD5DBDB), false)
            }
            compose.setContent {
                BetterTickTheme {
                    com.bettertick.ui.screens.more.MoreScreen(
                        userName = displayName.value, userPhotoUrl = null,
                        onSignOut = { signedOut = true },
                        onNavigateToAccount = { opened = "계정" },
                        onNavigateToGeneral = { opened = "일반" },
                        onOpenCategory = { opened = it.title },
                        onNavigateToAppearance = { opened = "외관" },
                        onNavigateToTabBar = { opened = "탭 바" },
                        onNavigateToHeader = { opened = "상단 바" },
                        onNavigateToDrafts = { opened = "임시 저장한 할 일" },
                        onNavigateToWidgets = { opened = "위젯" },
                        onNavigateToSmartLists = { opened = "스마트 목록" },
                        onNavigateToDateTime = { opened = "날짜 & 시간" },
                        onNavigateToSounds = { opened = "사운드 & 알림" }
                    )
                }
            }
            snapshot("work_pearl")
            compose.onNodeWithText("진주색").performScrollTo().assertIsDisplayed()
            compose.onNodeWithContentDescription("일반").assertDoesNotExist()
            snapshot("pearl")
            compose.runOnUiThread { ThemeState.applyStyleSkin(StyleSkin.PEACH) }
            compose.onNodeWithText(displayName.value).performScrollTo()
            snapshot("work_peach")
            compose.onNodeWithText(StyleSkin.PEACH.label).performScrollTo().assertIsDisplayed()
            snapshot("peach")
            compose.runOnUiThread {
                ThemeState.applyStyleSkin(StyleSkin.LAVENDER)
                ThemeState.applyTheme(ThemeState.DARK_THEME_NAME, TickBlue, true)
            }
            compose.onNodeWithText(displayName.value).performScrollTo()
            snapshot("work_lavender")
            compose.onNodeWithText(StyleSkin.LAVENDER.label).performScrollTo().assertIsDisplayed()
            snapshot("lavender")
            compose.runOnUiThread {
                displayName.value = "하늘의 작은 정원에서 보내는 하루"
                ThemeState.applyStyleSkin(StyleSkin.SAGE)
            }
            compose.onNodeWithText(displayName.value).performScrollTo()
            snapshot("long")
            compose.onNodeWithText(displayName.value).performClick()
            compose.runOnIdle { assertEquals("계정", opened) }
            for (removed in listOf("회사와 근무", "근무지 · 휴가 기록", "휴가 설정", "근무 블록 색상")) {
                compose.onNodeWithText(removed).assertDoesNotExist()
            }
            for (label in listOf("월급 · 가계부", "근무지", "내 색상",
                "일반", "외관", "탭 바", "상단 바", "스마트 목록", "날짜 & 시간", "사운드 & 알림", "위젯",
                "임시 저장한 할 일")) {
                compose.onNodeWithText(label).performScrollTo().assertIsDisplayed().performClick()
                compose.runOnIdle { assertEquals(label, opened) }
            }
            compose.onNodeWithText("사진 기본 보기").performScrollTo().assertIsDisplayed().performClick()
            compose.onNodeWithTag("gallery-layout-DATE").assertIsDisplayed()
            capture("settings_photo_default")
            instrumentation.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
            compose.waitUntil(5_000) { compose.onAllNodesWithTag("gallery-layout-DATE").fetchSemanticsNodes().isEmpty() }
            compose.onNodeWithText("업데이트 확인").performScrollTo().assertIsEnabled()
            compose.onNodeWithText("로그아웃").performScrollTo().assertIsDisplayed()
            snapshot("bottom")
            compose.onNodeWithText("로그아웃").performClick()
            compose.onNodeWithText("로그아웃할까요?").assertIsDisplayed()
            compose.onNodeWithText("취소").performClick()
            compose.runOnIdle {
                assertFalse(signedOut)
                assertEquals(StyleSkin.SAGE, ThemeState.styleSkin)
                assertEquals(TickBlue, ThemeState.colorThemeAccent)
                displayName.value = ""
            }
            compose.onNodeWithText("내 계정").performScrollTo().assertIsDisplayed()
        } finally {
            compose.runOnUiThread {
                ThemeState.applyTheme(oldName, oldAccent, oldDark)
                ThemeState.updateFollowSystemDark(oldFollow)
                ThemeState.applyStyleSkin(oldSkin)
            }
        }
    }

    @Test fun workplaceLabelsRemainReadableOnLightAndDarkSurfaces() {
        val oldSkin = ThemeState.styleSkin
        val oldDark = ThemeState.darkTheme
        val oldFollow = ThemeState.followSystemDark
        val oldName = ThemeState.themeName
        val oldAccent = ThemeState.colorThemeAccent
        val day = LocalDate.of(2026, 12, 1)
        val company = com.bettertick.ui.screens.tasks.Workplace("contrast", "달빛 출판사", day)
        val tasks = com.bettertick.data.model.buildShiftTasks(
            day, listOf("주간", "야간", "비번", "휴무"), day, null, emptyMap(), emptyMap()
        )
        // Inspect the rendered ink and background, including any inherited content colour.
        fun checkInk(node: SemanticsNodeInteraction, label: String, minimum: Float) {
            val pixels = node.performScrollTo().assertIsDisplayed().captureToImage().toPixelMap()
            var darkest = 1f
            var brightest = 0f
            for (y in 0 until pixels.height) for (x in 0 until pixels.width) {
                val light = pixels[x, y].luminance()
                darkest = minOf(darkest, light)
                brightest = maxOf(brightest, light)
            }
            val contrast = (brightest + .05f) / (darkest + .05f)
            assertTrue("$label contrast was $contrast", contrast >= minimum)
        }
        try {
            compose.runOnUiThread {
                ThemeState.updateFollowSystemDark(false)
                ThemeState.applyStyleSkin(StyleSkin.CLASSIC)
                ThemeState.applyTheme("어둠", TickBlue, true)
            }
            compose.setContent {
                BetterTickTheme {
                    com.bettertick.ui.screens.more.WorkplaceScheduleScreen(
                        company, listOf(company), tasks, onBack = {}, onRegister = null, today = day
                    )
                }
            }
            for (dark in listOf(true, false)) {
                compose.runOnIdle { ThemeState.applyTheme(if (dark) "어둠" else "기본값", TickBlue, dark) }
                checkInk(compose.onNodeWithText(company.name), company.name, 4.5f)
                capture(if (dark) "roster_dark" else "roster_light")
                checkInk(compose.onNodeWithContentDescription("다음 달"), "다음 달", 3f)
                for (label in listOf("2026년 12월", "전체 일정 · 31일", "근무표 복사", "12월 1일 화요일")) {
                    checkInk(compose.onNodeWithText(label, useUnmergedTree = true), label, 4.5f)
                }
            }
        } finally {
            compose.runOnUiThread {
                ThemeState.applyTheme(oldName, oldAccent, oldDark)
                ThemeState.updateFollowSystemDark(oldFollow)
                ThemeState.applyStyleSkin(oldSkin)
            }
        }
    }

    @Test fun upcomingWorkAndRestOpenTheExactDateAcrossYearsAndClearFilters() {
        val today = LocalDate.of(2026, 12, 31)
        val company = com.bettertick.ui.screens.tasks.Workplace("upcoming", "달빛 출판사", today.withDayOfMonth(1))
        fun shift(day: LocalDate, title: String) = Task(id = day.toString(), title = title,
            dueDate = Timestamp(Date.from(day.atStartOfDay(ZoneId.systemDefault()).toInstant())))
        val shifts = mutableStateOf(listOf(shift(today, "주간"), shift(today.plusDays(2), "야간"),
            shift(today.plusDays(3), "휴무")))
        compose.setContent {
            BetterTickTheme {
                com.bettertick.ui.screens.more.WorkplaceScheduleScreen(
                    company, listOf(company), shifts.value, onBack = {}, onRegister = null, today = today
                )
            }
        }
        fun row(label: String) = compose.onNodeWithText(label).performScrollTo().assertIsDisplayed()
        compose.waitUntil(5_000) { compose.onAllNodesWithText("다음 근무").fetchSemanticsNodes().isNotEmpty() }
        row("주간 1일").performClick().assertIsSelected()
        row("다음 근무").performClick()
        row("2027년 1월")
        capture("workplace_upcoming")
        row("1월 2일 근무")
        row("선택 일정 복사")
        row("다음 비번·휴무").performClick()
        row("1월 3일 근무")
        row("이번 달").performClick()
        row("전체 1일").assertIsSelected()
        row("근무표 복사")
        compose.runOnIdle { shifts.value = shifts.value.take(1) }
        compose.onNodeWithText("다음 근무").assertDoesNotExist()
        compose.onNodeWithText("다음 비번·휴무").assertDoesNotExist()
    }

    @Test fun workplaceRosterFiltersDaysAndCopiesOnlyVisibleShifts() {
        val start = LocalDate.of(2026, 12, 1)
        val company = com.bettertick.ui.screens.tasks.Workplace("roster", "달빛 출판사", start)
        val tasks = com.bettertick.data.model.buildShiftTasks(
            start, listOf("주간", "야간", "비번", "휴무"), start, null, emptyMap(), emptyMap()
        )
        val savedTasks = mutableStateOf(tasks)
        var copied = ""
        compose.setContent {
            val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
            val fake = androidx.compose.runtime.remember(clipboard) {
                object : androidx.compose.ui.platform.ClipboardManager by clipboard {
                    override fun setText(annotatedString: androidx.compose.ui.text.AnnotatedString) {
                        copied = annotatedString.text
                    }
                }
            }
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalClipboardManager provides fake) {
                BetterTickTheme {
                    com.bettertick.ui.screens.more.WorkplaceScheduleScreen(
                        company, listOf(company), savedTasks.value, onBack = {}, onRegister = null, today = start
                    )
                }
            }
        }
        fun row(text: String) = compose.onNodeWithText(text).performScrollTo().assertIsDisplayed()
        row("전체 31일").assertIsSelected()
        capture("workplace_month")
        row("야간 8일").performClick().assertIsSelected()
        compose.onNodeWithText("12월 1일 화요일").assertDoesNotExist()
        row("선택 일정 복사").performClick()
        compose.runOnIdle {
            assertEquals(9, copied.lines().size)
            assertTrue(copied.lines().drop(1).all { it.endsWith("야간") })
        }
        compose.onNodeWithContentDescription("12월 2일 야간").performScrollTo().performClick()
        row("12월 2일 근무")
        row("선택 일정 복사").performClick()
        compose.runOnIdle { assertEquals("2026년 12월 근무표\n12/2(수)  야간", copied) }
        compose.runOnIdle {
            savedTasks.value = tasks.map { if (it.title == "야간") it.copy(title = "일근") else it }
        }
        compose.onNodeWithText("선택 일정 복사").assertDoesNotExist()
        row("선택 해제").performClick()
        row("12월 1일 화요일")
        compose.onNodeWithContentDescription("다음 달").performScrollTo().performClick()
        row("2027년 1월")
        row("이번 달").performClick()
        row("2026년 12월")
        row("전체 31일").assertIsSelected()
    }

    @Test fun workerDashboardEditsOneDayAndRegistersOrRemovesAnEmptyDay() {
        val prefs = com.bettertick.ui.screens.tasks.LeavePrefs
        prefs.init(compose.activity.applicationContext)
        val prior = prefs.editingId
        val begin = LocalDate.of(2034, 5, 1)
        val today = begin
        val blank = begin.plusDays(4)
        val company = prefs.addWorkplace("테스트 근무지", begin, null)
        val oldSkin = ThemeState.styleSkin
        val oldDark = ThemeState.darkTheme
        val oldFollow = ThemeState.followSystemDark
        val name = ThemeState.themeName
        val accent = ThemeState.colorThemeAccent
        try {
            compose.runOnUiThread {
                prefs.selectEditing(company.id)
                prefs.updateQuota("병가", 10)
                prefs.updateQuota("연차", 12)
                prefs.updateMonthTotal("지휴", begin, 2)
                prefs.updateMonthTotal("특휴", begin, 1)
                ThemeState.updateFollowSystemDark(false)
                ThemeState.applyTheme(name, accent, true)
                ThemeState.applyStyleSkin(StyleSkin.PEACH)
            }
            val rotation = listOf("주", "야", "비", "휴")
            val series = Task(id = "synthetic", title = "주간", repeatRule = "DAILY",
                dueDate = Timestamp(Date.from(begin.atTime(9, 0).atZone(ZoneId.systemDefault()).toInstant())), durationMinutes = 540,
                dayShifts = (0L..30L).associate { begin.plusDays(it).toString() to rotation[(it % 4).toInt()] },
                leaves = mapOf(begin.toString() to "전병가", begin.plusDays(5).toString() to "연차"),
                exceptions = listOf(blank.toString()))
            val records = mutableStateOf(listOf(series, Task(id = "plan", title = "산책", dueDate = series.dueDate)))
            val editing = mutableStateOf<LocalDate?>(null)
            var shortcutId: String? = null
            var history: LocalDate? = null
            val todayBlock = DashBlock(type = DashBlockType.TODAY)
            val blocks = listOf(DashBlock(type = DashBlockType.WEEK_SHIFTS), DashBlock(type = DashBlockType.MINI_CALENDAR))
            val tab = CustomTab("demo", "근무자용", "work", listOf(todayBlock) + blocks)
            compose.setContent {
                BetterTickTheme {
                    Column(Modifier.fillMaxSize().background(com.bettertick.ui.theme.GroupedBackground).statusBarsPadding()) {
                        CustomTabHeader(tab, false, {}, {})
                        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
                            DashboardToday(todayBlock, today, records.value, { date, id -> shortcutId = id; editing.value = date })
                            blocks.forEach { block ->
                                DashboardRosterBlock(block, today, records.value, { editing.value = it }, { history = it },
                                    paired = blocks.isRosterPair(block)) {}
                            }
                        }
                        PlannerTabs("근무자용") {}
                    }
                    editing.value?.let { day ->
                        DashboardShiftEditor(day, records.value, { editing.value = null; shortcutId = null }, { _, _ -> }, { history = it },
                            initialShiftId = shortcutId,
                            onSave = { original, kind, leave ->
                                val next = dashboardShiftDraft(original, day, kind, leave)
                                records.value = if (original == null) records.value + next.copy(id = "inserted")
                                else records.value.map { if (it.id == original.id) next else it }
                            },
                            onRemove = { removed -> records.value = records.value.filterNot { it.id == removed.id } })
                    }
                }
            }
            fun chip(tag: String) = compose.onNodeWithTag(tag)
            fun save() {
                chip("work-save").assertIsEnabled().performClick()
                compose.waitUntil(5_000) { compose.onAllNodesWithTag("work-save").fetchSemanticsNodes().isEmpty() }
            }
            compose.waitUntil(10_000) { compose.onAllNodesWithText("9.5일", substring = true).fetchSemanticsNodes().isNotEmpty() }
            chip("work-summary").performClick()
            compose.runOnIdle { assertEquals(today, history) }
            chip("work-mode-month").assertIsSelected()
            chip("work-month-$begin").assertContentDescriptionContains("전병가", substring = true)
            compose.waitUntil(5_000) { compose.onAllNodesWithTag("work-next-rest").fetchSemanticsNodes().isNotEmpty() }
            chip("work-summary").assertTextContains("테스트 근무지")
            chip("planner-근무자용").assertIsSelected().assertHasClickAction().assertIsDisplayed()
            compose.waitForIdle()
            capture("worker_dashboard")
            chip("work-next-duty").assertTextContains("야간", substring = true).performClick()
            chip("work-kind-야").assertIsSelected()
            compose.runOnIdle { assertEquals(begin.plusDays(1), editing.value) }
            compose.onNodeWithContentDescription("근무 편집 닫기").performClick()
            chip("work-next-rest").assertTextContains("비번", substring = true).performClick()
            chip("work-kind-비").assertIsSelected()
            compose.runOnIdle { assertEquals(begin.plusDays(2), editing.value) }
            compose.onNodeWithContentDescription("근무 편집 닫기").performClick()
            chip("work-today").performClick()
            chip("work-kind-주").assertIsSelected()
            chip("work-kind-휴").performScrollTo().performClick()
            chip("work-confirm-clear").performClick()
            compose.onNodeWithContentDescription("근무 편집 닫기").performClick()
            compose.onNodeWithText("계속 편집").performClick()
            chip("work-kind-휴").assertIsSelected()
            compose.onNodeWithContentDescription("근무 편집 닫기").performClick()
            compose.onNodeWithText("변경 취소").performClick()
            compose.runOnIdle { assertEquals(series, records.value.first()) }
            chip("work-mode-week").performScrollTo().performClick()
            chip("work-mode-week").assertIsSelected()
            compose.waitForIdle()
            capture("worker_week")
            chip("work-week-$begin").assertContentDescriptionContains("전병가", substring = true).performClick()
            chip("work-leave-전병가").assertIsSelected()
            chip("work-kind-야").performScrollTo().performClick()
            chip("work-leave-후반차").performScrollTo().performClick()
            chip("work-leave-후반차").assertIsSelected()
            chip("work-shift-summary").assertTextContains("주간 · 전병가 → 야간 · 후반차", substring = true)
            chip("work-leave-preview").assertTextEquals("이 근무 기준 · 연가 0.5일 (4시간)")
            compose.waitForIdle()
            capture("worker_editor")
            save()
            chip("work-week-$begin").assertContentDescriptionContains("후반차", substring = true)
            chip("work-mode-month").performScrollTo().performClick()
            chip("work-month-$begin").assertContentDescriptionContains("야간", substring = true)
                .assertContentDescriptionContains("후반차", substring = true)
            assertEquals("연차", records.value.first().leaves[begin.plusDays(5).toString()])
            chip("work-month-$blank").performScrollTo().performClick()
            chip("work-save").assertIsNotEnabled()
            chip("work-kind-주").performScrollTo().performClick()
            chip("work-leave-후병가").performScrollTo().performClick()
            save()
            chip("work-month-$blank").assertContentDescriptionContains("후병가", substring = true).performScrollTo().performClick()
            chip("work-leave-none").performScrollTo().performClick()
            chip("work-leave-preview").assertTextContains("후병가 기록을 해제", substring = true)
            save()
            assertTrue(records.value.last().leaves.isEmpty())
            chip("work-month-$blank").performScrollTo().performClick()
            chip("work-remove").performScrollTo().performClick()
            assertEquals(3, records.value.size)
            chip("work-confirm-remove").performClick()
            compose.runOnIdle {
                assertEquals(listOf("synthetic", "plan"), records.value.map { it.id })
                assertEquals(series.exceptions, records.value.first().exceptions)
                ThemeState.applyTheme(name, accent, false)
            }
            compose.waitUntil(10_000) { compose.onAllNodesWithText("10일", substring = true).fetchSemanticsNodes().isNotEmpty() }
            chip("work-today").performScrollTo().assertIsDisplayed()
            compose.waitForIdle()
            capture("worker_light")
            compose.onNodeWithContentDescription("다음 달").performScrollTo().performClick()
            chip("work-month-${begin.plusMonths(1)}").assertExists()
            compose.onNodeWithText("오늘").performScrollTo().performClick()
            chip("work-month-$begin").assertExists()

            // A mixed day must open the advertised duty, not the first (off-duty) row.
            val tomorrow = today.plusDays(1)
            val late = Task(id = "late", title = "야간", durationMinutes = 900,
                dueDate = Timestamp(Date.from(tomorrow.atTime(18, 0).atZone(ZoneId.systemDefault()).toInstant())))
            compose.runOnIdle {
                records.value = listOf(dashboardShiftDraft(null, tomorrow, "비", null).copy(id = "off"), late)
            }
            compose.waitUntil(5_000) { compose.onAllNodesWithTag("work-next-duty").fetchSemanticsNodes().isNotEmpty() }
            chip("work-next-rest").assertDoesNotExist()
            chip("work-next-duty").performScrollTo().performClick()
            chip("work-shift-late").assertIsSelected()
            chip("work-shift-summary").assertTextContains("18:00–09:00 (다음 날)", substring = true)
            chip("work-leave-병가").performScrollTo().performClick()
            chip("work-leave-preview").assertTextEquals("이 근무 기준 · 병가 2일")
            compose.waitForIdle()
            capture("worker_overnight")
            save()
            compose.runOnIdle {
                assertTrue(records.value.first().leaves.isEmpty())
                assertEquals("병가", records.value.last().leaves[tomorrow.toString()])
            }
        } finally {
            compose.runOnUiThread {
                prefs.deleteWorkplace(company.id)
                prefs.selectEditing(prior)
                ThemeState.applyStyleSkin(oldSkin)
                ThemeState.applyTheme(name, accent, oldDark)
                ThemeState.updateFollowSystemDark(oldFollow)
            }
        }
    }

    @Test fun workerGridKeepsTheEditedDayWhilePagingAndRefocusesAfterRegistration() {
        val today = LocalDate.of(2034, 5, 1)
        val edited = today.withDayOfMonth(28)
        val calendar = DashBlock(type = DashBlockType.MINI_CALENDAR)
        val position = mutableStateOf(RosterPosition(today))
        val opened = mutableListOf<LocalDate>()
        compose.setContent {
            BetterTickTheme {
                Column(Modifier.fillMaxWidth().statusBarsPadding().verticalScroll(rememberScrollState())) {
                    DashboardRosterBlock(calendar, today, emptyList(), { opened.add(it) }, {},
                        paired = true, position = position) {}
                }
            }
        }
        fun node(tag: String) = compose.onNodeWithTag(tag)
        node("work-month-$edited").performClick()
        node("work-mode-week").performClick()
        node("work-week-$edited").assertIsSelected()
        node("work-grid").performTouchInput { swipeLeft() }
        node("work-week-${edited.plusWeeks(1)}").assertExists()
        node("work-grid").performTouchInput { swipeRight() }
        node("work-week-$edited").assertIsSelected()
        node("work-mode-month").performClick()
        node("work-month-$edited").assertIsSelected()
        node("work-grid").performTouchInput { swipeLeft() }
        node("work-month-${edited.plusMonths(1)}").assertExists()
        val first = LocalDate.of(2035, 1, 2)
        compose.runOnIdle {
            assertEquals(listOf(edited), opened)
            position.value = RosterPosition.focus(first)
        }
        node("work-month-$first").assertIsSelected()
        compose.onNodeWithText("오늘").performScrollTo().performClick()
        node("work-month-$today").assertExists()
    }

    @Test fun workerPeriodRequiresBothDatesAndRegistersThroughTheEndDay() {
        val start = LocalDate.of(2035, 2, 11)
        val last = start.plusDays(6)
        val workplaces = listOf(com.bettertick.ui.screens.tasks.Workplace("synthetic", "연습 근무지", start))
        val open = mutableStateOf(false)
        val tab = CustomTab("demo", "근무자용", "work", listOf(DashBlock(type = DashBlockType.WEEK_SHIFTS)))
        var submitted = emptyList<Task>()
        var range: Pair<LocalDate, LocalDate>? = null
        compose.setContent {
            BetterTickTheme {
                Column(Modifier.fillMaxSize().statusBarsPadding()) {
                    CustomTabHeader(tab, false, {}) { open.value = true }
                }
                if (open.value) DashboardPeriodDialog(start, workplaces, emptyList(), onDismiss = { open.value = false },
                    onSave = { first, pattern, end ->
                        val plan = planDashboardPeriod(workplaces, emptyList(), first, pattern, end)
                        submitted = (plan as com.bettertick.ui.screens.more.WorkplaceRotationPlan.Ready).tasks
                    },
                    onComplete = { first, end -> range = first to end; open.value = false })
            }
        }
        compose.onNodeWithTag("work-range-open").performClick()
        compose.onNodeWithTag("work-range-submit").assertIsNotEnabled()
        compose.onNodeWithTag("work-range-start").assertTextContains("2035.02.11").performClick()
        compose.onNodeWithText("반복 시작일").assertIsDisplayed()
        compose.onNodeWithText("설정").performClick()
        compose.onNodeWithTag("work-range-end").performClick()
        compose.onNodeWithText("반복 종료일").assertIsDisplayed()
        compose.onNodeWithText("설정").performClick()
        compose.onNodeWithTag("work-range-count").assertTextEquals("총 1일")
        compose.onNodeWithTag("work-range-end").performClick()
        // Material exposes a localized day description. Match the day in either locale.
        compose.onNode((hasContentDescription("17", substring = true) or hasText("17", substring = true)) and hasClickAction()).performClick()
        compose.onNodeWithText("설정").performClick()
        compose.onNodeWithTag("work-range-end").assertTextContains("2035.02.17")
        compose.onNodeWithTag("work-range-count").assertTextEquals("총 7일")
        compose.onNodeWithTag("work-range-submit").assertIsEnabled()
        compose.waitForIdle()
        capture("worker_period")
        compose.onNodeWithTag("work-range-submit").performClick()
        compose.runOnIdle {
            assertEquals(start to last, range)
            assertEquals(4, submitted.size)
            assertTrue(submitted.none { it.occursOn(start.minusDays(1)) || it.occursOn(last.plusDays(1)) })
            assertEquals(listOf("주간", "야간", "비번", "휴무", "주간", "야간", "비번"),
                (0L..6L).map { n -> submitted.single { it.occursOn(start.plusDays(n)) }.title })
        }
    }

    @Test fun largeTextWorkerTabLetsYouAddOnAnEmptyDayWithoutOpeningTheFullCalendar() {
        val day = LocalDate.of(2034, 6, 14)
        val today = DashBlock(type = DashBlockType.TODAY)
        val calendar = DashBlock(type = DashBlockType.MINI_CALENDAR)
        var opened: LocalDate? = null
        compose.setContent {
            val large = Density(LocalDensity.current.density, fontScale = 1.6f)
            androidx.compose.runtime.CompositionLocalProvider(LocalDensity provides large) {
                BetterTickTheme {
                    Column(Modifier.widthIn(max = 320.dp).statusBarsPadding().verticalScroll(rememberScrollState())) {
                        DashboardToday(today, day, emptyList(), { date, _ -> opened = date })
                        DashboardRosterBlock(calendar, day, emptyList(), { opened = it }, {}, paired = true) {}
                    }
                }
            }
        }
        compose.onNodeWithTag("work-today").assertTextContains("근무 등록").performClick()
        compose.runOnIdle { assertEquals(day, opened); opened = null }
        compose.onNodeWithTag("work-mode-week").performScrollTo().performClick()
        compose.onNodeWithTag("work-week-$day").performScrollTo().assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(day, opened) }
        capture("worker_large")
    }

    @Test fun busyCalendarShowsTheOverriddenShiftAboveEarlierPlansAndOverflow() {
        val first = LocalDate.of(2034, 4, 30)
        val week = (0L..6L).map(first::plusDays)
        val day = week[3]
        val plans = listOf("산책", "독서", "운동", "청소").mapIndexed { index, label ->
            Task(id = "item$index", title = label,
                dueDate = Timestamp(Date.from(day.atTime(6 + index, 0).atZone(ZoneId.systemDefault()).toInstant())))
        }
        val late = Task(id = "work", title = "주간", dayShifts = mapOf(day.toString() to "야"),
            dueDate = Timestamp(Date.from(day.atTime(18, 0).atZone(ZoneId.systemDefault()).toInstant())))
        val rows = com.bettertick.ui.screens.calendar.CalendarPrefs.applyDayOrder(day, plans + late)
        val lookup = TaskDateLookup(mapOf(day to rows))
        compose.setContent {
            BetterTickTheme {
                Column(Modifier.fillMaxSize().background(com.bettertick.ui.theme.GroupedBackground).statusBarsPadding()) {
                    WeekRow(week, 0, listOf(week), first, day, lookup, {})
                }
            }
        }
        fun top(text: String) = compose.onNodeWithText(text, useUnmergedTree = true)
            .assertIsDisplayed().fetchSemanticsNode().boundsInRoot.top
        assertTrue(top("야간") < top("산책"))
        assertTrue(top("산책") < top("독서"))
        compose.onNodeWithText("+2").assertIsDisplayed()
        compose.onNodeWithText("청소").assertDoesNotExist()
        capture("worker_calendar")
    }

    @Test fun rotationSurfacesPersistIndependentlyAndWorkerKeepsTheOriginal() {
        val ctx = compose.activity.applicationContext
        val skin = ThemeState.styleSkin
        val prefs = CalendarPrefs
        // EditorUiTestRunner uses a plain Application. Mirror the production
        // initialization before exercising the real SharedPreferences setters.
        compose.runOnUiThread { prefs.init(ctx) }
        val setters = listOf(prefs::updateShowRotation, prefs::updateShowTaskRotation,
            prefs::updateShowWeeklyRotation, prefs::updateShowReminderRotation)
        fun flags() = listOf(prefs.showRotation, prefs.showTaskRotation, prefs.showWeeklyRotation, prefs.showReminderRotation)
        val before = flags()
        val first = LocalDate.of(2034, 4, 30)
        val week = (0L..6L).map(first::plusDays)
        val day = week[3]
        val shift = dashboardShiftDraft(null, day, "야", null).copy(id = "duty")
        val work = DashBlock(type = DashBlockType.WEEK_SHIFTS)
        val tab = CustomTab("demo", "근무자용", "work", listOf(work))
        val plans = listOf("운동", "독서", "산책").mapIndexed { i, title -> shift.copy(id = "p$i", title = title) }
        val tasks = plans + shift
        try {
            compose.runOnUiThread {
                ThemeState.applyStyleSkin(StyleSkin.PEACH)
                setters.forEach { it(false) }
            }
            compose.setContent {
                BetterTickTheme {
                    val visible = tasks.filter { prefs.passesFilter(it, day) }
                    val lookup = TaskDateLookup(mapOf(day to prefs.applyDayOrder(day, visible)))
                    Column(Modifier.fillMaxSize().background(com.bettertick.ui.theme.GroupedBackground).statusBarsPadding()) {
                        CustomTabHeader(tab, false, {}, {})
                        DashboardRosterBlock(work, day, tasks, {}, {}) {}
                        WeekRow(week, 0, listOf(week), first, day, lookup, {})
                    }
                }
            }
            fun row(name: String) = compose.onNodeWithTag("rotation-$name")
            fun roster() = compose.onNodeWithTag("work-week-$day").assertContentDescriptionContains("야간", substring = true)
            roster()
            compose.onNodeWithText("야간", useUnmergedTree = true).assertDoesNotExist()
            compose.onNodeWithText("산책", useUnmergedTree = true).assertIsDisplayed()
            compose.onNodeWithContentDescription("주야비휴 표시 설정").performClick()
            row("calendar").assertIsOff()
            row("tasks").assertIsOff()
            row("weekly").assertIsOff().performClick().assertIsOn()
            row("reminder").assertIsOff()
            compose.waitForIdle()
            capture("rotation_options")
            row("calendar").performClick()
            row("tasks").performClick()
            row("reminder").performClick()
            row("weekly").performClick()
            compose.runOnIdle {
                val expected = listOf(true, true, false, true)
                assertEquals(expected, flags())
                prefs.init(ctx)
                assertEquals(expected, flags())
            }
            compose.onNodeWithText("완료").performClick()
            compose.waitUntil(5_000) { compose.onAllNodesWithTag("rotation-calendar").fetchSemanticsNodes().isEmpty() }
            roster()
            compose.onNodeWithText("야간", useUnmergedTree = true).assertIsDisplayed()
            compose.onNodeWithText("+1").assertIsDisplayed()
            compose.runOnUiThread { prefs.updateShowRotation(false) }
            compose.onNodeWithText("+1").assertDoesNotExist()
            compose.onNodeWithText("산책", useUnmergedTree = true).assertIsDisplayed()
            roster()
            compose.waitForIdle()
            capture("rotation_worker_only")
        } finally {
            compose.runOnUiThread {
                setters.forEachIndexed { index, change -> change(before[index]) }
                ThemeState.applyStyleSkin(skin)
            }
        }
    }

    @Test fun reopeningLeaveShowsStoredAllowancesAndLiveDatesWithoutWritingThemBack() {
        val prefs = com.bettertick.ui.screens.tasks.LeavePrefs
        val context = compose.activity.applicationContext
        prefs.init(context)
        val original = prefs.editingId
        val begin = LocalDate.of(2032, 12, 1)
        val company = prefs.addWorkplace("달빛 출판사", begin, null)
        try {
            prefs.selectEditing(company.id)
            prefs.updateQuota("병가", 10)
            prefs.updateQuota("연차", 15)
            prefs.updateMonthTotal("특휴", begin, 0)
            prefs.init(context)
            prefs.selectEditing(original)
            val stored = context.getSharedPreferences("leave_prefs", 0)
            val before = stored.getString("workplaces", null)
            val shift = Task(id = "rotation", title = "주간", repeatRule = "DAILY",
                dueDate = Timestamp(Date.from(begin.atStartOfDay(ZoneId.systemDefault()).toInstant())),
                leaves = mapOf("2032-12-01" to "전병가", "2032-12-02" to "후병가",
                    "2032-12-03" to "전반차", "2032-12-04" to "후반차"))
            val records = mutableStateOf(listOf(shift))
            compose.setContent {
                BetterTickTheme {
                    com.bettertick.ui.screens.more.WorkplacesScreen(onBack = {}, tasks = records.value)
                }
            }
            compose.onNodeWithText(company.name).performScrollTo().performClick()
            compose.onNodeWithText("휴가 잔여·사용 내역").performScrollTo().performClick()
            compose.waitUntil(10_000) {
                compose.onAllNodesWithTag("leave-left-병가").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("leave-left-병가").assertTextEquals("9일 남음")
            compose.onNodeWithTag("leave-left-연차").assertTextEquals("14일 남음")
            compose.onNodeWithTag("leave-left-특휴").assertTextEquals("0일 남음")
            compose.onNodeWithTag("leave-portions-연차").assertTextEquals("전반차 0.5일 · 후반차 0.5일")
            capture("leave_balance")
            compose.onNodeWithText("휴가 내역 복사").performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("leave-history-1").performScrollTo().performClick()
            compose.onNodeWithTag("leave-date-1-1").performScrollTo().assertIsDisplayed()
                .assertTextContains("후병가 0.5일", substring = true)
            capture("leave_history")
            compose.runOnIdle {
                records.value = listOf(shift.copy(leaves = shift.leaves - "2032-12-02" + ("2032-12-05" to "후병가")))
            }
            compose.waitUntil(10_000) {
                compose.onAllNodesWithText("2032.12.05", substring = true).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("leave-left-병가").assertTextEquals("9일 남음")
            assertEquals(before, stored.getString("workplaces", null))
            assertEquals(original, prefs.editingId)
        } finally {
            compose.runOnUiThread {
                prefs.deleteWorkplace(company.id)
                prefs.selectEditing(original)
            }
        }
    }

    @Test fun settingsCategoriesKeepWorkAndGeneralControlsReachable() {
        val prefs = com.bettertick.ui.screens.tasks.LeavePrefs
        prefs.init(compose.activity.applicationContext)
        val original = prefs.editingId
        val now = LocalDate.now()
        val company = prefs.addWorkplace("달빛 출판사", now.withDayOfMonth(1), null)
        val page = mutableStateOf<SettingsCategory?>(null)
        var leave: Pair<String, LocalDate>? = null
        var registered = emptyList<Task>()
        try {
            prefs.selectEditing(company.id)
            prefs.updateQuota("연차", 15)
            prefs.selectEditing(original)
            compose.setContent {
                BetterTickTheme {
                    val category = page.value
                    if (category == null) {
                        com.bettertick.ui.screens.more.GeneralSettingsScreen(
                            onOpenCategory = { page.value = it }, onBack = {},
                            onExportTasks = {}, onImportTasks = { 0 })
                    } else {
                        com.bettertick.ui.screens.more.SettingsCategoryScreen(
                            category, onBack = { page.value = null }, onOpenLeave = { type, day -> leave = type to day },
                            workplaceTasks = listOf(
                                Task(title = "야간", dueDate = Timestamp(Date.from(now.atTime(18, 0)
                                    .atZone(ZoneId.systemDefault()).toInstant())), durationMinutes = 900),
                                Task(title = "산책", dueDate = Timestamp(Date.from(now.atStartOfDay(ZoneId.systemDefault()).toInstant())))
                            ), onRegisterWorkplaceShifts = { registered = it })
                    }
                }
            }
            fun row(text: String) = compose.onNodeWithText(text).performScrollTo().assertIsDisplayed()
            fun back() = compose.onNodeWithContentDescription("뒤로").performClick()
            fun snap(name: String) {
                compose.onRoot().captureToImage()
                capture("settings_$name")
            }
            row("시작 화면")
            snap("general")
            compose.onNodeWithText("월급 · 가계부").assertDoesNotExist()
            compose.onNodeWithText("근무지").assertDoesNotExist()
            row("스와이프 동작").performClick()
            row("오른쪽으로 밀 때")
            row("왼쪽으로 밀 때")
            snap("swipes")
            back()
            row("메모 변수").performClick()
            row("변수 만들기")
            back()
            row("하위 페이지 유지")
            row("할 일 내보내기")
            row("할 일 가져오기")
            compose.runOnIdle { page.value = SettingsCategory.WORKPLACES }
            row("현재 근무지")
            snap("employers")
            row("근무표 바로 보기").performClick()
            row("야간 1일")
            back()
            row(company.name).performClick()
            row("근무 시작일")
            row("퇴사일")
            compose.onNodeWithText("휴가 규칙").assertDoesNotExist()
            compose.onNodeWithText("휴가 기록").assertDoesNotExist()
            assertTrue(SettingsCategory.WORKPLACES.availableInPlanner)
            assertFalse(SettingsCategory.LEAVE.availableInPlanner)
            assertFalse(SettingsCategory.SHIFTS.availableInPlanner)
            row("근무 스케줄").performClick()
            row("주·야·비·휴 반복 등록")
            row("야간 · 18:00–09:00 (다음 날)")
            compose.onNodeWithText("산책").assertDoesNotExist()
            compose.onNodeWithText("남은 휴가").assertDoesNotExist()
            snap("workplace_schedule")
            compose.runOnIdle { assertTrue(registered.isEmpty()) }
            row("주·야·비·휴 반복 등록").performClick()
            compose.onNodeWithText("반복 시작일").assertIsDisplayed()
            compose.onNodeWithText("설정").assertIsDisplayed().performClick()
            compose.onNodeWithText("근무 패턴 반복").assertIsDisplayed()
            row("당비휴").performClick().assertIsSelected()
            row("날짜 선택").performClick()
            compose.onNodeWithText("반복 종료일").assertIsDisplayed()
            compose.onNodeWithText("설정").performClick()
            // The only day in the custom interval already has a manually entered night shift.
            compose.onNodeWithText("반복 적용").assertIsNotEnabled()
            row("끝없이").performClick()
            row("주야비휴").performClick()
            capture("workplace_pattern")
            compose.onNodeWithText("반복 적용").assertIsDisplayed().performClick()
            compose.onNodeWithText("근무 스케줄을 달력에 등록했어요.").assertIsDisplayed()
            compose.runOnIdle {
                assertEquals(listOf("주간", "야간", "비번", "휴무"), registered.map { it.title })
                assertTrue(registered.none { it.occursOn(now) })
            }
            compose.onNodeWithText("확인").performClick()
            compose.onNodeWithContentDescription("다음 달").performScrollTo().performClick()
            row("이 달에 표시할 근무가 없어요")
            back()
            row("이름").performClick()
            compose.onNode(hasSetTextAction()).performTextReplacement("달빛 서점")
            compose.onNodeWithText("저장").performClick()
            compose.runOnIdle {
                val changed = prefs.workplaces.first { it.id == company.id }
                assertEquals("달빛 서점", changed.name)
                assertEquals(company.start, changed.start)
                assertEquals(15, changed.quotas["연차"])
                prefs.renameWorkplace(company.id, company.name)
            }
            back()
            row("근무지 추가")
            compose.runOnIdle {
                prefs.selectEditing(original)
                page.value = SettingsCategory.LEAVE
            }
            row(company.name)
            snap("leave")
            compose.onNodeWithText("남은 휴가 이월").assertDoesNotExist()
            listOf("지휴", "특휴", "연차", "병가").forEach { type ->
                row(type).performClick()
                compose.runOnIdle {
                    assertEquals(type to now, leave)
                    assertEquals(company.id, prefs.editingId)
                }
            }
            row("스케줄 보기 버튼")
            compose.runOnIdle { page.value = SettingsCategory.SHIFTS }
            row("주간").performClick()
            row("기본 색으로")
            compose.onNodeWithContentDescription("#F2C94C").assertIsDisplayed()
            snap("shifts")
            prefs.COLOR_KINDS.forEach { row(com.bettertick.data.model.shiftKindName(it)) }
            compose.runOnIdle { page.value = SettingsCategory.COLORS }
            compose.onNodeWithContentDescription("색 추가").performScrollTo().assertIsDisplayed()
        } finally {
            compose.runOnIdle {
                prefs.deleteWorkplace(company.id)
                prefs.selectEditing(original)
            }
        }
    }

    @Test fun paySettingsSeparateWorkplaceAndRecurringMoney() {
        var exited = false
        compose.setContent {
            BetterTickTheme {
                com.bettertick.ui.screens.more.SettingsCategoryScreen(SettingsCategory.PAY,
                    onBack = { exited = true }, onOpenLeave = { _, _ -> })
            }
        }
        fun row(text: String) = compose.onNodeWithText(text).performScrollTo().assertIsDisplayed()
        fun back() = compose.onNodeWithContentDescription("뒤로").performClick()
        row("월급날")
        compose.onNodeWithText("설정할 근무지").assertDoesNotExist()
        compose.onRoot().captureToImage()
        capture("settings_pay")
        val pages = listOf("지급과 공제" to "항목 추가", "군 복무 월급" to "군 복무 월급",
            "월별 금액 수정" to "달 추가", "연간 미리보기" to "연간 합계",
            "고정 수입·지출" to "고정 수입 추가 (용돈 등)")
        for ((title, detail) in pages) {
            row(title).performClick()
            if (title == "군 복무 월급") {
                compose.onNode(isToggleable()).performScrollTo().assertIsDisplayed()
            } else row(detail)
            back()
            compose.runOnIdle { assertFalse(exited) }
            compose.onNodeWithText("월급 · 가계부").assertIsDisplayed()
        }
        back()
        compose.runOnIdle { assertTrue(exited) }
    }

    @Test fun colorPreviewReflectsSavedAccentAndKeepsChangesLocalUntilApply() {
        val oldName = ThemeState.themeName
        val oldSkin = ThemeState.styleSkin
        val oldAccent = ThemeState.colorThemeAccent
        val oldDark = ThemeState.darkTheme
        val oldFollow = ThemeState.followSystemDark
        val sand = androidx.compose.ui.graphics.Color(0xFFF0B27A)
        try {
            compose.runOnUiThread {
                ThemeState.updateFollowSystemDark(false)
                ThemeState.applyStyleSkin(StyleSkin.PEACH)
                ThemeState.applyTheme(ThemeState.DEFAULT_THEME_NAME, TickBlue, false)
            }
            compose.setContent {
                BetterTickTheme { com.bettertick.ui.screens.more.AppearanceScreen(onBack = {}) }
            }
            fun openTheme(name: String, expected: Int) {
                compose.onNodeWithText(name).performScrollTo().performClick()
                val date = compose.onNodeWithTag("preview-date-$name").assertIsDisplayed()
                    .fetchSemanticsNode().boundsInWindow
                // Check the fill above the number after the display has caught up with Compose.
                compose.waitUntil(5_000) {
                    val bitmap = instrumentation.uiAutomation.takeScreenshot() ?: return@waitUntil false
                    try {
                        val actual = bitmap.getPixel(date.center.x.toInt(), (date.top + date.height * .16f).toInt())
                        listOf(16, 8, 0).all { shift ->
                            abs(((actual shr shift) and 255) - ((expected shr shift) and 255)) <= 3
                        }
                    } finally {
                        bitmap.recycle()
                    }
                }
            }
            openTheme("진주색", 0xFFD5DBDB.toInt())
            compose.onNodeWithText("테마 적용").assertIsEnabled()
            capture("detail_pearl")
            compose.onNodeWithContentDescription("뒤로").performClick()
            compose.runOnIdle {
                ThemeState.applyStyleSkin(StyleSkin.LAVENDER)
                ThemeState.applyTheme(ThemeState.DARK_THEME_NAME, sand, true)
            }
            openTheme(ThemeState.DARK_THEME_NAME, sand.toArgb())
            compose.onNodeWithContentDescription("강조색 살구색").assertIsSelected().assertIsDisplayed()
            compose.onNodeWithText("사용 중").assertIsNotEnabled()
            capture("detail_dark")
            compose.onNodeWithContentDescription("강조색 청록").performClick().assertIsSelected()
            compose.onNodeWithText("테마 적용").assertIsEnabled()
            compose.runOnIdle { assertEquals(sand, ThemeState.colorThemeAccent) }
            compose.onNodeWithContentDescription("뒤로").performClick()
            openTheme("서울", 0xFF3FB7A0.toInt())
            capture("detail_city")
            compose.onNodeWithContentDescription("뒤로").performClick()
            openTheme(ThemeState.DARK_THEME_NAME, sand.toArgb())
            compose.onNodeWithContentDescription("강조색 살구색").assertIsSelected()
            compose.onNodeWithContentDescription("강조색 청록").performClick()
            compose.onNodeWithText("테마 적용").performClick()
            compose.runOnIdle {
                assertEquals(androidx.compose.ui.graphics.Color(0xFF22A6B3), ThemeState.colorThemeAccent)
                assertEquals(StyleSkin.LAVENDER, ThemeState.styleSkin)
                assertTrue(ThemeState.darkTheme)
            }
        } finally {
            compose.runOnUiThread {
                ThemeState.applyTheme(oldName, oldAccent, oldDark)
                ThemeState.updateFollowSystemDark(oldFollow)
                ThemeState.applyStyleSkin(oldSkin)
            }
        }
    }

    @Test fun cozySkinPickerAppliesAndRestoresSavedColorTheme() {
        val context = compose.activity.applicationContext
        val oldSkin = ThemeState.styleSkin
        val oldAccent = ThemeState.colorThemeAccent
        val oldName = ThemeState.themeName
        val oldDark = ThemeState.darkTheme
        val oldFollow = ThemeState.followSystemDark
        val skin = com.bettertick.ui.theme.StyleSkin.PEACH
        val priorColors = ThemeState.colorsFor(skin)
        val savedAccent = androidx.compose.ui.graphics.Color(0xFF36715D)
        try {
            compose.runOnUiThread {
                ThemeState.init(context)
                ThemeState.applyTheme("fixture", savedAccent, false)
                ThemeState.updateFollowSystemDark(false)
                ThemeState.applyStyleSkin(com.bettertick.ui.theme.StyleSkin.CLASSIC)
            }
            compose.setContent {
                BetterTickTheme { com.bettertick.ui.screens.more.AppearanceScreen(onBack = {}) }
            }
            val follow = compose.onNodeWithText("기기 다크 모드 연동")
            follow.assertIsOff().performClick().assertIsOn().performClick().assertIsOff()
            compose.onNodeWithTag("skin-peach").performScrollTo().performClick()
            compose.onNodeWithTag("skin-peach").assertIsSelected()
            compose.runOnIdle {
                assertEquals(skin, ThemeState.styleSkin)
                assertEquals(skin.palette(false), ThemeState.palette)
                assertEquals(skin.accent(false), ThemeState.accentColor)
                ThemeState.init(context)
                assertEquals(skin, ThemeState.styleSkin)
            }
            capture("cozy_appearance_peach")
            compose.onNodeWithTag("palette-peach").performScrollTo().assertIsSelected()
            compose.onNodeWithTag("palette-sage").performScrollTo().performClick().assertIsSelected()
            compose.runOnIdle {
                ThemeState.init(context)
                assertEquals(StyleSkin.PEACH, ThemeState.styleSkin)
                assertEquals(StyleSkin.SAGE.palette(false), ThemeState.palette)
                assertEquals(StyleSkin.SAGE.accent(false), WidgetPalette.current().accent)
                assertEquals(StyleSkin.SAGE.accent(true), WidgetPalette.current("black").accent)
                assertFalse(ThemeState.isDark)
                assertEquals(savedAccent, ThemeState.colorThemeAccent)
            }
            compose.onNodeWithTag("skin-peach").assertIsSelected()
            compose.onNodeWithTag("palette-sage").assertIsSelected()
            capture("palette_picker")
            compose.runOnIdle { ThemeState.applyTheme(ThemeState.DARK_THEME_NAME, savedAccent, true) }
            compose.onNodeWithTag("skin-lavender").performScrollTo().performClick().assertIsSelected()
            compose.onNodeWithTag("skin-peach").assertIsNotSelected()
            compose.runOnIdle {
                assertEquals(StyleSkin.LAVENDER.palette(true), ThemeState.palette)
                assertEquals(savedAccent, ThemeState.colorThemeAccent)
            }
            capture("cozy_appearance_lavender_dark")
            for (choice in listOf(StyleSkin.OCEAN, StyleSkin.MAPLE)) {
                compose.onNodeWithTag("skin-" + choice.key).performScrollTo().performClick().assertIsSelected()
                compose.onNodeWithTag("palette-" + choice.key).assertIsSelected()
                compose.runOnIdle {
                    ThemeState.init(context)
                    assertEquals(choice, ThemeState.styleSkin)
                    assertEquals(choice.palette(true), ThemeState.palette)
                    assertEquals(choice.accent(false), WidgetPalette.current("white").accent)
                    assertEquals(savedAccent, ThemeState.colorThemeAccent)
                }
            }
            compose.onNodeWithTag("skin-classic").performScrollTo()
            capture("skins_maple_dark")
            compose.onNodeWithTag("skin-lavender").performScrollTo().performClick()
            compose.onNodeWithText(ThemeState.DARK_THEME_NAME).performScrollTo().assertIsDisplayed().assertIsSelected()
            compose.onNodeWithText("샌프란시스코").performScrollTo().assertIsDisplayed()
            capture("cozy_appearance_colors")
            compose.onNodeWithTag("skin-peach").performScrollTo().performClick()
            compose.onNodeWithTag("palette-sage").performScrollTo().assertIsSelected()
            compose.runOnIdle { assertEquals(StyleSkin.SAGE.palette(true), ThemeState.palette) }
            compose.onNodeWithTag("palette-peach").performScrollTo().performClick().assertIsSelected()
            compose.onNodeWithTag("skin-classic").performScrollTo().performClick()
            compose.runOnIdle {
                assertEquals(savedAccent, ThemeState.accentColor)
                assertTrue(ThemeState.darkTheme)
                assertEquals(com.bettertick.ui.theme.StyleSkin.CLASSIC, ThemeState.styleSkin)
            }
        } finally {
            compose.runOnUiThread {
                ThemeState.applyStyleSkin(skin)
                ThemeState.applyPalette(priorColors)
                ThemeState.applyTheme(oldName, oldAccent, oldDark)
                ThemeState.updateFollowSystemDark(oldFollow)
                ThemeState.applyStyleSkin(oldSkin)
            }
        }
    }

    @Test fun calendarSwipeOpensARealListPicker() {
        val day = LocalDate.of(2027, 1, 14)
        val board = TaskList("work", "업무", viewType = "kanban", kanbanColumns = listOf("진행 중"))
        val target = TaskList("home", "집에서 할 일", icon = "🏠")
        val item = Task("walk", title = "산책하고 새해 계획 정리하기", listId = board.id, kanbanColumn = "진행 중")
        var changed: Task? = null
        compose.setContent {
            BetterTickTheme {
                SelectedDatePanel(listOf(item), day, {}, {}, Modifier.fillMaxSize(),
                    lists = listOf(board, target), detailListName = { board.name }, onUpdateTask = { changed = it }, onShowWeek = {}, today = day)
            }
        }
        compose.onNodeWithText(item.title).performTouchInput { swipeLeft() }
        compose.onNodeWithContentDescription("이동").assertIsDisplayed().performClick()
        compose.onNodeWithText("기본함").assertIsDisplayed()
        compose.onNodeWithText(target.name).performClick()
        compose.runOnIdle {
            assertEquals(item.copy(listId = target.id, kanbanColumn = ""), changed)
            assertSame(item, changed!!.editorOriginal)
        }
    }

    @Test fun movingListsKeepsTheRealSelectionThroughSearchAndCreation() {
        val work = TaskList("work", "업무", viewType = "kanban", isPinned = true)
        val home = TaskList("home", "집에서 할 일", icon = "🏠")
        val fitness = TaskList("health", "운동 계획", viewType = "timetable", color = "#6DA27C")
        val personal = TaskList("personal", "나중에 읽을 책", color = "#AA83DA")
        val chosen = mutableListOf<String>()
        var dismissed = false
        var attempts = 0
        var created: TaskList? = null
        val skin = ThemeState.styleSkin
        val dark = ThemeState.darkTheme
        val follow = ThemeState.followSystemDark
        val theme = ThemeState.themeName
        val accent = ThemeState.colorThemeAccent
        try {
            compose.runOnUiThread {
                ThemeState.updateFollowSystemDark(false)
                ThemeState.applyTheme(ThemeState.DARK_THEME_NAME, TickBlue, true)
                ThemeState.applyStyleSkin(StyleSkin.PEACH)
            }
            compose.setContent {
                BetterTickTheme {
                    MoveTaskListSheet(
                        listOf(home, fitness, work, personal), work.id,
                        onDismiss = { dismissed = true }, onPick = { chosen.add(it) },
                        onCreateList = {
                            if (++attempts == 1) error("첫 저장 실패")
                            created = it
                            "new-list"
                        }
                    )
                }
            }
            compose.onNodeWithText(work.name).assertIsSelected()
            compose.onNodeWithText("기본함").assertIsNotSelected()
            capture("move_dark")
            val search = compose.onNodeWithContentDescription("목록 검색")
            search.performTextInput("기본")
            compose.onNodeWithText(work.name).assertDoesNotExist()
            compose.onNodeWithText("기본함").assertIsNotSelected()
            compose.onNodeWithContentDescription("검색어 지우기").performClick()
            compose.onNodeWithText(work.name).assertIsSelected()
            compose.runOnIdle {
                ThemeState.applyTheme("진주색", TickBlue, false)
                ThemeState.applyStyleSkin(StyleSkin.SAGE)
            }
            search.performImeAction()
            compose.waitForIdle()
            capture("move_light")
            search.performTextInput("여행 준비")
            compose.onNodeWithText("일치하는 목록이 없어요.").assertExists()
            compose.onNodeWithText("목록 추가").performScrollTo().assertIsDisplayed().performClick()
            val name = compose.onNodeWithContentDescription("목록 이름")
            name.assertTextContains("여행 준비")
            name.performTextReplacement("  업무  ")
            compose.onNodeWithText("추가").assertIsNotEnabled()
            compose.onNodeWithText("이미 있는 목록 이름이에요.").assertExists()
            name.performTextReplacement("  여행 준비  ")
            name.performImeAction()
            compose.onNodeWithText("저장하지 못했어요.", substring = true).assertExists()
            compose.runOnIdle { assertTrue(chosen.isEmpty()); assertFalse(dismissed) }
            compose.onNodeWithText("추가").performScrollTo().assertIsDisplayed().performClick()
            compose.runOnIdle {
                assertEquals("여행 준비", created?.name)
                assertEquals(2, attempts)
                assertEquals(listOf("new-list"), chosen)
                assertTrue(dismissed)
            }
        } finally {
            compose.runOnUiThread {
                ThemeState.applyTheme(theme, accent, dark)
                ThemeState.applyStyleSkin(skin)
                ThemeState.updateFollowSystemDark(follow)
            }
        }
    }

    @Test fun movingDifferentListsDoesNotPreselectInboxOrWriteOnCancel() {
        val old = TaskList("work", "업무", viewType = "kanban", kanbanColumns = listOf("진행 중"))
        val original = Task("meeting", title = "회의", listId = old.id, kanbanColumn = "진행 중")
        assertEquals(original, original.movedToList(old.id))
        assertEquals("", original.movedToList("").kanbanColumn)
        var closed = false
        compose.setContent {
            BetterTickTheme {
                MoveTaskListSheet(listOf(old), null, { closed = true }, { fail("unexpected pick") }, hasSeries = true)
            }
        }
        compose.onNodeWithText("기본함").assertIsNotSelected()
        compose.onNodeWithText(old.name).assertIsNotSelected()
        compose.onNodeWithText("반복 일정은", substring = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("닫기").performClick()
        compose.runOnIdle { assertTrue(closed) }
    }

    @Test fun listEditorKeepsTheNameAndBoardWhenSavingNeedsARetry() {
        val original = TaskList("work", "업무", viewType = "kanban", isPinned = true,
            color = "#6DA27C", kanbanColumns = listOf("검토", "진행 중"))
        val other = TaskList("home", "집에서 할 일")
        val saved = mutableListOf<TaskList>()
        var closed = false
        compose.setContent {
            BetterTickTheme {
                com.bettertick.ui.screens.lists.ListEditor(original, listOf(original, other), { closed = true }) {
                    saved.add(it)
                    if (saved.size == 1) error("저장 실패")
                }
            }
        }
        val name = compose.onNode(hasImeAction(androidx.compose.ui.text.input.ImeAction.Done))
        compose.onNodeWithContentDescription("목록 색상 #6DA27C").assertIsSelected()
        compose.onNodeWithContentDescription("시간표").performScrollTo().assertIsDisplayed()
        compose.waitForIdle()
        capture("move_editor")
        name.performScrollTo().performTextReplacement("  집에서 할 일 ")
        compose.onNodeWithContentDescription("저장").assertIsNotEnabled()
        name.performTextReplacement("  업무 기록 ")
        name.performImeAction()
        compose.onNodeWithText("저장하지 못했어요.", substring = true).performScrollTo().assertIsDisplayed()
        compose.runOnIdle { assertFalse(closed) }
        name.assertTextContains("  업무 기록 ")
        compose.onNodeWithContentDescription("저장").performScrollTo().performClick()
        compose.runOnIdle {
            assertTrue(closed)
            assertEquals(List(2) { original.copy(name = "업무 기록") }, saved)
        }
    }

    @Test fun savedListsRoundTripPinnedStateAndCreateOffline() {
        val options = FirebaseOptions.Builder().setProjectId("demo-lists-offline")
            .setApplicationId("1:123456789:android:1234567890abcdef").setApiKey("demo-only").build()
        val app = FirebaseApp.initializeApp(compose.activity.applicationContext, options, "move-list-test")
        val db = FirebaseFirestore.getInstance(app)
        try {
            db.useEmulator("127.0.0.1", 8080)
            runBlocking {
                withTimeout(15_000) {
                    db.disableNetwork().await()
                    val lists = db.collection("lists")
                    val pinned = TaskList("work", "업무", isPinned = true)
                    val doc = lists.document(pinned.id)
                    doc.set(pinned)
                    val snapshot = doc.get(Source.CACHE).await()
                    assertTrue(snapshot.toSavedList()!!.isPinned)
                    doc.update("isPinned", false)
                    assertFalse(doc.get(Source.CACHE).await().toSavedList()!!.isPinned)
                    val added = TaskList(name = "여행 준비", isDefault = true)
                    val id = lists.createLocalList(added)
                    val saved = lists.document(id).get(Source.CACHE).await()
                    assertTrue(saved.metadata.hasPendingWrites())
                    assertEquals("여행 준비", saved.toSavedList()!!.name)
                    assertTrue(saved.toSavedList()!!.isDefault)
                    assertEquals(id, saved.toSavedList()!!.id)
                }
            }
        } finally {
            runBlocking { db.terminate().await(); db.clearPersistence().await() }
            app.delete()
        }
    }

    @Test fun calendarFamilyChevronHasItsOwnTargetAwayFromCompletion() {
        val day = LocalDate.of(2026, 12, 27)
        val parent = Task(id = "fold-target-parent", title = "주말 계획", notes = "다음 주 준비를 메모해 두기",
            repeatRule = "CUSTOM|ByDueDate|4|Day||")
        val child = Task(id = "fold-target-child", parentId = parent.id, title = "책 읽기")
        val prefs = com.bettertick.ui.screens.calendar.CalendarPrefs
        var checked: String? = null
        try {
            compose.runOnIdle { if (parent.id in prefs.collapsedParents) prefs.toggleCollapsed(parent.id) }
            compose.setContent {
                BetterTickTheme {
                    SelectedDatePanel(listOf(parent, child), day, { checked = it.id }, {},
                        Modifier.fillMaxSize(), today = day)
                }
            }
            val fold = compose.onNodeWithContentDescription("하위 할일 접기").assertIsDisplayed()
            fold.assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
            compose.onNodeWithText("책 읽기").assertIsDisplayed()
            capture("calendar_family_fold")
            fold.performTouchInput { click() }
            compose.onNodeWithText("책 읽기").assertDoesNotExist()
            compose.runOnIdle { assertNull(checked) }

            val reopen = compose.onNodeWithContentDescription("하위 할일 펼치기").assertIsDisplayed()
            val checkbox = compose.onNode(SemanticsMatcher.expectValue(SemanticsProperties.Role,
                androidx.compose.ui.semantics.Role.Checkbox), useUnmergedTree = true).assertIsDisplayed()
            assertTrue(checkbox.fetchSemanticsNode().boundsInRoot.right < reopen.fetchSemanticsNode().boundsInRoot.left)
            checkbox.performTouchInput { click() }
            compose.runOnIdle { assertEquals(parent.id, checked) }
            compose.onNodeWithText("책 읽기").assertDoesNotExist()
            reopen.performTouchInput { click() }
            compose.onNodeWithText("책 읽기").assertIsDisplayed()
        } finally {
            compose.runOnIdle { if (parent.id in prefs.collapsedParents) prefs.toggleCollapsed(parent.id) }
        }
    }

    @Test fun narrowCalendarFamilyKeepsFoldCheckboxAndReorderSeparateAtLargeText() {
        val day = LocalDate.of(2026, 12, 27)
        val parent = Task(id = "compact-fold-parent", title = "휴", notes = "다음 주 준비를 메모해 두기")
        val child = Task(id = "compact-fold-child", parentId = parent.id, title = "산책")
        val other = Task(id = "compact-fold-other", title = "저녁 계획")
        val prefs = com.bettertick.ui.screens.calendar.CalendarPrefs
        var checked: String? = null
        var opened: String? = null
        var reordered: List<String>? = null
        try {
            compose.runOnIdle { if (parent.id in prefs.collapsedParents) prefs.toggleCollapsed(parent.id) }
            compose.setContent {
                BetterTickTheme {
                    val density = Density(LocalDensity.current.density, fontScale = 1.75f)
                    androidx.compose.runtime.CompositionLocalProvider(LocalDensity provides density) {
                        SelectedDatePanel(listOf(parent, child, other), day, { checked = it.id }, { opened = it.id },
                            Modifier.widthIn(max = 320.dp).fillMaxSize(), today = day,
                            onReorder = { reordered = it })
                    }
                }
            }
            compose.onNodeWithText("휴").assertIsDisplayed()
            compose.onNodeWithContentDescription("하위 할일 접기").performTouchInput { click() }
            compose.onNodeWithText("산책").assertDoesNotExist()
            val reopen = compose.onNodeWithContentDescription("하위 할일 펼치기").assertIsDisplayed()
            val check = compose.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role,
                androidx.compose.ui.semantics.Role.Checkbox), useUnmergedTree = true).onFirst()
            val reorder = compose.onAllNodesWithContentDescription("순서 변경", useUnmergedTree = true).onFirst()
            assertTrue(check.fetchSemanticsNode().boundsInRoot.right < reopen.fetchSemanticsNode().boundsInRoot.left)
            assertTrue(reorder.fetchSemanticsNode().boundsInRoot.left >= reopen.fetchSemanticsNode().boundsInRoot.right)
            check.performTouchInput { click() }
            compose.runOnIdle { assertEquals(parent.id, checked); assertNull(opened); assertNull(reordered) }
            val otherCenter = compose.onNodeWithText(other.title).fetchSemanticsNode().boundsInRoot.center.y
            val fromY = reorder.fetchSemanticsNode().boundsInRoot.center.y
            val offset = otherCenter - fromY + 50 * compose.activity.resources.displayMetrics.density
            reorder.performTouchInput {
                down(center)
                advanceEventTime(850)
                moveBy(Offset(0f, 2f))
                moveBy(Offset(0f, offset))
                up()
            }
            compose.runOnIdle { assertEquals(listOf(other.id, parent.id, child.id), reordered); assertNull(opened) }
            reopen.performTouchInput { click() }
            compose.onNodeWithText("산책").assertIsDisplayed()
            capture("calendar_family_fold_narrow")
            compose.onNodeWithText("휴").performTouchInput { click() }
            compose.runOnIdle { assertEquals(parent.id, opened) }
        } finally {
            compose.runOnIdle { if (parent.id in prefs.collapsedParents) prefs.toggleCollapsed(parent.id) }
        }
    }

    @Test fun calendarSwipeSavesTheChosenDateWithoutChangingTimeOrNotes() {
        val day = LocalDate.of(2027, 1, 14)
        val zone = ZoneId.systemDefault()
        val start = day.atTime(15, 30).atZone(zone).toInstant()
        val task = Task("walk", title = "산책하고 새해 계획 정리하기", notes = "준비물 확인",
            dueDate = com.google.firebase.Timestamp(java.util.Date.from(start)),
            durationMinutes = 75, reminders = listOf(15, 30))
        var changed: Task? = null
        compose.setContent {
            BetterTickTheme {
                SelectedDatePanel(listOf(task), day, {}, {}, Modifier.fillMaxSize(),
                    onUpdateTask = { changed = it }, onShowWeek = {}, today = day)
            }
        }
        compose.onNodeWithText(task.title).performTouchInput { swipeLeft() }
        compose.onNodeWithContentDescription("날짜").assertIsDisplayed().performClick()
        compose.onNodeWithText("날짜 선택").performScrollTo().performClick()
        compose.onNodeWithText("18").performScrollTo().performClick()
        compose.waitForIdle()
        capture("swdate_picker")
        compose.onNodeWithText("확인").performScrollTo().assertIsDisplayed()
        capture("swdate_footer")
        compose.onNodeWithText("확인").performClick()
        compose.runOnIdle {
            assertNotNull("날짜 변경이 저장되지 않았어요", changed)
            val expected = day.withDayOfMonth(18).atTime(15, 30).atZone(zone).toInstant()
            assertEquals(task.copy(dueDate = com.google.firebase.Timestamp(java.util.Date.from(expected))), changed)
        }
    }

    private val seriesDay = LocalDate.of(2027, 1, 14)
    private val seriesStart = seriesDay.minusDays(4)
    private fun openSeries(rule: String = "DAILY"): Task {
        val start = seriesStart.atTime(15, 30).atZone(ZoneId.systemDefault()).toInstant()
        val task = Task("series", title = "저녁 산책", repeatRule = rule, repeatEnd = "COUNT:5",
            dueDate = Timestamp(Date.from(start)), durationMinutes = 90, reminders = listOf(15, 30),
            completedDates = listOf(seriesStart.toString()), exceptions = listOf("2027-01-12"))
        val open = mutableStateOf(true)
        compose.setContent {
            BetterTickTheme {
                if (open.value) TaskDetailSheet(task, "기본함", { open.value = false }, { saved = it }, {},
                    occurrenceDate = seriesDay)
            }
        }
        compose.onNodeWithText("1월 14일 (목)").performClick()
        return task
    }

    private fun closeSeries() {
        compose.onNodeWithTag("task-detail-header").performTouchInput {
            swipe(center, androidx.compose.ui.geometry.Offset(center.x, center.y + 950f), durationMillis = 250L)
        }
        compose.waitUntil(5_000) { compose.onAllNodesWithTag("task-detail-surface").fetchSemanticsNodes().isEmpty() }
    }

    @Test fun confirmingALaterDayDoesNotRestartTheSeries() {
        val original = openSeries()
        compose.onNodeWithText("확인").performScrollTo().performClick()
        closeSeries()
        val after = saved ?: original
        assertEquals(original.dueDate, after.dueDate)
        assertEquals(original.reminders, after.reminders)
        assertEquals(original.completedDates, after.completedDates)
        assertEquals(original.exceptions, after.exceptions)
        assertEquals(90, after.durationMinutes)
        assertTrue(after.occursOn(seriesStart))
        assertFalse(after.occursOn(seriesStart.plusDays(2)))
        assertTrue(after.occursOn(seriesDay))
        assertFalse(after.occursOn(seriesDay.plusDays(1)))
    }

    @Test fun editingTimeKeepsTheSelectedDayAndShiftCycle() {
        val original = openSeries("CUSTOM|ByDueDate|4|Day||")
        compose.onNodeWithContentDescription("시간 지우기").performScrollTo().performClick()
        compose.onNodeWithText("확인").performScrollTo().performClick()
        compose.onNodeWithText("1월 14일 (목)").assertIsDisplayed().performClick()
        compose.onNodeWithText("확인").performScrollTo().performClick()
        closeSeries()
        val after = requireNotNull(saved)
        assertEquals(Timestamp(Date.from(seriesStart.atStartOfDay(ZoneId.systemDefault()).toInstant())), after.dueDate)
        assertTrue(after.reminders.isEmpty())
        assertEquals(original.repeatRule, after.repeatRule)
        assertEquals(original.repeatEnd, after.repeatEnd)
        assertTrue(after.occursOn(seriesStart))
        assertTrue(after.occursOn(seriesDay))
        assertFalse(after.occursOn(seriesDay.plusDays(1)))
    }

    @Test fun seriesCannotStartPastItsEndAndClearingOnlyRunsAfterConfirmation() {
        var clears = 0
        compose.setContent {
            BetterTickTheme {
                TaskDatePickerSheet(
                    initialDate = seriesDay, seriesStart = seriesStart, initialRepeat = RepeatChoice.Daily,
                    initialRepeatEnd = RepeatEnd.ByDate(seriesDay.plusDays(1)),
                    onDismiss = {}, onDelete = { clears++ }, onConfirm = { _, _, _, _, _ -> fail("invalid range") }
                )
            }
        }
        compose.onNodeWithText("18").performScrollTo().performClick()
        compose.onNodeWithText("확인").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("시작일보다", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("14").performScrollTo().performClick()
        compose.onNodeWithText("확인").performScrollTo().assertIsEnabled()
        compose.onNodeWithText("날짜 지우기").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(0, clears) }
        compose.onNodeWithText("지우기").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(1, clears) }
    }

    @Test fun stoppingRepeatKeepsOnlyTheDisplayedDayAndDropsTheEndCondition() {
        val original = openSeries()
        compose.onNodeWithContentDescription("반복 지우기").performScrollTo().performClick()
        compose.onNodeWithText("확인").performScrollTo().performClick()
        compose.onNodeWithText("반복 해제").assertIsDisplayed().performClick()
        closeSeries()
        val after = requireNotNull(saved)
        assertNull(after.repeatRule)
        assertNull(after.repeatEnd)
        assertEquals(original.reminders, after.reminders)
        assertFalse(after.occursOn(seriesStart))
        assertTrue(after.occursOn(seriesDay))
    }

    @Test fun durationShowsTheActualMinutesAndAllDayKeepsTheSeries() {
        val original = openSeries()
        compose.onNodeWithText("지속 시간").performScrollTo().performClick()
        compose.onNodeWithText("하루 종일").assertIsDisplayed()
        capture("anchor_duration")
        compose.onNodeWithText("1시간 30분").assertIsDisplayed()
        compose.onNodeWithText("하루 종일").performClick()
        compose.onNodeWithText("매일").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("5회").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("날짜").performScrollTo().performClick()
        compose.onNodeWithContentDescription("시간 지우기").assertDoesNotExist()
        compose.onNodeWithText("확인").performScrollTo().performClick()
        closeSeries()
        val after = requireNotNull(saved)
        assertEquals(original.reminders, after.reminders)
        assertEquals(original.repeatRule, after.repeatRule)
        assertEquals(original.repeatEnd, after.repeatEnd)
        assertEquals(Timestamp(Date.from(seriesStart.atStartOfDay(ZoneId.systemDefault()).toInstant())), after.dueDate)
    }

    @Test fun allDaySeriesDoesNotGainAnAfternoonTimeInDurationTab() {
        var confirmed = false
        compose.setContent {
            BetterTickTheme {
                TaskDatePickerSheet(
                    initialDate = seriesDay, seriesStart = seriesStart, initialRepeat = RepeatChoice.Daily,
                    initialReminders = listOf(15, 60), onDismiss = {}, onDelete = {},
                    onRemindersChosen = { assertEquals(listOf(15, 60), it) },
                    onConfirm = { day, time, _, rule, _ ->
                        assertEquals(seriesStart, day)
                        assertNull(time)
                        assertEquals(RepeatChoice.Daily, rule)
                        confirmed = true
                    }
                )
            }
        }
        compose.onNodeWithText("지속 시간").performScrollTo().performClick()
        compose.onNodeWithText("확인").performScrollTo().performClick()
        compose.runOnIdle { assertTrue(confirmed) }
    }

    @Test fun seriesChangesNeedConfirmationBeforeApplyingReminders() {
        val skin = ThemeState.styleSkin
        val dark = ThemeState.darkTheme
        val follow = ThemeState.followSystemDark
        val theme = ThemeState.themeName
        val accent = ThemeState.colorThemeAccent
        try {
            compose.runOnUiThread {
                ThemeState.updateFollowSystemDark(false)
                ThemeState.applyTheme(ThemeState.DARK_THEME_NAME, TickBlue, true)
                ThemeState.applyStyleSkin(StyleSkin.PEACH)
            }
            val original = openSeries()
            compose.onNodeWithText("반복 전체", substring = true).performScrollTo().assertIsDisplayed()
            capture("anchor_dark")
            fun press(label: String) = compose.onNodeWithText(label).performScrollTo().performClick()
            press("지속 시간")
            compose.onNodeWithText("1시간 30분").assertIsDisplayed()
            capture("anchor_timed")
            press("날짜")
            press("날짜 지우기")
            compose.onNodeWithText("반복 일정을 지울까요?").assertIsDisplayed()
            compose.onNodeWithText("돌아가기").performClick()
            compose.onNodeWithContentDescription("반복 지우기").performScrollTo().performClick()
            press("확인")
            compose.onNodeWithText("반복을 해제할까요?").assertIsDisplayed()
            compose.onNodeWithText("돌아가기").performClick()
            press("취소")
            compose.onNodeWithText("1월 14일 (목)").performClick()
            compose.onNodeWithContentDescription("알림 지우기").performScrollTo().performClick()
            press("18")
            press("확인")
            compose.onNodeWithText("반복 시작일을 바꿀까요?").assertIsDisplayed()
            compose.onNodeWithText("돌아가기").performClick()
            press("취소")
            compose.onNodeWithContentDescription("알림 설정됨").assertExists()
            compose.runOnUiThread {
                ThemeState.applyTheme("진주색", TickBlue, false)
                ThemeState.applyStyleSkin(StyleSkin.SAGE)
            }
            compose.onNodeWithText("1월 14일 (목)").performClick()
            press("18")
            press("확인")
            compose.onNodeWithText("반복 시작일을 바꿀까요?").assertIsDisplayed()
            capture("anchor_light")
            compose.onNodeWithText("시작일 변경").assertIsDisplayed().performClick()
            closeSeries()
            val after = requireNotNull(saved)
            assertEquals(original.reminders, after.reminders)
            assertEquals(original.repeatEnd, after.repeatEnd)
            assertEquals(original.completedDates, after.completedDates)
            assertEquals(Timestamp(Date.from(seriesDay.plusDays(4).atTime(15, 30)
                .atZone(ZoneId.systemDefault()).toInstant())), after.dueDate)
        } finally {
            compose.runOnUiThread {
                ThemeState.applyTheme(theme, accent, dark)
                ThemeState.applyStyleSkin(skin)
                ThemeState.updateFollowSystemDark(follow)
            }
        }
    }

    @Test fun repeatingSwipeTargetsOnlyTheCalendarDay() {
        val day = LocalDate.of(2027, 1, 14)
        val start = day.minusDays(4).atTime(15, 30).atZone(ZoneId.systemDefault()).toInstant()
        val task = Task("walk", title = "산책하고 새해 계획 정리하기", repeatRule = "DAILY",
            dueDate = com.google.firebase.Timestamp(java.util.Date.from(start)))
        val skipped = mutableListOf<LocalDate>()
        val moved = mutableListOf<Pair<LocalDate, LocalDate>>()
        compose.setContent {
            BetterTickTheme {
                SelectedDatePanel(listOf(task), day, {}, {}, Modifier.fillMaxSize(),
                    onUpdateTask = { fail("시리즈 전체 수정") }, onDelete = { fail("시리즈 삭제") },
                    onSkipOccurrence = { _, from -> skipped.add(from) },
                    onMoveOccurrence = { _, from, to -> moved.add(from to to) }, onShowWeek = {}, today = day)
            }
        }
        fun open() {
            compose.onNodeWithText(task.title).performTouchInput { swipeLeft() }
            compose.onNodeWithContentDescription("날짜 · 이날만").assertIsDisplayed().performClick()
            compose.onNodeWithText("날짜 지우기").assertDoesNotExist()
            compose.onNodeWithText("날짜 변경 · 이날만").assertIsDisplayed()
        }
        open()
        compose.onNodeWithText("날짜 선택").performScrollTo().performClick()
        compose.onNodeWithText("18").performScrollTo().performClick()
        compose.onNodeWithText("확인").performScrollTo().performClick()
        compose.onNodeWithText("같은 일정이 이미 있어요").assertIsDisplayed()
        compose.runOnIdle { assertTrue(moved.isEmpty()) }
        compose.onNodeWithText("취소").performClick()
        compose.onNodeWithText("확인").performScrollTo().performClick()
        compose.onNodeWithText("이날만 옮기기").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(listOf(day to day.plusDays(4)), moved) }
        open()
        compose.onNodeWithText("하루만 건너뛰기").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(listOf(day), skipped)
            assertEquals(1, moved.size)
        }
    }

    @Test fun repeatingListMoveShowsWholeSeriesScopeBeforePicking() {
        val picked = mutableListOf<String>()
        compose.setContent {
            BetterTickTheme {
                MoveTaskListSheet(listOf(TaskList("work", "업무")), currentListId = "", onDismiss = {},
                    onPick = { picked += it }, hasSeries = true)
            }
        }
        compose.onNodeWithText("목록 이동 · 반복 전체").assertIsDisplayed()
        compose.runOnIdle { assertTrue(picked.isEmpty()) }
        compose.onNodeWithText("업무").performClick()
        compose.runOnIdle { assertEquals(listOf("work"), picked) }
    }

    @Test fun occurrenceUndoBarKeepsTheScopeAndCallsUndoOnlyOnTap() {
        var calls = 0
        compose.setContent {
            BetterTickTheme {
                com.bettertick.ui.navigation.TaskUndoBar("12월 31일 일정만 이동함") { calls++ }
            }
        }
        compose.onNodeWithText("12월 31일 일정만 이동함").assertIsDisplayed()
        compose.runOnIdle { assertEquals(0, calls) }
        compose.onNodeWithText("실행 취소").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(1, calls) }
    }

    @Test fun quickDatesRespectSavedButtonsAndClearOnlyTheSchedule() {
        val prefs = compose.activity.getSharedPreferences(QUICK_DATE_PREFS, 0)
        val previous = prefs.getString("slot_0_action", null)
        val day = LocalDate.of(2027, 1, 14)
        val start = day.atTime(15, 30).atZone(ZoneId.systemDefault()).toInstant()
        val task = Task("walk", title = "산책", dueDate = com.google.firebase.Timestamp(java.util.Date.from(start)),
            reminders = listOf(30), notes = "한강 공원")
        var changed: Task? = null
        val skin = ThemeState.styleSkin
        val dark = ThemeState.darkTheme
        val follow = ThemeState.followSystemDark
        val theme = ThemeState.themeName
        val accent = ThemeState.colorThemeAccent
        try {
            prefs.saveDateSlot(0, DateAction.TODAY)
            compose.runOnUiThread {
                ThemeState.updateFollowSystemDark(false)
                ThemeState.applyTheme(ThemeState.DARK_THEME_NAME, TickBlue, true)
                ThemeState.applyStyleSkin(StyleSkin.PEACH)
            }
            compose.setContent {
                BetterTickTheme {
                    RescheduleQuickPickSheet(task, day, {}, { changed = it }, { _, _ -> fail() }, { _, _, _ -> fail() })
                }
            }
            compose.onNodeWithText("하루만 건너뛰기").assertDoesNotExist()
            compose.onNodeWithText("날짜 선택").assertIsDisplayed()
            capture("swdate_dark")
            compose.onNodeWithContentDescription("빠른 날짜 설정").performClick()
            compose.onNodeWithText("오늘").performClick()
            compose.onNodeWithText("1주 뒤").performScrollTo().performClick()
            compose.onNodeWithContentDescription("닫기").performClick()
            compose.onNodeWithText("1주 뒤").performClick()
            compose.runOnIdle {
                assertEquals(DateAction.WEEK_1, prefs.dateSlot(0))
                assertEquals(day.plusWeeks(1), changed!!.quickDay(null, day))
                ThemeState.applyTheme("진주색", TickBlue, false)
                ThemeState.applyStyleSkin(StyleSkin.SAGE)
            }
            compose.onNodeWithText("날짜 지우기").assertExists()
            compose.waitForIdle()
            capture("swdate_light")
            compose.onNodeWithText("날짜 지우기").performScrollTo().performClick()
            compose.runOnIdle {
                assertEquals(task.copy(dueDate = null, reminders = emptyList()), changed)
                assertSame(task, changed!!.editorOriginal)
            }
        } finally {
            prefs.edit().putString("slot_0_action", previous).apply()
            compose.runOnUiThread {
                ThemeState.applyTheme(theme, accent, dark)
                ThemeState.applyStyleSkin(skin)
                ThemeState.updateFollowSystemDark(follow)
            }
        }
    }

    @Test fun deletingOneOccurrenceNeverDeletesTheSeries() {
        val day = LocalDate.of(2027, 1, 1)
        val start = day.minusDays(12).atStartOfDay(ZoneId.systemDefault()).toInstant()
        val task = Task("recur", title = "주간 정리", dueDate = com.google.firebase.Timestamp(java.util.Date.from(start)),
            repeatRule = "DAILY")
        val skips = mutableListOf<Pair<String, LocalDate>>()
        val deletes = mutableListOf<String>()
        val show = mutableStateOf(true)
        val date = mutableStateOf(day)
        compose.setContent {
            BetterTickTheme {
                if (show.value) RecurringDeleteDialog(
                    task, date.value, onDismiss = { show.value = false },
                    onSkip = { t, d -> skips.add(t.id to d) }, onDelete = { deletes.add(it.id) })
            }
        }
        val skin = ThemeState.styleSkin
        val dark = ThemeState.darkTheme
        val follow = ThemeState.followSystemDark
        val theme = ThemeState.themeName
        val accent = ThemeState.colorThemeAccent
        try {
            compose.runOnUiThread {
                ThemeState.updateFollowSystemDark(false)
                ThemeState.applyTheme(ThemeState.DARK_THEME_NAME, TickBlue, true)
                ThemeState.applyStyleSkin(StyleSkin.PEACH)
            }
            compose.onNodeWithText("2027년 1월 1일", substring = true).assertIsDisplayed()
            capture("repeat_dark")
            compose.onNodeWithText("하루만 건너뛰기").performScrollTo().assertIsDisplayed().performClick()
            compose.runOnIdle {
                assertEquals(emptyList<String>(), deletes)
                assertEquals(listOf(task.id to day), skips)
                assertFalse(show.value)
                ThemeState.applyTheme("진주색", TickBlue, false)
                ThemeState.applyStyleSkin(StyleSkin.SAGE)
                show.value = true
            }
            compose.onNodeWithText("반복 전체 삭제").performScrollTo().performClick()
            compose.onNodeWithText("전체 삭제").performScrollTo().assertIsDisplayed()
            capture("repeat_light")
            compose.onNodeWithText("취소").performClick()
            compose.runOnIdle {
                assertTrue(deletes.isEmpty())
                assertFalse(show.value)
                date.value = day.minusYears(1)
                show.value = true
            }
            compose.onNodeWithText("하루만 건너뛰기").assertDoesNotExist()
            compose.onNodeWithText("반복 전체 삭제").performScrollTo().performClick()
            compose.runOnIdle { assertTrue(deletes.isEmpty()) }
            compose.onNodeWithText("전체 삭제").performScrollTo().performClick()
            compose.runOnIdle {
                assertEquals(listOf(task.id), deletes)
                assertEquals(listOf(task.id to day), skips)
                assertFalse(show.value)
            }
        } finally {
            compose.runOnUiThread {
                ThemeState.applyTheme(theme, accent, dark)
                ThemeState.applyStyleSkin(skin)
                ThemeState.updateFollowSystemDark(follow)
            }
        }
    }

    @Test fun skippingAnOccurrencePreservesOtherDaysInTheOfflineCache() {
        val day = LocalDate.of(2027, 1, 1)
        val start = day.minusDays(5).atStartOfDay(ZoneId.systemDefault()).toInstant()
        val task = Task("series", title = "주간 정리", dueDate = com.google.firebase.Timestamp(java.util.Date.from(start)),
            repeatRule = "DAILY", completedDates = listOf("2026-12-28"))
        val options = FirebaseOptions.Builder().setProjectId("demo-repeat-offline")
            .setApplicationId("1:123456789:android:1234567890abcdef").setApiKey("demo-only").build()
        val app = FirebaseApp.initializeApp(compose.activity.applicationContext, options, "repeat-test")
        val db = FirebaseFirestore.getInstance(app)
        try {
            db.useEmulator("127.0.0.1", 8080)
            runBlocking {
                withTimeout(15_000) {
                    db.disableNetwork().await()
                    val doc = db.collection("tasks").document(task.id)
                    doc.putOverlayTask(task.copy(exceptions = listOf("2026-12-30")))
                    assertFalse(doc.skipScheduledDay(task.copy(repeatRule = null), day))
                    assertFalse(doc.skipScheduledDay(task, day.minusYears(1)))
                    assertTrue(doc.skipScheduledDay(task, day))
                    assertTrue(doc.skipScheduledDay(task, day)) // A second swipe on a stale snapshot.
                    val local = doc.get(Source.CACHE).await()
                    assertEquals(listOf("2026-12-30", "2027-01-01"), local.get("exceptions"))
                    assertEquals(task.completedDates, local.get("completedDates"))
                    assertEquals(task.dueDate, local.getTimestamp("dueDate"))
                    assertEquals(task.repeatRule, local.getString("repeatRule"))

                    val from = day.plusDays(1)
                    val to = day.plusWeeks(1)
                    val parent = task.copy(id = "shift", completedDates = listOf(from.toString()),
                        leaves = mapOf(from.toString() to "연가", day.toString() to "병가"),
                        dayNotes = mapOf(from.toString() to "이날 메모", day.toString() to "다른 날"))
                    val child = task.copy(id = "break", parentId = parent.id, title = "쉬는 시간")
                    val tasks = doc.parent
                    // A pre-existing child exception must not be part of the new undo ticket.
                    val tree = db.collection("skip-tree")
                    val childAlreadySkipped = child.copy(exceptions = listOf(from.toString()))
                    val freshChild = child.copy(id = "fresh-child")
                    tree.document(parent.id).putOverlayTask(parent)
                    tree.document(child.id).putOverlayTask(childAlreadySkipped)
                    tree.document(freshChild.id).putOverlayTask(freshChild)
                    val skip = requireNotNull(tree.skipScheduledTree(parent, from) {
                        if (it == parent.id) listOf(childAlreadySkipped, freshChild) else emptyList()
                    })
                    assertEquals(listOf(parent.id, freshChild.id), skip.changes.map { it.original.id })
                    assertEquals(listOf(from.toString()),
                        tree.document(freshChild.id).get(Source.CACHE).await().get("exceptions"))
                    tasks.document(parent.id).putOverlayTask(parent)
                    tasks.document(child.id).putOverlayTask(child)
                    assertFalse(tasks.moveScheduledDay(parent, from, from) { emptyList() })
                    assertFalse(tasks.moveScheduledDay(parent.copy(exceptions = listOf(from.toString())), from, to) { emptyList() })
                    assertTrue(tasks.moveScheduledDay(parent, from, to) {
                        if (it == parent.id) listOf(child) else emptyList()
                    })
                    val all = tasks.get(Source.CACHE).await().documents
                    assertEquals(5, all.size)
                    for (id in listOf(parent.id, child.id)) {
                        val source = all.single { it.id == id }
                        assertEquals(listOf(from.toString()), source.get("exceptions"))
                        assertEquals("DAILY", source.getString("repeatRule"))
                    }
                    val copies = all.filter { it.getString("repeatRule") == null }
                    val moved = copies.single { it.getString("parentId") == "" }
                    assertEquals(1, copies.count { it.getString("parentId") == moved.id })
                    assertEquals(to, moved.getTimestamp("dueDate")!!.toDate().toInstant()
                        .atZone(ZoneId.systemDefault()).toLocalDate())
                    assertEquals(mapOf(to.toString() to "연가"), moved.get("leaves"))
                    assertEquals("이날 메모", moved.getString("notes"))
                    assertEquals(true, moved.getBoolean("completed"))
                    assertEquals(emptyList<String>(), moved.get("completedDates"))
                }
            }
        } finally {
            runBlocking { db.terminate().await(); db.clearPersistence().await() }
            app.delete()
        }
    }

    @Test fun occurrenceUndoRestoresExactlyOneDateAndRefusesToDeleteEditedCopy() {
        val args = androidx.test.platform.app.InstrumentationRegistry.getArguments()
        org.junit.Assume.assumeTrue(args.getString("undoFirestore") == "true")
        val date = LocalDate.of(2026, 12, 31)
        val destination = date.plusDays(1)
        val old = date.minusWeeks(1)
        val due = date.minusWeeks(2).atTime(9, 0).atZone(ZoneId.systemDefault()).toInstant()
        val original = Task("shift", title = "주간",
            dueDate = com.google.firebase.Timestamp(java.util.Date.from(due)), repeatRule = "WEEKLY:THURSDAY",
            exceptions = listOf(old.toString()), completedDates = listOf(old.toString()),
            leaves = mapOf(date.toString() to "전반차", old.toString() to "후병가"))
        val options = FirebaseOptions.Builder().setProjectId("demo-daydrift-undo")
            .setApplicationId("1:123456789:android:1234567890abcdef").setApiKey("demo-only").build()
        val app = FirebaseApp.initializeApp(compose.activity.applicationContext, options, "undo-transaction")
        val db = FirebaseFirestore.getInstance(app)
        try {
            db.useEmulator("10.0.2.2", 8181)
            runBlocking {
                withTimeout(30_000) {
                    val tasks = db.collection("undoCases").document().collection("tasks")
                    val source = tasks.document(original.id)
                    source.set(original).await()
                    val child = original.copy(id = "child", title = "준비", parentId = original.id, leaves = emptyMap())
                    val childRef = tasks.document(child.id)
                    childRef.set(child).await()
                    suspend fun children(id: String) = if (id == original.id) listOf(child) else emptyList()
                    val ticket = requireNotNull(tasks.moveScheduledDayWithUndo(original, date, destination, ::children))
                    ticket.saved.await()
                    assertEquals(mapOf(old.toString() to "후병가"), source.get(Source.SERVER).await().get("leaves"))
                    source.update("notes", "옮긴 뒤 원래 반복에 추가한 메모").await()
                    assertTrue(tasks.restoreScheduledOccurrence(ticket))
                    val restored = source.get(Source.SERVER).await()
                    assertEquals(original.leaves, restored.get("leaves"))
                    assertEquals(original.exceptions, restored.get("exceptions"))
                    assertEquals(original.completedDates, restored.get("completedDates"))
                    assertEquals("옮긴 뒤 원래 반복에 추가한 메모", restored.getString("notes"))
                    assertEquals(child.exceptions, childRef.get(Source.SERVER).await().get("exceptions"))
                    assertEquals(2, tasks.get(Source.SERVER).await().size())
                    assertFalse(tasks.restoreScheduledOccurrence(ticket))

                    val skipped = requireNotNull(tasks.skipScheduledTree(original, date, ::children))
                    skipped.saved.await()
                    assertTrue(tasks.restoreScheduledOccurrence(skipped))
                    assertEquals(original.exceptions, source.get(Source.SERVER).await().get("exceptions"))
                    assertEquals(child.exceptions, childRef.get(Source.SERVER).await().get("exceptions"))

                    val edited = requireNotNull(tasks.moveScheduledDayWithUndo(original, date, destination, ::children))
                    edited.saved.await()
                    val copyId = requireNotNull(edited.changes.first().copy).id
                    val copy = tasks.document(copyId)
                    copy.update("notes", "다른 기기에서 편집").await()
                    assertFalse(tasks.restoreScheduledOccurrence(edited))
                    assertEquals("다른 기기에서 편집", copy.get(Source.SERVER).await().getString("notes"))
                    assertTrue(date.toString() in (source.get(Source.SERVER).await().get("exceptions") as List<*>))
                }
            }
        } finally {
            runBlocking { db.terminate().await(); db.clearPersistence().await() }
            app.delete()
        }
    }

    @Test fun staleLeaveEditorSavesOnlyChangedDaysAndPreservesOtherDeviceEdits() {
        val args = androidx.test.platform.app.InstrumentationRegistry.getArguments()
        org.junit.Assume.assumeTrue(args.getString("undoFirestore") == "true")
        val options = FirebaseOptions.Builder().setProjectId("demo-daydrift-undo")
            .setApplicationId("1:123456789:android:1234567890abcdef").setApiKey("demo-only").build()
        val app = FirebaseApp.initializeApp(compose.activity.applicationContext, options, "leave-editor-test")
        val db = FirebaseFirestore.getInstance(app)
        try {
            db.useEmulator("10.0.2.2", 8181)
            runBlocking {
                withTimeout(30_000) {
                    val doc = db.collection("undoCases").document().collection("tasks").document("shift")
                    val original = mapOf(
                        "2026-12-31" to "전반차", "2027-01-01" to "병가",
                        "2027-01-02" to "후병가", "2027-01-03" to "특휴",
                        "2027-02-29" to "기존 값", "import.note" to "보존"
                    )
                    // Another device changed one day, deleted another, and added an unfamiliar leave type.
                    val latest = original - "2027-01-03" + mapOf("2027-01-02" to "지휴", "2027-01-04" to "기타")
                    doc.set(mapOf("leaves" to latest)).await()
                    val edited = original - "2027-01-01" - "2027-02-29" - "import.note" +
                        mapOf("2026-12-31" to "후반차", "2027-01-05" to "", "2027-01-06" to "전병가")
                    val patch = com.bettertick.data.repository.editorLeaveFields(original, edited)
                    assertEquals(setOf("leaves.2026-12-31", "leaves.2027-01-01", "leaves.2027-01-05", "leaves.2027-01-06"), patch.keys)
                    doc.update(patch).await()
                    val expected = latest - "2027-01-01" +
                        mapOf("2026-12-31" to "후반차", "2027-01-05" to "", "2027-01-06" to "전병가")
                    assertEquals(expected, doc.get(Source.SERVER).await().get("leaves"))

                    // Use the same transaction paths as the dashboard against the disposable emulator.
                    val day = LocalDate.of(2035, 2, 5)
                    val key = day.toString()
                    val other = day.plusDays(1).toString()
                    val draft = dashboardShiftDraft(null, day, "주", "후병가")
                    doc.parent.registerDashboardShift(draft, day)
                    val once = doc.parent.document("shift-$day")
                    assertEquals("주간", once.get(Source.SERVER).await().getString("title"))
                    assertTrue(runCatching { doc.parent.registerDashboardShift(draft.copy(title = "야간"), day) }.isFailure)
                    assertEquals("주간", once.get(Source.SERVER).await().getString("title"))
                    val series = draft.copy(id = "rotation", repeatRule = "DAILY")
                    val work = doc.parent.document(series.id)
                    work.set(series.copy(notes = "keep", leaves = series.leaves + (other to "지휴"))).await()
                    val edit = dashboardShiftDraft(series, day, "야", "전반차")
                    work.patchDashboardShift(series, edit, day)
                    assertTrue(runCatching {
                        work.patchDashboardShift(series, dashboardShiftDraft(series, day, "비", null), day)
                    }.isFailure)
                    val after = work.get(Source.SERVER).await()
                    assertEquals("야", after.getString("dayShifts.$key"))
                    assertEquals("전반차", after.getString("leaves.$key"))
                    work.update(dashboardSkipFields(edit, day)).await()
                    val skipped = work.get(Source.SERVER).await()
                    assertEquals(listOf(key), skipped.get("exceptions"))
                    assertEquals(mapOf(other to "지휴"), skipped.get("leaves"))
                    assertEquals("keep", skipped.getString("notes"))

                    val roster = db.collection("undoCases").document().collection("tasks")
                    val manual = draft.copy(id = "manual", notes = "manual")
                    roster.document(manual.id).set(manual).await()
                    val workplaces = listOf(com.bettertick.ui.screens.tasks.Workplace("demo", "연습 근무지", day))
                    val end = day.plusDays(8)
                    val plan = planDashboardPeriod(workplaces, listOf(manual), day, listOf("주", "야", "비", "휴"), end)
                        as com.bettertick.ui.screens.more.WorkplaceRotationPlan.Ready
                    assertTrue(runCatching { roster.putWorkplaceShifts(plan.tasks + manual) }.isFailure)
                    assertEquals(1, roster.get(Source.SERVER).await().size())
                    roster.putWorkplaceShifts(plan.tasks)
                    val documents = roster.get(Source.SERVER).await().documents
                    val saved = documents.map { it.toObject(Task::class.java)!! }
                    assertEquals(5, saved.size)
                    assertEquals("manual", saved.single { it.occursOn(day) }.notes)
                    assertEquals("후병가", saved.single { it.occursOn(day) }.leaves[key])
                    assertEquals("주간", saved.single { it.occursOn(end) }.title)
                    assertTrue(saved.none { it.occursOn(end.plusDays(1)) })
                }
            }
        } finally {
            runBlocking { db.terminate().await(); db.clearPersistence().await() }
            app.delete()
        }
    }

    @Test fun movingOneShiftTransfersHalfDayLeaveWithoutDoubleChargingEitherYear() {
        val date = LocalDate.of(2026, 12, 31)
        val nextYear = date.plusDays(1)
        val priorShift = date.minusWeeks(1)
        val context = compose.activity.applicationContext
        val prefs = com.bettertick.ui.screens.tasks.LeavePrefs
        prefs.init(context)
        val originalWorkplace = prefs.editingId
        val workplace = prefs.addWorkplace("휴가 이동 테스트", date.withDayOfYear(1), null)
        val options = FirebaseOptions.Builder().setProjectId("demo-leave-move")
            .setApplicationId("1:123456789:android:1234567890abcdef").setApiKey("demo-only").build()
        val app = FirebaseApp.initializeApp(context, options, "leave-move-test")
        val db = FirebaseFirestore.getInstance(app)
        try {
            prefs.selectEditing(workplace.id)
            prefs.updateQuota("연차", 10)
            prefs.updateCarry("연차", date, true)
            db.useEmulator("127.0.0.1", 8080)
            runBlocking {
                withTimeout(15_000) {
                    db.disableNetwork().await()
                    val due = priorShift.atTime(9, 0).atZone(ZoneId.systemDefault()).toInstant()
                    val root = Task("shift", title = "주간",
                        dueDate = com.google.firebase.Timestamp(java.util.Date.from(due)),
                        repeatRule = "WEEKLY:THURSDAY", durationMinutes = 480,
                        leaves = mapOf(priorShift.toString() to "후병가", date.toString() to "전반차"))
                    for ((suffix, destination) in listOf(
                        "same-year" to date.minusDays(1), "new-year" to nextYear
                    )) {
                        val tasks = db.collection("tasks-$suffix")
                        val source = tasks.document(root.id)
                        source.putOverlayTask(root)
                        val before = prefs.countUsage(listOf(root))
                        assertEquals(0.5, prefs.used("연차", date, before), 0.0)
                        assertEquals(0.0, prefs.used("연차", nextYear, before), 0.0)
                        assertEquals(9.5, prefs.carriedIn("연차", nextYear, before), 0.0)

                        assertTrue(tasks.moveScheduledDay(root, date, destination) { emptyList() })
                        val saved = tasks.get(Source.CACHE).await().toObjects(Task::class.java)
                        assertEquals(2, saved.size)
                        val original = saved.single { it.id == root.id }
                        val copy = saved.single { it.id != root.id }
                        val after = prefs.countUsage(saved)
                        val acrossYears = destination == nextYear
                        assertEquals(if (acrossYears) 0.0 else 0.5, prefs.used("연차", date, after), 0.0)
                        assertEquals(if (acrossYears) 0.5 else 0.0, prefs.used("연차", nextYear, after), 0.0)
                        assertEquals(if (acrossYears) 10.0 else 9.5, prefs.carriedIn("연차", nextYear, after), 0.0)
                        assertEquals(0.5, prefs.used("병가", priorShift, after), 0.0)
                        assertEquals(listOf(date.toString()), original.exceptions)
                        assertEquals(mapOf(priorShift.toString() to "후병가"), original.leaves)
                        assertEquals(mapOf(destination.toString() to "전반차"), copy.leaves)
                        assertFalse(tasks.moveScheduledDay(original, date, destination) { emptyList() })
                    }
                }
            }
        } finally {
            prefs.deleteWorkplace(workplace.id)
            prefs.selectEditing(originalWorkplace)
            runBlocking { db.terminate().await(); db.clearPersistence().await() }
            app.delete()
        }
    }

    @Test fun calendarQuickAddIgnoresThePreviousBoardAndRespectsTheSelectedDay() {
        val board = TaskList("work", "업무", viewType = "kanban", kanbanColumns = listOf("검토"))
        val filter = TaskFilter.ByList(board.id, board.name)
        val day = LocalDate.of(2027, 1, 15)
        val calendar = quickAddContext(BottomNavItem.Calendar.route, filter, listOf(board), "검토",
            day, DefaultDueDate.NONE)
        assertEquals(day, calendar.date)
        assertEquals("", calendar.listId)
        assertEquals("", calendar.column)
        val fromBoard = quickAddContext(BottomNavItem.Tasks.route, filter, listOf(board), "검토",
            day, DefaultDueDate.TODAY)
        assertNull(fromBoard.date)
        assertEquals("work", fromBoard.listId)
        assertEquals("검토", fromBoard.column)
        val task = com.bettertick.ui.screens.tasks.QuickAddDraft("확인", date = null)
        assertEquals("검토", task.toTask(emptyList(), "work", "검토").kanbanColumn)
        assertEquals("", task.copy(listId = "home").toTask(emptyList(), "work", "검토").kanbanColumn)
        assertEquals("", task.copy(listId = "").toTask(emptyList(), "work", "검토").kanbanColumn)
        val today = day.minusDays(3)
        assertEquals(today, quickAddContext(BottomNavItem.Calendar.route, filter, listOf(board),
            "검토", null, DefaultDueDate.TOMORROW, today).date)
        assertEquals(today.plusDays(1), quickAddContext(BottomNavItem.Tasks.route, TaskFilter.Today,
            listOf(board), "검토", null, DefaultDueDate.TOMORROW, today).date)
    }

    @Test fun cardsMovedFromAnotherBoardRemainVisibleUnderUnassigned() {
        val board = TaskList("home", "집", viewType = "kanban", kanbanColumns = listOf("할 것"))
        val cards = listOf(
            Task(id = "1", title = "창문 청소", listId = board.id, kanbanColumn = "검토"),
            Task(id = "2", title = "장보기", listId = board.id),
            Task(id = "3", title = "빨래", listId = board.id, kanbanColumn = "할 것")
        )
        val column = mutableStateOf("검토")
        compose.setContent {
            BetterTickTheme {
                Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                    KanbanView(board, cards, { board.name }, column.value, { column.value = it }, {}, {}, {})
                }
            }
        }
        compose.onNodeWithText("창문 청소").assertIsDisplayed()
        compose.onNodeWithText("장보기").assertIsDisplayed()
        compose.onNodeWithText("빨래").assertDoesNotExist()
        compose.onNodeWithText("할 것").performClick()
        compose.onNodeWithText("빨래").assertIsDisplayed()
        compose.onNodeWithText("창문 청소").assertDoesNotExist()
        compose.onNodeWithText("미분류").performClick()
        compose.onNodeWithText("창문 청소").assertIsDisplayed()
        assertEquals("검토", cards.first().kanbanColumn)
    }

    @OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
    @Test fun quickAddMemoSharesFormattingWithDetailsAndSavesStyledBlocks() {
        observeKeyboardWindows()
        val draft = QuickAddEditorState(null, 60)
        val date = LocalDate.of(2026, 12, 27)
        val sent = mutableListOf<com.bettertick.ui.screens.tasks.QuickAddDraft>()
        compose.setContent {
            BetterTickTheme {
                com.bettertick.ui.navigation.QuickAddDialog(onDismiss = {}) {
                    TaskInputSheet(initialDate = date, editorState = draft, onAddTask = { sent += it }, onDismiss = {})
                }
            }
        }
        fun tool(label: String) = compose.onNode(SemanticsMatcher("toolbar action $label") {
            it.config.getOrNull(SemanticsActions.OnClick)?.label == label
        })
        val title = compose.onNode(hasImeAction(androidx.compose.ui.text.input.ImeAction.Done))
        val bar = compose.onNodeWithTag("block-keyboard-bar")
        bar.assertDoesNotExist()
        title.performTextInput("독서 모임")
        compose.onNodeWithText("메모 추가").performClick()
        val id = compose.runOnIdle { draft.noteBlocks.single().id }
        val body = compose.onNodeWithTag("note-block-$id")
        val density = compose.activity.resources.displayMetrics.density
        val deadline = System.currentTimeMillis() + 20_000
        while (imeBounds() == null && System.currentTimeMillis() < deadline) {
            body.performTouchInput { click() }
            runCatching { compose.waitUntil(4_000) { imeBounds() != null } }
        }
        body.assertIsFocused().performTextInput("준비물")
        compose.waitUntil(10_000) {
            val ime = imeBounds() ?: return@waitUntil false
            val bounds = bar.fetchSemanticsNode().boundsInRoot
            abs(ime.top - (appBounds().top + bounds.bottom)) <= 3f * density
        }
        assertEditorWithinWindow()
        compose.onNodeWithContentDescription("날짜").assertIsDisplayed()
        compose.onNodeWithContentDescription("추가").assertIsDisplayed()
        capture("quick_note_keyboard")
        // The invisible first character supports Backspace between blocks.
        body.performTextInputSelection(androidx.compose.ui.text.TextRange(1, 4))
        tool("굵게").performClick()
        compose.runOnIdle { assertEquals("**준비물**", draft.noteBlocks.single().text) }
        tool("실행 취소").performScrollTo().performClick()
        compose.runOnIdle { assertEquals("준비물", draft.noteBlocks.single().text) }
        tool("다시 실행").performScrollTo().performClick()
        compose.runOnIdle { assertEquals("**준비물**", draft.noteBlocks.single().text) }
        tool("블록 추가").performScrollTo().performClick()
        // Accessibility can report the IME hidden before Compose lays out its replacement.
        val basicBlocks = compose.onNodeWithText("기본 블록")
        compose.waitUntil(10_000) {
            imeBounds() == null && runCatching { basicBlocks.assertIsDisplayed() }.isSuccess
        }
        basicBlocks.assertIsDisplayed()
        compose.onNodeWithText("페이지").assertDoesNotExist()
        tool("블록 종류 바꾸기").performClick()
        compose.onNodeWithText("제목1").performClick()
        compose.waitUntil(10_000) {
            imeBounds() != null && compose.onAllNodesWithTag("block-picker-panel").fetchSemanticsNodes().isEmpty()
        }
        tool("키보드 닫기").performClick()
        compose.waitUntil(10_000) { imeBounds() == null }
        bar.assertDoesNotExist()
        compose.waitForIdle()
        assertEditorWithinWindow()
        compose.onNodeWithContentDescription("추가").assertIsDisplayed()
        body.performClick()
        bar.assertIsDisplayed()
        title.performClick()
        bar.assertDoesNotExist()
        compose.onNodeWithContentDescription("추가").performClick()
        compose.runOnIdle {
            val saved = sent.single()
            assertEquals("독서 모임", saved.title)
            assertEquals(date, saved.date)
            assertEquals("# **준비물**", saved.notes)
            assertEquals("**준비물**", saved.memos.single().text)
        }
    }

    @Test fun quickAddKeepsSendAndDateVisibleWithTimeAndList() {
        val editorWidth = mutableStateOf(320.dp)
        var draftClicks = 0
        val date = LocalDate.of(LocalDate.now().year + 1, 12, 24)
        val time = java.time.LocalTime.of(16, 45)
        val submissions = mutableListOf<com.bettertick.ui.screens.tasks.QuickAddDraft>()
        val list = TaskList("home", "장보기")
        observeKeyboardWindows()
        val skin = ThemeState.styleSkin
        val dark = ThemeState.darkTheme
        val follow = ThemeState.followSystemDark
        val theme = ThemeState.themeName
        val accent = ThemeState.colorThemeAccent
        try {
            compose.runOnUiThread {
                ThemeState.updateFollowSystemDark(false)
                ThemeState.applyTheme(ThemeState.DARK_THEME_NAME, TickBlue, true)
                ThemeState.applyStyleSkin(StyleSkin.PEACH)
            }
            compose.setContent {
                BetterTickTheme {
                    com.bettertick.ui.navigation.QuickAddDialog(onDismiss = {}) {
                        Box(Modifier.widthIn(max = editorWidth.value).fillMaxWidth()) {
                            TaskInputSheet(initialDate = date, initialTime = time, lists = listOf(list),
                                onOpenDrafts = { draftClicks++ },
                                onAddTask = { submissions += it }, onDismiss = {})
                        }
                    }
                }
            }
            val title = compose.onNode(hasImeAction(androidx.compose.ui.text.input.ImeAction.Done))
            val deadline = System.currentTimeMillis() + 20_000
            while (imeBounds() == null && System.currentTimeMillis() < deadline) {
                title.performTouchInput { click() }
                runCatching { compose.waitUntil(4_000) { imeBounds() != null } }
            }
            assertNotNull(imeBounds())
            title.performTextInput("우유 사기 ^장보기")
            val send = compose.onNodeWithContentDescription("추가")
            compose.waitUntil(5_000) {
                val keyboard = imeBounds() ?: return@waitUntil false
                val bounds = send.fetchSemanticsNode().boundsInWindow
                bounds.height > 0f && bounds.bottom <= keyboard.top + 2
            }
            compose.waitForIdle()
            compose.onNodeWithText("메모 추가").assertIsDisplayed()
            capture("quick_compact")
            compose.onNodeWithTag("quick-drafts").assertIsDisplayed().assertWidthIsAtLeast(48.dp)
            compose.onNodeWithContentDescription("목록, 장보기").assertIsDisplayed()
            compose.onNodeWithText("${date.year}/12/24 16:45").assertIsDisplayed()
            compose.onNodeWithContentDescription("더보기").assertIsDisplayed()
            send.assertIsDisplayed().assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp).performTouchInput { click() }
            compose.runOnIdle {
                val draft = submissions.single()
                assertEquals(date, draft.date)
                assertEquals(time, draft.time)
                assertEquals("home", draft.listId)
                assertEquals("우유 사기", draft.title)
                editorWidth.value = 280.dp
                ThemeState.applyTheme("진주색", TickBlue, false)
                ThemeState.applyStyleSkin(StyleSkin.SAGE)
            }
            title.performTextReplacement("도서관")
            compose.onNodeWithTag("quick-drafts").assertIsDisplayed().assertWidthIsAtLeast(48.dp).performClick()
            compose.runOnIdle { assertEquals(1, draftClicks) }
            compose.onNodeWithContentDescription("목록").assertIsDisplayed()
            compose.onNodeWithContentDescription("추가").assertWidthIsAtLeast(48.dp)
            compose.waitForIdle()
            capture("quick_light")
            compose.onNodeWithContentDescription("더보기").performClick()
            compose.onNodeWithText("날짜 지우기").performClick()
            send.assertIsDisplayed().assertWidthIsAtLeast(48.dp).performClick()
            compose.runOnIdle {
                assertEquals(2, submissions.size)
                assertNull(submissions.last().date)
                assertNull(submissions.last().time)
            }
        } finally {
            compose.runOnUiThread {
                ThemeState.applyTheme(theme, accent, dark)
                ThemeState.applyStyleSkin(skin)
                ThemeState.updateFollowSystemDark(follow)
            }
        }
    }

    @Test fun widgetQuickAddKeepsTheVisibleDayThroughImeAndSend() {
        val context = compose.activity
        val day = LocalDate.now().plusDays(1)
        val first = com.bettertick.QuickAddActivity.widgetIntent(context, day, 12)
        val second = com.bettertick.QuickAddActivity.widgetIntent(context, day.plusDays(1), 12)
        val otherWidget = com.bettertick.QuickAddActivity.widgetIntent(context, day, 13)
        assertFalse(first.filterEquals(second))
        assertFalse(first.filterEquals(otherWidget))
        val initial = com.bettertick.QuickAddActivity.initialTaskDay(first)
        assertEquals(day, initial)
        val fallback = android.content.Intent()
        assertEquals(day, com.bettertick.QuickAddActivity.initialTaskDay(fallback, day))
        fallback.data = android.net.Uri.parse("bettertick://widget/quick-add/bad-date")
        assertEquals(day, com.bettertick.QuickAddActivity.initialTaskDay(fallback, day))

        val submissions = mutableListOf<com.bettertick.ui.screens.tasks.QuickAddDraft>()
        compose.setContent {
            BetterTickTheme {
                TaskInputSheet(initialDate = initial, onAddTask = { submissions += it }, onDismiss = {})
            }
        }
        compose.onNodeWithText("내일").assertExists()
        val title = compose.onNode(hasImeAction(androidx.compose.ui.text.input.ImeAction.Done))
        title.performTextInput("산책")
        title.performImeAction()
        title.performTextReplacement("도서관 15:00")
        compose.onNodeWithContentDescription("추가").performClick()
        compose.runOnIdle {
            assertEquals(listOf("산책", "도서관"), submissions.map { it.title })
            assertEquals(listOf(day, day), submissions.map { it.date })
            assertEquals(java.time.LocalTime.of(15, 0), submissions.last().time)
        }

        // A named, offline demo instance keeps the fixture away from the user's project.
        val options = FirebaseOptions.Builder().setProjectId("demo-widget-offline")
            .setApplicationId("1:123456789:android:1234567890abcdef").setApiKey("demo-only").build()
        val app = FirebaseApp.initializeApp(context.applicationContext, options, "widget-test")
        val db = FirebaseFirestore.getInstance(app)
        try {
            db.useEmulator("127.0.0.1", 8080)
            runBlocking {
                withTimeout(15_000) {
                    db.disableNetwork().await()
                    val tasks = db.collection("tasks")
                    val doc = tasks.document("quick-add")
                    val task = submissions.last().toTask(emptyList())
                    doc.putOverlayTask(task)
                    doc.putOverlayTask(task)
                    val local = tasks.get(Source.CACHE).await().documents.single()
                    assertEquals("도서관", local.getString("title"))
                    assertEquals(day, local.getTimestamp("dueDate")!!.toDate().toInstant()
                        .atZone(ZoneId.systemDefault()).toLocalDate())
                    assertTrue(local.metadata.hasPendingWrites())
                }
            }
        } finally {
            runBlocking { db.terminate().await(); db.clearPersistence().await() }
            app.delete()
        }
    }

    @Test fun shiftLeavePickerChangesOnlyTheDisplayedOccurrenceWhenClosingDetails() {
        val key = seriesDay.toString()
        val original = Task(
            "shift", title = "주간", repeatRule = "DAILY",
            dueDate = Timestamp(Date.from(seriesStart.atStartOfDay(ZoneId.systemDefault()).toInstant())),
            dayShifts = mapOf(key to "야"),
            leaves = mapOf(seriesStart.toString() to "연차", key to "전병가", seriesDay.plusDays(1).toString() to "후병가")
        )
        val open = mutableStateOf(true)
        compose.setContent {
            BetterTickTheme {
                if (open.value) TaskDetailSheet(original, "근무", { open.value = false }, { saved = it }, {},
                    occurrenceDate = seriesDay)
            }
        }
        val picker = compose.onNodeWithTag("shift-leave-picker")
        picker.assertTextContains("전병가").performClick()
        compose.onNodeWithText("2027년 1월 14일 휴가").assertIsDisplayed()
        compose.onNodeWithTag("shift-leave-전병가").assertIsSelected()
        compose.onNodeWithTag("shift-leave-clear").performScrollTo().performClick()
        picker.assertTextContains("휴가").performClick()
        compose.onNodeWithTag("shift-leave-clear").assertDoesNotExist()
        compose.onNodeWithTag("shift-leave-후반차").performScrollTo().assertIsDisplayed().performClick()
        picker.assertTextContains("후반차")
        closeSeries()
        val edited = requireNotNull(saved)
        assertEquals(original.leaves + (key to "후반차"), edited.leaves)
        assertEquals(original.dayShifts, edited.dayShifts)
        assertEquals(original.dueDate, edited.dueDate)
        assertEquals(original, edited.editorOriginal)
    }

    @Test fun shiftChipsStayOnTheRightDayInBothWidgetSizesAndTheWeeklyCalendar() {
        val activity = compose.activity
        val oldWeekly = CalendarPrefs.showWeeklyRotation
        val oldReminder = CalendarPrefs.showReminderRotation
        val density = activity.resources.displayMetrics.density
        val cache = com.bettertick.widget.WidgetServiceLocator
        val oldTasks = cache.tasksCache.value
        val oldLists = cache.listsCache.value
        // A synthetic week spanning two years. Monday has a one-day override, and the
        // first day has more tasks than the weekly widget can display.
        val monday = LocalDate.of(2026, 12, 28)
        val week = com.bettertick.widget.util.WidgetDateUtils.weekDates(monday)
        val expected = listOf("주", "야", "비", "휴", "주", "야", "비")
        fun task(id: String, title: String, day: LocalDate) = Task(
            id = id, title = title, listId = "test-work",
            dueDate = Timestamp(Date.from(day.atStartOfDay(ZoneId.systemDefault()).toInstant()))
        )
        val plain = listOf("독서", "산책", "운동").mapIndexed { i, title -> task("plain-$i", title, week.first()) }
        val shifts = week.mapIndexed { i, day ->
            val title = com.bettertick.data.model.shiftKindName(expected[i])
            if (day == monday) task("shift-$i", "주간", day).copy(dayShifts = mapOf(day.toString() to "야"))
            else task("shift-$i", title, day)
        }
        try {
            compose.runOnUiThread {
                CalendarPrefs.updateShowWeeklyRotation(true)
                CalendarPrefs.updateShowReminderRotation(true)
            }
            cache.publishLists(listOf(TaskList("test-work", "근무")))
            cache.publishTasks(plain + shifts)
            data class Sample(val width: Int, val height: Int, val weekly: Boolean = false, val menu: Boolean = false)
            val sizes = listOf(Sample(360, 300), Sample(250, 110), Sample(360, 190, weekly = true))
            fun render(samples: List<Sample>) = runBlocking {
                withTimeout(30_000) {
                    samples.map { (width, height, weekly, menu) ->
                        val widget = if (weekly) WeeklyCalendarWidget() else ReminderWidget()
                        val prefs = androidx.datastore.preferences.core.mutablePreferencesOf()
                        ReminderWidget.selectDate(prefs, monday.toString())
                        prefs[ReminderWidget.MENU_OPEN_KEY] = menu
                        prefs[WeeklyCalendarWidget.ANCHOR_DATE_KEY] = monday.toString()
                        widget.compose(activity.applicationContext, size = DpSize(width.dp, height.dp), state = prefs)
                    }
                }
            }
            fun show(samples: List<Sample>, views: List<android.widget.RemoteViews>) = compose.runOnUiThread {
                val column = android.widget.LinearLayout(activity).apply {
                    orientation = android.widget.LinearLayout.VERTICAL
                    gravity = android.view.Gravity.CENTER
                    setBackgroundColor(0xFFD8DDE8.toInt())
                }
                activity.setContentView(column)
                views.mapIndexed { index, remote ->
                    val host = android.appwidget.AppWidgetHostView(activity)
                    val (w, h) = samples[index]
                    column.addView(host, android.widget.LinearLayout.LayoutParams(
                        (w * density).toInt(), (h * density).toInt()
                    ).apply { bottomMargin = (12 * density).toInt() })
                    host.addView(remote.apply(activity, host))
                    host
                }
            }
            fun assertFits(view: View, label: String) {
                val visible = Rect()
                assertTrue("$label clipped", view.getGlobalVisibleRect(visible) &&
                    visible.width() >= view.width - 1 && visible.height() >= view.height - 1)
                if (view is android.widget.TextView) {
                    assertTrue("$label truncated", view.lineCount == 1 && view.layout?.getEllipsisCount(0) == 0 &&
                        visible.height() + 2 >= view.paint.fontMetrics.run { descent - ascent })
                }
            }
            fun assertHeader(host: ViewGroup, sample: Sample) {
                val actions = listOf("이전 주", "다음 주", "할 일 추가",
                    if (sample.weekly) "이번 주로 돌아가기" else "오늘로 이동",
                    if (sample.weekly) "Daydrift 열기" else "위젯 메뉴")
                for (label in actions) {
                    val button = host.descendants.firstOrNull { it.contentDescription?.toString() == label }
                    assertFits(checkNotNull(button) { "Missing $label on $sample" }, label)
                }
                val texts = host.descendants.filterIsInstance<android.widget.TextView>()
                val labels = listOf("오늘", if (sample.weekly) "12월–1월" else "12월") +
                    if (sample.menu) listOf("새로 고침", "설정") else emptyList()
                for (label in labels) {
                    // The long reminder may also have a day summary named 오늘.
                    val matches = texts.filter { it.text.toString() == label }
                    assertFits(if (sample.weekly) matches.single() else matches.first(), label)
                }
            }
            val hosts = show(sizes, render(sizes))
            instrumentation.waitForIdleSync()
            compose.waitUntil(5_000) { compose.runOnUiThread { hosts.all { it.isLaidOut } } }
            capture("widgets_shift_week")
            compose.runOnUiThread {
                hosts.forEachIndexed { index, host ->
                    val labels = host.descendants.filterIsInstance<android.widget.TextView>()
                        .filter { it.text.toString() in expected }
                        .map { text ->
                            val rect = Rect()
                            assertTrue("Clipped shift ${text.text} at ${sizes[index]}",
                                text.getGlobalVisibleRect(rect) && rect.height() > 0 && rect.width() > 0)
                            rect.centerX() to text.text.toString()
                        }.sortedBy { it.first }.toList()
                    assertEquals("Sunday through Saturday at ${sizes[index]}", expected, labels.map { it.second })
                    assertHeader(host, sizes[index])
                }
            }
            compose.runOnUiThread {
                CalendarPrefs.updateShowWeeklyRotation(false)
                CalendarPrefs.updateShowReminderRotation(false)
            }
            val hidden = render(sizes)
            compose.runOnUiThread {
                hosts.forEachIndexed { index, host ->
                    host.removeAllViews()
                    host.addView(hidden[index].apply(activity, host))
                    val labels = host.descendants.filterIsInstance<android.widget.TextView>()
                        .map { it.text.toString() }.toList()
                    assertFalse(labels.any { it in expected || it in listOf("주간", "야간", "비번", "휴무") })
                }
            }
            instrumentation.waitForIdleSync()
            compose.waitUntil(5_000) { compose.runOnUiThread { hosts.all { it.isLaidOut } } }
            capture("widgets_without_rotation")
            val small = listOf(Sample(250, 110, menu = true), Sample(250, 110, weekly = true))
            val compact = show(small, render(small))
            instrumentation.waitForIdleSync()
            compose.waitUntil(5_000) { compose.runOnUiThread { compact.all { it.isLaidOut } } }
            capture("widgets_menu_small")
            compose.runOnUiThread { compact.forEachIndexed { i, host -> assertHeader(host, small[i]) } }
        } finally {
            compose.runOnUiThread {
                CalendarPrefs.updateShowWeeklyRotation(oldWeekly)
                CalendarPrefs.updateShowReminderRotation(oldReminder)
            }
            cache.publishTasks(oldTasks)
            cache.publishLists(oldLists)
        }
    }

    @Test fun homeWidgetsRenderSkinBackgroundAndText() {
        val activity = compose.activity
        val oldSkin = ThemeState.styleSkin
        val oldDark = ThemeState.darkTheme
        val oldFollow = ThemeState.followSystemDark
        val name = ThemeState.themeName
        val accent = ThemeState.colorThemeAccent
        val density = activity.resources.displayMetrics.density
        try {
            for (skin in listOf(StyleSkin.LAVENDER, StyleSkin.PEACH, StyleSkin.SAGE)) {
                compose.runOnUiThread {
                    ThemeState.updateFollowSystemDark(false)
                    ThemeState.applyTheme(name, accent, skin == StyleSkin.SAGE)
                    ThemeState.applyStyleSkin(skin)
                }
                val pal = WidgetPalette.current()
                fun calendar(width: Int, height: Int) = runBlocking {
                    withTimeout(15_000) {
                        ReminderWidget().compose(
                            context = activity.applicationContext,
                            size = DpSize(width.dp, height.dp),
                            state = androidx.datastore.preferences.core.emptyPreferences()
                        )
                    }
                }
                val fullCalendar = calendar(360, 300)
                val smallCalendar = calendar(250, 110)
                val widgets = compose.runOnUiThread {
                    val column = android.widget.LinearLayout(activity).apply {
                        orientation = android.widget.LinearLayout.VERTICAL
                        setBackgroundColor(0xFFECEAF0.toInt())
                        val pad = (16 * density).toInt()
                        setPadding(pad, pad, pad, pad)
                    }
                    fun add(views: android.widget.RemoteViews, height: Int, width: Int? = null): android.view.View {
                        val view = views.apply(activity, column)
                        val params = android.widget.LinearLayout.LayoutParams(
                            width?.let { (it * density).toInt() } ?: -1, (density * height).toInt())
                        params.gravity = android.view.Gravity.CENTER_HORIZONTAL
                        params.bottomMargin = (16 * density).toInt()
                        column.addView(view, params)
                        return view
                    }
                    val reminder = add(fullCalendar, 300)
                    val quick = add(QuickAddWidget.buildViews(activity, 91), 150)
                    val compact = add(smallCalendar, 110, 250)
                    val letter = quick.findViewById<android.view.View>(com.bettertick.R.id.widget_quickadd_letter)
                    assertEquals(android.view.View.VISIBLE, letter.visibility)
                    val title = quick.findViewById<android.widget.TextView>(com.bettertick.R.id.widget_quickadd_title)
                    assertEquals(pal.text.toArgb(), title.currentTextColor)
                    val add = quick.findViewById<android.widget.TextView>(com.bettertick.R.id.btn_add_task)
                    assertEquals(pal.text.toArgb(), add.currentTextColor)
                    if (android.os.Build.VERSION.SDK_INT >= 31) {
                        assertEquals(ThemeState.palette.surfaceVariant.toArgb(), add.backgroundTintList?.defaultColor)
                        val memo = quick.findViewById<android.widget.TextView>(com.bettertick.R.id.btn_add_memo)
                        assertEquals(android.graphics.Color.TRANSPARENT, memo.backgroundTintList?.defaultColor)
                    }
                    activity.setContentView(column)
                    listOf(reminder, quick, compact)
                }
                instrumentation.waitForIdleSync()
                compose.waitUntil(5_000) {
                    val samples = compose.runOnUiThread {
                        widgets.take(2).mapIndexed { index, view ->
                            val location = IntArray(2)
                            view.getLocationOnScreen(location)
                            location[0] + (if (index == 0) view.width / 8 else view.width / 2) to
                                location[1] + view.height * (if (index == 0) 9 else 2) / 10
                        }
                    }
                    val display = instrumentation.uiAutomation.takeScreenshot() ?: return@waitUntil false
                    try {
                        // Empty space below the calendar and beside the quick-add title.
                        samples.all { (x, y) -> display.getPixel(x, y) == pal.background.toArgb() }
                    } finally {
                        display.recycle()
                    }
                }
                compose.runOnUiThread {
                    for (view in listOf(widgets.first(), widgets.last())) {
                        val action = (view as ViewGroup).descendants.filterIsInstance<android.widget.TextView>()
                            .first { it.text.toString().contains("할 일 추가") }
                        val rect = Rect()
                        assertTrue("Add action is visible at height ${view.height}", action.getGlobalVisibleRect(rect))
                        assertTrue("Add action is not clipped", rect.height() >= action.height - 1)
                    }
                }
                capture("widgets_${skin.key}")
            }
        } finally {
            compose.runOnUiThread {
                ThemeState.applyStyleSkin(oldSkin)
                ThemeState.applyTheme(name, accent, oldDark)
                ThemeState.updateFollowSystemDark(oldFollow)
            }
        }
    }

    @Test fun cozyJournalKeepsMoodTextAndDateWhenSaving() {
        val skin = ThemeState.styleSkin
        val dark = ThemeState.darkTheme
        val follow = ThemeState.followSystemDark
        val name = ThemeState.themeName
        val accent = ThemeState.colorThemeAccent
        val day = LocalDate.now().withDayOfMonth(21)
        val entry = DiaryEntry(id = "fixture", dateStr = day.toString(), mood = 3,
            content = "햇살이 예뻐서 천천히 걸었다.\n작은 꽃집에서 튤립 한 송이를 샀다.")
        val entries = listOf(2, 1, 4, 3, 0).mapIndexed { index, mood ->
            entry.copy(id = "fixture-$index", dateStr = day.plusDays(index - 3L).toString(), mood = mood)
        }.associateBy { it.dateStr }
        val selectedDate = mutableStateOf(day)
        fun checkDay(offset: Long, expected: String?) {
            val cell = compose.onNodeWithTag("diary-day-${day.plusDays(offset)}").assertIsDisplayed()
            assertEquals(expected, cell.fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription))
        }
        var result: Triple<String, Int, LocalDate>? = null
        var quickAdd = false
        try {
            compose.runOnUiThread {
                ThemeState.updateFollowSystemDark(false)
                ThemeState.applyTheme(name, accent, false)
                ThemeState.applyStyleSkin(StyleSkin.LAVENDER)
            }
            compose.setContent {
                BetterTickTheme {
                    com.bettertick.ui.screens.diary.DiaryPage(
                        selectedDate.value, entries[selectedDate.value.toString()], entries, null, 0, null,
                        saveDraft = { _, _, _ -> },
                        saveEntry = { text, mood, date -> result = Triple(text, mood, date) },
                        selectDate = { selectedDate.value = it }, deleteDraft = {}, deleteCurrentEntry = {},
                        onQuickAdd = { quickAdd = true }
                    )
                }
            }
            compose.onNodeWithTag("skin-mood-3").assertIsSelected()
            checkDay(-3, "기분 보통")
            checkDay(-2, "기분 속상")
            checkDay(-1, "기분 행복")
            checkDay(0, "기분 좋음")
            checkDay(1, "일기 있음")
            checkDay(2, null)
            compose.onNodeWithTag("diary-writing").assertIsDisplayed()
            compose.onNodeWithContentDescription("할 일 추가").performClick()
            compose.runOnIdle { assertTrue(quickAdd) }
            compose.onNodeWithTag("diary-margin-sticker").assertIsDisplayed()
            captureJournal("journal_lavender", StyleSkin.LAVENDER, dark = false)
            compose.runOnUiThread { ThemeState.applyStyleSkin(StyleSkin.PEACH) }
            captureJournal("journal_peach", StyleSkin.PEACH, dark = false)
            compose.runOnUiThread {
                ThemeState.applyStyleSkin(StyleSkin.SAGE)
                ThemeState.applyTheme(name, accent, true)
            }
            captureJournal("journal_sage_night", StyleSkin.SAGE, dark = true)
            compose.onNodeWithTag("diary-day-${day.minusDays(2)}").performClick()
            compose.onNodeWithTag("skin-mood-1").assertIsSelected()
            compose.onNodeWithTag("diary-day-$day").performClick()
            compose.onNodeWithTag("skin-mood-0").performClick()
            checkDay(0, "일기 있음")
            compose.onNodeWithTag("skin-mood-4").performClick()
            checkDay(0, "기분 행복")
            checkDay(-2, "기분 속상")
            compose.onNodeWithTag("diary-writing").performTextReplacement("긴 하루의 기록\n".repeat(48))
            compose.onNodeWithTag("diary-margin-sticker").assertDoesNotExist()
            compose.onNodeWithTag("diary-writing").performTextReplacement("새로운 하루")
            compose.onNodeWithText("저장").performClick()
            compose.runOnIdle { assertEquals(Triple("새로운 하루", 4, day), result) }
        } finally {
            compose.runOnUiThread {
                ThemeState.applyTheme(name, accent, dark)
                ThemeState.updateFollowSystemDark(follow)
                ThemeState.applyStyleSkin(skin)
            }
        }
    }

    @Test fun diaryLargeTextKeepsTheEditorReachableWithADraft() {
        val oldSkin = ThemeState.styleSkin
        val day = LocalDate.of(2025, 12, 21)
        val draft = mutableStateOf<String?>("눈이 내린 아침")
        var savedEntry: Triple<String, Int, LocalDate>? = null
        try {
            compose.runOnUiThread { ThemeState.applyStyleSkin(StyleSkin.PEACH) }
            compose.setContent {
                val large = Density(LocalDensity.current.density, fontScale = 2f)
                androidx.compose.runtime.CompositionLocalProvider(LocalDensity provides large) {
                    BetterTickTheme {
                        Box(Modifier.size(320.dp, 450.dp)) {
                            com.bettertick.ui.screens.diary.DiaryPage(
                                day, null, emptyMap(), draft.value, 4, null,
                                saveDraft = { _, _, _ -> },
                                saveEntry = { text, mood, date -> savedEntry = Triple(text, mood, date) },
                                selectDate = {}, deleteDraft = { draft.value = null },
                                deleteCurrentEntry = {}, onQuickAdd = {}
                            )
                        }
                    }
                }
            }
            val editor = compose.onNodeWithTag("diary-writing")
            editor.assertIsDisplayed().assertHeightIsAtLeast(40.dp)
            compose.onNodeWithText("복구").assertIsDisplayed().performClick()
            editor.assertTextContains("눈이 내린 아침")
            compose.onNodeWithTag("skin-mood-4").performScrollTo().assertIsSelected()
            compose.onNodeWithText("저장").performClick()
            compose.runOnIdle { assertEquals(Triple("눈이 내린 아침", 4, day), savedEntry) }
        } finally {
            compose.runOnUiThread { ThemeState.applyStyleSkin(oldSkin) }
        }
    }

    @Test fun diaryKeyboardKeepsHeaderAndWritingAreaInView() {
        val oldSkin = ThemeState.styleSkin
        val day = LocalDate.now()
        val density = compose.activity.resources.displayMetrics.density
        observeKeyboardWindows()
        try {
            compose.runOnUiThread {
                compose.activity.enableEdgeToEdge()
                ThemeState.applyStyleSkin(StyleSkin.LAVENDER)
            }
            compose.setContent {
                BetterTickTheme {
                    // Match the bars and consumed bottom tab padding of the real NavHost.
                    val tabs = PaddingValues(bottom = 52.dp)
                    Box(Modifier.statusBarsPadding().navigationBarsPadding().padding(tabs).consumeWindowInsets(tabs)) {
                        com.bettertick.ui.screens.diary.DiaryPage(
                            day, null, emptyMap(), null, 0, null,
                            saveDraft = { _, _, _ -> }, saveEntry = { _, _, _ -> },
                            selectDate = {}, deleteDraft = {}, deleteCurrentEntry = {}, onQuickAdd = {}
                        )
                    }
                }
            }
            val field = compose.onNodeWithTag("diary-writing")
            val header = compose.onNodeWithTag("diary-header")
            val top = header.fetchSemanticsNode().boundsInWindow.top
            val deadline = System.currentTimeMillis() + 20_000
            while (imeBounds() == null && System.currentTimeMillis() < deadline) {
                field.performTouchInput { click() }
                runCatching { compose.waitUntil(4_000) { imeBounds() != null } }
            }
            assertNotNull("Keyboard did not open", imeBounds())
            compose.waitUntil(10_000) {
                val keyboard = imeBounds() ?: return@waitUntil false
                val bottom = field.fetchSemanticsNode().boundsInWindow.bottom
                keyboard.top - bottom in 0f..(40f * density)
            }
            field.performTextInput("첫 문장을 적어 봅니다.")
            fun checkViewport() {
                val bar = header.assertIsDisplayed().fetchSemanticsNode().boundsInWindow
                val editor = field.assertIsDisplayed().fetchSemanticsNode().boundsInWindow
                val keyboard = requireNotNull(imeBounds())
                assertEquals("Header moved above the screen", top, bar.top, 2f * density)
                assertTrue("Editor overlaps the header", editor.top >= bar.bottom)
                assertTrue("Editor must end just above the keyboard: $editor, $keyboard",
                    keyboard.top - editor.bottom in 0f..(40f * density))
                compose.onNodeWithText("저장").assertIsDisplayed()
            }
            checkViewport()
            capture("journal_keyboard")
            field.performTextInput((1..48).joinToString("") { "\n${it}번째 줄" } + "\n마지막 문장")
            checkViewport()
            capture("journal_keyboard_long")
            instrumentation.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
            compose.waitUntil(10_000) { imeBounds() == null }
            compose.onNodeWithTag("diary-day-$day").assertIsDisplayed()
            field.assertTextContains("마지막 문장", substring = true)
        } finally {
            compose.runOnUiThread { ThemeState.applyStyleSkin(oldSkin) }
        }
    }

    private fun captureJournal(name: String, skin: StyleSkin, dark: Boolean) {
        compose.waitForIdle()
        val card = compose.onNodeWithTag("skin-mood-3").assertIsSelected()
            .fetchSemanticsNode().boundsInWindow
        awaitSurfaceColor((card.left + card.width * 0.12f).toInt(), card.center.y.toInt(),
            skin.palette(dark).card.toArgb())
        capture(name)
    }

    private fun awaitSurfaceColor(x: Int, y: Int, expected: Int) {
        // Compose can be idle while screencap still sees the previous frame. Sample
        // the solid margin on the actual emulator display.
        compose.waitUntil(5_000) {
            val screen = instrumentation.uiAutomation.takeScreenshot() ?: return@waitUntil false
            try {
                val actual = screen.getPixel(x, y)
                val ready = listOf(16, 8, 0).all { shift ->
                    abs(((actual shr shift) and 255) - ((expected shr shift) and 255)) <= 3
                }
                // A cold CI launcher may time out after @Before, dimming the first frame.
                if (!ready) clearEmulatorSystemDialog()
                ready
            } finally {
                screen.recycle()
            }
        }
    }

    @Test fun cozyMoodChoiceUsesExistingMoodValues() {
        val selected = mutableStateOf(0)
        val oldSkin = ThemeState.styleSkin
        try {
            compose.runOnUiThread { ThemeState.applyStyleSkin(com.bettertick.ui.theme.StyleSkin.LAVENDER) }
            compose.setContent {
                BetterTickTheme {
                    com.bettertick.ui.screens.diary.CozyMoodPicker(selected.value) { selected.value = it }
                }
            }
            compose.onNodeWithTag("skin-mood-0").assertIsSelected()
            compose.onNodeWithTag("skin-mood-4").performClick().assertIsSelected()
            compose.runOnIdle { assertEquals(4, selected.value) }
            capture("cozy_diary_mood")
            compose.onNodeWithTag("skin-mood-1").performClick().assertIsSelected()
            compose.runOnIdle { assertEquals(1, selected.value) }
        } finally {
            compose.runOnUiThread { ThemeState.applyStyleSkin(oldSkin) }
        }
    }

    @Test fun drawerKeepsItsHeaderAndFooterWhenKeyboardOpens() = checkKeyboard(false)
    @Test fun pageKeepsItsHeaderAndFooterWhenKeyboardOpens() = checkKeyboard(true)

    @Test fun checklistActionsAreHiddenUntilBlockManagementOpens() {
        showEditor(false)
        fun actions() = compose.onAllNodesWithContentDescription("블록 메뉴")
        fun awaitActionCount(count: Int) {
            compose.waitUntil(5_000) { actions().fetchSemanticsNodes().size == count }
        }
        actions().assertCountEquals(0)
        val checkbox = compose.onNode(isToggleable() and hasContentDescription("second", substring = true))
        checkbox.assertIsOff().performClick()
        checkbox.assertIsOn()
        val paragraph = compose.onNodeWithTag("note-block-first").fetchSemanticsNode().boundsInRoot
        val marker = checkbox.fetchSemanticsNode().boundsInRoot
        assertEquals("checkbox aligns with paragraph", paragraph.left, marker.left, 1f)

        compose.onNodeWithContentDescription("더 보기").performClick()
        compose.onNodeWithText("블록 관리").performClick()
        awaitActionCount(3)
        actions()[1].performClick()
        compose.onNodeWithText("복제").performClick()
        awaitActionCount(4)
        compose.onNodeWithContentDescription("더 보기").performClick()
        compose.onNodeWithText("블록 관리 종료").performClick()
        awaitActionCount(0)
    }

    @OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
    @Test fun customVariablesInsertAtCursorAndUpdateTheSameNote() {
        val notes = androidx.compose.runtime.mutableStateListOf(TaskMemo(id = "custom", kind = "text", text = ""))
        val day = mutableStateOf(LocalDate.of(2026, 12, 31))
        val store = NoteVariables.current
        compose.setContent {
            BetterTickTheme {
                TaskNoteEditor(notes, day.value.toString(), null, false, payDate = day.value,
                    onAdd = { _, _ -> }, onAttach = {}, onFocusBlock = {})
            }
        }
        val field = compose.onNodeWithTag("note-block-custom")
        fun shown(ending: String) {
            field.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { read ->
                val layout = mutableListOf<TextLayoutResult>()
                assertTrue(read(layout))
                assertTrue(layout.single().layoutInput.text.text.endsWith(ending))
            }
        }
        try {
            field.performClick().performTextInput("방문 \$방문일")
            compose.onNodeWithText("만들기").performClick()
            compose.onNodeWithText("일정 날짜").performClick()
            compose.onNodeWithText("일정 요일").performScrollTo().performClick()
            compose.onNodeWithText("저장").performClick()
            shown("방문 목요일")
            compose.runOnIdle {
                assertEquals("방문 \$방문일", notes.single().text)
                day.value = day.value.plusDays(1)
            }
            shown("방문 금요일")
            compose.runOnIdle { store.save(store.entries.single(), NoteVariable("약속", NoteSource.TEXT, "카페")) }
            shown("방문 카페")
            field.performClick().performTextInputSelection(androidx.compose.ui.text.TextRange(1))
            field.performTextInput("$")
            compose.onNodeWithText("\$약속 · 카페").performClick()
            shown("카페방문 카페")
        } finally {
            compose.runOnIdle { store.entries.filter { it.name in listOf("방문일", "약속") }.forEach(store::delete) }
        }
    }

    @Test fun calendarLeaveSwitchChangesOnlyItsOwnBalanceAndSurvivesReload() {
        val prefs = com.bettertick.ui.screens.tasks.LeavePrefs
        val today = LocalDate.now()
        val context = compose.activity.applicationContext
        prefs.init(context)
        val old = prefs.editingId
        val wp = prefs.addWorkplace("이월 테스트", today.withDayOfMonth(1), null)
        try {
            prefs.selectEditing(wp.id)
            prefs.updateQuota("특휴", 3)
            val target = mutableStateOf<Pair<String, LocalDate>?>(null)
            compose.setContent {
                BetterTickTheme {
                    val opened = target.value
                    if (opened == null) {
                        com.bettertick.ui.screens.calendar.components.LeaveBalanceMenu(emptyList(), { target.value = it })
                    } else {
                        com.bettertick.ui.screens.more.LeaveTypeSettingsScreen(opened.first, opened.second) { target.value = null }
                    }
                }
            }
            fun openBalance(nextMonth: Boolean = false) {
                compose.onNodeWithContentDescription("스케줄 보기").performClick()
                compose.onNodeWithText("남은 휴가").assertIsDisplayed()
                if (nextMonth) compose.onNodeWithContentDescription("다음 달").performClick()
                compose.waitForIdle()
                // A scroll inside a half-open sheet cannot reveal its clipped bottom.
                // Use the handle's action instead of a swipe scaled to the title font.
                val expand = SemanticsMatcher.keyIsDefined(SemanticsActions.Expand)
                if (compose.onAllNodes(expand).fetchSemanticsNodes().isNotEmpty()) {
                    compose.onNode(expand).performSemanticsAction(SemanticsActions.Expand)
                    compose.waitForIdle()
                }
            }
            openBalance()
            val toggle = compose.onNodeWithText("남은 휴가 이월")
            toggle.assertDoesNotExist()
            compose.onNodeWithTag("carry-특휴").assertDoesNotExist()
            compose.onNodeWithText("특휴").performScrollTo().assertIsDisplayed().performClick()
            toggle.performScrollTo().assertIsDisplayed().performClick()
            compose.runOnIdle {
                prefs.init(context)
                assertEquals(true, prefs.carryEnabled("특휴", today))
                assertEquals(false, prefs.carryEnabled("병가", today))
                assertEquals(6.0, prefs.remaining("특휴", today.plusMonths(1)))
                target.value = null
            }
            openBalance(nextMonth = true)
            compose.onNodeWithText("이월 3일 포함").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("특휴").performScrollTo().assertIsDisplayed().performClick()
            toggle.performScrollTo().performClick()
            compose.runOnIdle {
                assertEquals(6.0, prefs.remaining("특휴", today.plusMonths(1)))
                assertEquals(3.0, prefs.remaining("특휴", today.plusMonths(2)))
            }
        } finally {
            compose.runOnIdle { prefs.deleteWorkplace(wp.id); prefs.selectEditing(old) }
        }
    }

    @Test fun variableSettingsPreventDuplicatesAndPersistPerAccount() {
        val prefs = compose.activity.getSharedPreferences("variables-test-" + java.util.UUID.randomUUID(), 0)
        val store = NoteVariableStore(prefs, "a")
        try {
            val v = NoteVariable("날짜", NoteSource.DATE)
            store.save(null, v)
            store.save(v, NoteVariable("약속일", NoteSource.WEEKDAY))
            assertTrue(NoteVariableStore(prefs, "b").entries.isEmpty())
            val restored = NoteVariableStore(prefs, "a")
            assertNotNull(variableNameError("날짜", restored.entries))
            assertEquals("금요일", noteValues(LocalDate.of(2026, 12, 25), restored.entries).render("\$날짜"))
            restored.delete(restored.entries.single())
            assertTrue(NoteVariableStore(prefs, "a").entries.isEmpty())
        } finally { prefs.edit().clear().apply() }
    }

    private fun SemanticsNodeInteraction.valuePoint(text: String, last: Boolean = false): Offset {
        var point = Offset.Zero
        performSemanticsAction(SemanticsActions.GetTextLayoutResult) { read ->
            val layouts = mutableListOf<TextLayoutResult>()
            assertTrue(read(layouts))
            val layout = layouts.single()
            val shown = layout.layoutInput.text.text
            val start = if (last) shown.lastIndexOf(text) else shown.indexOf(text)
            assertTrue(shown, start >= 0)
            point = layout.getBoundingBox(start + 1).center
        }
        return point
    }

    private fun SemanticsNodeInteraction.tapValue(text: String, last: Boolean = false) {
        val point = valuePoint(text, last)
        performTouchInput { click(point) }
    }

    @Test fun paycheckTapEditsSharedNoteWhileDragAndLongPressPassThrough() {
        val day = LocalDate.of(2026, 12, 25)
        val token = "\$millitary-paycheck"
        val amount = militaryPaycheck(day)
        val task = mutableStateOf(Task(id = "salary", title = "월급날", notes = token, repeatRule = "monthly"))
        var longPressed = false
        compose.setContent {
            BetterTickTheme {
                TaskItem(task.value, {}, {}, overrideDate = day, showDetails = true,
                    onLongClick = { longPressed = true }, onVariableUpdate = { task.value = it })
            }
        }
        val label = compose.onNodeWithText(amount, useUnmergedTree = true)
        val point = label.valuePoint(amount)
        label.performTouchInput { swipe(point, point - Offset(0f, 150f)) }
        compose.onNodeWithTag("variable-replacement").assertDoesNotExist()
        label.performTouchInput { longClick(point) }
        compose.runOnIdle { assertTrue(longPressed) }
        compose.onNodeWithTag("variable-replacement").assertDoesNotExist()
        label.tapValue(amount)
        compose.onNodeWithText("공통 메모", substring = true).assertExists()
        compose.onNodeWithText("모든 메모에서 이 변수 편집").assertDoesNotExist()
        compose.onNodeWithTag("variable-replacement").performTextReplacement("1,000원")
        compose.onNodeWithText("저장").performClick()
        compose.runOnIdle { assertEquals("1,000원", task.value.notes) }
    }

    @Test fun tappingRepeatedValueInEditorChangesOnlyTappedToken() {
        val day = LocalDate.of(2026, 12, 25)
        val store = NoteVariables.current
        val notes = androidx.compose.runtime.mutableStateListOf(
            TaskMemo(id = "value", kind = "text", text = "**\$가격** / \$가격", day = day.toString()))
        store.save(null, NoteVariable("가격", NoteSource.TEXT, "15,000원"))
        try {
            compose.setContent {
                BetterTickTheme {
                    TaskNoteEditor(notes, day.toString(), null, false, payDate = day,
                        onAdd = { _, _ -> }, onAttach = {}, onFocusBlock = {})
                }
            }
            val field = compose.onNodeWithTag("note-block-value")
            field.tapValue("15,000원", last = true)
            compose.onNodeWithTag("variable-replacement").performTextReplacement("17,000원")
            compose.onNodeWithText("저장").performClick()
            compose.runOnIdle { assertEquals("**\$가격** / 17,000원", notes.single().text) }
            field.tapValue("15,000원")
            compose.onNodeWithText("모든 메모에서 이 변수 편집").performScrollTo().performClick()
            compose.onNodeWithTag("variable-value").performScrollTo().performTextReplacement("12,000원")
            compose.onNodeWithText("저장").performClick()
            compose.runOnIdle { assertEquals("**\$가격** / 17,000원", notes.single().text) }
            field.tapValue("12,000원")
            compose.onNodeWithText("취소").performClick()
            compose.runOnIdle { assertEquals("**\$가격** / 17,000원", notes.single().text) }
        } finally {
            compose.runOnIdle { store.entries.filter { it.name == "가격" }.forEach(store::delete) }
        }
    }

    @Test fun calendarCardValueTapPreservesOtherDatesAndCardClick() {
        observeKeyboardWindows()
        val day = LocalDate.of(2026, 12, 25)
        val store = NoteVariables.current
        val other = TaskMemo(id = "later", kind = "text", text = "\$예산", day = day.plusDays(1).toString())
        val original = Task(id = "card", title = "식비", memos = listOf(
            TaskMemo(id = "meal", kind = "text", text = "점심 \$예산", day = day.toString()), other))
        val task = mutableStateOf(original)
        var opened = false
        store.save(null, NoteVariable("예산", NoteSource.TEXT, "15,000원"))
        try {
            compose.setContent {
                BetterTickTheme {
                    SelectedDatePanel(listOf(task.value), day, {}, { opened = true }, Modifier.fillMaxSize(),
                        onUpdateTask = { task.value = it }, onShowWeek = {}, today = day)
                }
            }
            compose.onNodeWithText("· 점심 15,000원", useUnmergedTree = true).tapValue("15,000원")
            compose.onNodeWithText("표시된 값 수정").assertIsDisplayed()
            compose.onNodeWithTag("variable-replacement").assertIsFocused()
            // Check physical button placement after the keyboard has finished resizing the dialog.
            compose.waitUntil(10_000) {
                val keyboard = imeBounds() ?: return@waitUntil false
                val save = compose.onNodeWithText("저장").fetchSemanticsNode().boundsInRoot
                val window = appBounds()
                window.height() > 0 && save.height > 0 && window.top + save.bottom <= keyboard.top
            }
            capture("tap_edit")
            compose.onNodeWithTag("variable-replacement").performTextReplacement("13,000원")
            compose.onNodeWithText("저장").performClick()
            compose.onNodeWithText("· 점심 13,000원", useUnmergedTree = true).assertIsDisplayed()
            compose.runOnIdle {
                assertFalse(opened)
                assertSame(original, task.value.editorOriginal)
                assertEquals(other, task.value.memos.last())
            }
            capture("tap_result")
            compose.onNodeWithText("식비", useUnmergedTree = true).performTouchInput { click() }
            compose.runOnIdle { assertTrue(opened) }
        } finally {
            compose.runOnIdle { store.entries.filter { it.name == "예산" }.forEach(store::delete) }
        }
    }

    @Test fun dollarShortcutShowsThePaycheckButSavesTheVariable() {
        val day = LocalDate.of(2026, 12, 25)
        val notes = androidx.compose.runtime.mutableStateListOf(TaskMemo(id = "pay", kind = "text", text = ""))
        compose.setContent {
            BetterTickTheme {
                TaskNoteEditor(notes, day.toString(), null, false, payDate = day,
                    onAdd = { _, _ -> }, onAttach = {}, onFocusBlock = {})
            }
        }
        val field = compose.onNodeWithTag("note-block-pay")
        field.performClick().performTextInput("월급 $")
        compose.onNodeWithText("군 월급 · ", substring = true).assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals("월급 $MILITARY_PAYCHECK", notes.single().text) }
        field.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { read ->
            val layout = mutableListOf<TextLayoutResult>()
            assertTrue(read(layout))
            assertTrue(layout.single().layoutInput.text.text.endsWith("월급 " + militaryPaycheck(day)))
        }
        field.performTextInput(" 입금")
        compose.runOnIdle { assertEquals("월급 $MILITARY_PAYCHECK 입금", notes.single().text) }
    }

    @Test fun offlineNoteDraftSurvivesRestartAndRebasesAgainstPcChanges() {
        val prefs = compose.activity.getSharedPreferences("note-test-" + java.util.UUID.randomUUID(), 0)
        val path = "users/owner/tasks/fish"
        val base = listOf(TaskMemo(id = "one", kind = "text", text = "A"), TaskMemo(id = "two", kind = "text", text = "B"))
        val local = listOf(base[0].copy(text = "휴대폰 수정"), base[1])
        try {
            val first = com.bettertick.data.repository.NoteDraftStore(prefs)
            first.save(path, base, local)
            val oldRevision = first.drafts.value.getValue(path).revision
            val reopened = com.bettertick.data.repository.NoteDraftStore(prefs)
            val remote = Task(memos = listOf(base[0], base[1].copy(text = "PC 수정")))
            val merged = reopened.drafts.value.getValue(path).applyTo(remote)
            assertEquals(listOf("휴대폰 수정","PC 수정"), merged.memos.map { it.text })
            reopened.save(path, merged.memos, merged.memos + TaskMemo(id = "third", kind = "text", text = "추가"))
            reopened.acknowledge(path, oldRevision)
            assertEquals(3, reopened.drafts.value.getValue(path).applyTo(remote).memos.size)
            assertNull(reopened.drafts.value["users/other/tasks/fish"])
            reopened.acknowledge(path, reopened.drafts.value.getValue(path).revision)
            assertTrue(com.bettertick.data.repository.NoteDraftStore(prefs).drafts.value.isEmpty())
        } finally { prefs.edit().clear().commit() }
    }

    @Test fun slashTablePreservesMultilineCellsAndColumnNames() {
        val notes = androidx.compose.runtime.mutableStateListOf(TaskMemo(id = "table", kind = "text"))
        compose.setContent {
            BetterTickTheme {
                androidx.compose.foundation.layout.Column(Modifier.verticalScroll(rememberScrollState())) {
                    TaskNoteEditor(notes, null, null, false, onAdd = { _, _ -> }, onAttach = {}, onFocusBlock = {})
                }
            }
        }
        compose.onNodeWithTag("note-block-table").performTextInput("/simple table")
        compose.onNodeWithText("표").performClick()
        compose.onNodeWithTag("cell-table-first-a").performTextInput("0차\n(0렙)")
        compose.onNodeWithText("열 1").performClick()
        compose.onNode(hasSetTextAction() and hasText("이름")).performTextReplacement("전직")
        compose.onNodeWithText("저장").performClick()
        compose.waitUntil(5_000) { notes.first().grid?.columns?.firstOrNull()?.name == "전직" }
        // Do not tap through the closing column dialog or its keyboard animation.
        val activity = compose.activity
        compose.waitUntil(5_000) { activity.hasWindowFocus() }
        compose.onNodeWithText("저장").assertDoesNotExist()
        compose.onNodeWithText("+ 행").performScrollTo().assertIsDisplayed().performTouchInput { click() }
        compose.runOnIdle {
            val table = notes.first().grid!!
            assertEquals("전직", table.columns.first().name)
            assertEquals("0차\n(0렙)", table.rows.first().values["a"])
            assertEquals(3, table.rows.size)
        }
    }

    @Test fun newTableRowsStayInReachAcrossPages() {
        val table = TaskMemo(id = "multi", kind = "table")
        val rows = List(30) { NoteRecord("row$it", mapOf("a" to "항목 ${it + 1}")) }
        val notes = androidx.compose.runtime.mutableStateListOf(table.copy(grid = table.noteGrid().copy(rows = rows)))
        compose.setContent {
            BetterTickTheme {
                androidx.compose.foundation.layout.Column(
                    Modifier.widthIn(max = 320.dp).fillMaxSize().statusBarsPadding().navigationBarsPadding()
                        .verticalScroll(rememberScrollState())
                ) {
                    TaskNoteEditor(notes, null, null, false, onAdd = { _, _ -> }, onAttach = {}, onFocusBlock = {})
                }
            }
        }
        val add = compose.onNodeWithText("+ 행")
        add.performScrollTo().assertIsDisplayed().performTouchInput { click() }
        val id = compose.runOnIdle {
            val updated = notes.single().grid!!.rows
            assertEquals(31, updated.size)
            assertEquals(rows, updated.take(30))
            updated.last().id
        }
        compose.onNodeWithText("2/2").assertIsDisplayed()
        compose.onNodeWithTag("cell-multi-$id-a").assertIsDisplayed().performTextInput("새 항목")
        compose.onNodeWithContentDescription("표 이전 페이지").performScrollTo().performClick()
        compose.onNodeWithText("항목 1").assertExists()
        compose.onNodeWithContentDescription("표 다음 페이지").performScrollTo().performClick()
        compose.onNodeWithText("새 항목").assertIsDisplayed()
        compose.onNodeWithText("+ 열").assertIsDisplayed()
        compose.onNodeWithContentDescription("표 다음 페이지").assertIsNotEnabled()
        capture("table_next")
        compose.runOnIdle { assertEquals("새 항목", notes.single().grid!!.rows.last().values["a"]) }
    }

    @Test fun databaseRowFeedsTheLinkedChartAndSurvivesReopening() {
        val db = TaskMemo(id = "fish", kind = "database", text = "강 물고기")
        val chart = TaskMemo(id = "chart", kind = "chart", sourceId = "fish",
            view = com.bettertick.data.model.NoteView(group = "status"))
        val notes = androidx.compose.runtime.mutableStateListOf(db, chart)
        val session = mutableStateOf(0)
        compose.setContent {
            BetterTickTheme {
                androidx.compose.runtime.key(session.value) {
                    androidx.compose.foundation.layout.Column(Modifier.verticalScroll(rememberScrollState())) {
                        TaskNoteEditor(notes, null, null, false, onAdd = { _, _ -> }, onAttach = {}, onFocusBlock = {})
                    }
                }
            }
        }
        compose.onAllNodesWithContentDescription("레코드 추가")[0].performClick()
        compose.onNode(hasSetTextAction() and hasText("이름")).performTextInput("배스")
        compose.onNode(hasSetTextAction() and hasText("상태")).performTextInput("강")
        compose.onNodeWithText("저장").performClick()
        compose.runOnIdle {
            assertEquals("배스", notes.first().grid!!.rows.single().values["name"])
            session.value++
        }
        compose.onNodeWithText("배스").assertExists()
        compose.onNodeWithText("1").assertExists()
    }

    @Test fun databaseHeaderCanDeleteAndUndoWithoutRemovingLinkedBlocks() {
        val source = TaskMemo(id = "fish", kind = "database", text = "강 물고기")
        val table = source.copy(grid = source.noteGrid().put(
            com.bettertick.data.model.NoteRecord("bass", values = mapOf("name" to "배스"))
        ))
        val chart = TaskMemo(id = "chart", kind = "chart", sourceId = table.id)
        val linked = TaskMemo(id = "view", kind = "linked_database", sourceId = table.id)
        val notes = androidx.compose.runtime.mutableStateListOf(table, chart, linked)
        compose.setContent {
            BetterTickTheme {
                androidx.compose.foundation.layout.Column(Modifier.verticalScroll(rememberScrollState())) {
                    TaskNoteEditor(notes, null, null, false, onAdd = { _, _ -> }, onAttach = {}, onFocusBlock = {})
                }
            }
        }
        compose.onAllNodesWithContentDescription("블록 메뉴").assertCountEquals(0)
        fun requestDelete() {
            compose.onNodeWithContentDescription("데이터베이스 메뉴").performClick()
            compose.onNodeWithText("데이터베이스 삭제").performClick()
            compose.onNodeWithText("데이터베이스를 삭제할까요?").assertExists()
        }
        requestDelete()
        compose.onNodeWithText("취소").performClick()
        compose.runOnIdle { assertEquals(listOf(table, chart, linked), notes.toList()) }

        requestDelete()
        compose.onNodeWithText("삭제").performClick()
        compose.runOnIdle { assertEquals(listOf(chart, linked), notes.toList()) }
        compose.onAllNodesWithText("연결할 데이터베이스").assertCountEquals(2)
        compose.onNodeWithText("블록 삭제 취소").performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(listOf(table, chart, linked), notes.toList())
            assertEquals("배스", notes.first().grid?.rows?.single()?.values?.get("name"))
        }
        compose.onAllNodesWithText("연결할 데이터베이스").assertCountEquals(0)
    }

    @Test fun photoViewerClosesToItsActualEntryPoint() {
        val context = instrumentation.targetContext
        val name = "photo-back-" + java.util.UUID.randomUUID()
        val guide = PhotoUploadGuide(context.getSharedPreferences(name, 0), "album")
        val day = LocalDate.of(2026, 12, 25)
        val photos = listOf(CalendarPhoto("one", day, "1"))
        val email = "album@example.com"
        val edits = PhotoEdits(emptyList(), null, null, { _, _, _, _ -> }, { _, _, _ -> },
            { _, _ -> }, { _, _, _ -> })
        try {
            compose.setContent {
                BetterTickTheme {
                    val album = rememberPhotoAlbum(photos, emptyList(), { com.bettertick.R.drawable.skin_peach_kitten },
                        email, true, null, null, guide, {}, {}, {}, { _, _ -> }, { edits })
                    Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                        PhotoStrip(photos, album)
                        com.bettertick.ui.navigation.CalendarAddButtons(day, {}, { album.open(it, null) },
                            Modifier.align(androidx.compose.ui.Alignment.BottomEnd))
                    }
                }
            }
            val close = compose.onNodeWithContentDescription("닫기")
            val thumbnails = compose.onAllNodesWithContentDescription("12월 25일 사진 1 크게 보기")
            thumbnails[0].assertIsDisplayed().performClick()
            compose.onNodeWithText("1 / 1").assertIsDisplayed()
            instrumentation.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
            compose.waitUntil(5_000) { compose.onAllNodesWithText("1 / 1").fetchSemanticsNodes().isEmpty() }
            compose.onNodeWithText(email).assertDoesNotExist()
            compose.onNodeWithContentDescription("사진 추가 및 관리").performClick()
            compose.onNodeWithText(email).assertIsDisplayed()
            thumbnails[1].performScrollTo().performClick()
            compose.onNodeWithText("1 / 1").assertIsDisplayed()
            close.performClick()
            compose.onNodeWithText(email).assertIsDisplayed()
            close.performClick()
            compose.onNodeWithText(email).assertDoesNotExist()
        } finally {
            context.deleteSharedPreferences(name)
        }
    }

    @Test fun photoCaptionAndGroupSurviveRecreation() {
        val day = LocalDate.of(2026, 12, 25)
        val photo = CalendarPhoto("first", day, "1", "아침")
        val group = PhotoGroup("bread", day, "1", GroupDetails("빵집", "", "cafe"))
        var result: CalendarPhoto? = null
        val edits = PhotoEdits(listOf(group), null, null, { current, text, groupId, done ->
            result = current.copy(caption = text, parentId = groupId)
            done()
        }, { _, _, _ -> }, { _, _ -> }, { _, _, _ -> })
        val restore = androidx.compose.ui.test.junit4.StateRestorationTester(compose)
        restore.setContent {
            BetterTickTheme {
                PhotoViewer(listOf(photo), 0, { com.bettertick.R.drawable.skin_peach_kitten }, {}, {}, { edits })
            }
        }
        compose.onNodeWithContentDescription("사진 정보 편집").performClick()
        compose.onNodeWithText("빵집").performScrollTo().performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("따뜻한 아침")
        restore.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("따뜻한 아침").assertExists()
        compose.onNodeWithText("빵집").assertIsSelected()
        compose.onNodeWithText("저장").performClick()
        compose.runOnIdle { assertEquals(photo.copy(caption = "따뜻한 아침", parentId = "bread"), result) }
    }

    @Test fun aChangedDrivePhotoKeepsTheDraftButDisablesOverwriting() {
        val photo = CalendarPhoto("cloud", LocalDate.of(2026, 12, 25), "3")
        val current = mutableStateOf(photo)
        val edits = PhotoEdits(emptyList(), null, null, { _, _, _, _ -> fail("stale photo") },
            { _, _, _ -> }, { _, _ -> }, { _, _, _ -> })
        compose.setContent {
            BetterTickTheme {
                PhotoViewer(listOf(current.value), 0, { com.bettertick.R.drawable.skin_peach_kitten }, {}, {}, { edits })
            }
        }
        compose.onNodeWithContentDescription("사진 정보 편집").performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("작성 중")
        compose.onNodeWithText("저장").assertIsEnabled()
        compose.runOnIdle { current.value = photo.copy(version = "4", caption = "새 설명") }
        compose.onNodeWithText("작성 중").assertExists()
        compose.onNodeWithText("저장").assertIsNotEnabled()
        compose.onNodeWithText("작성한 설명을 복사", substring = true).assertExists()
        compose.onNodeWithContentDescription("취소").performClick()
        compose.onNodeWithText("새 설명").assertIsDisplayed()
    }

    @Test fun photoViewerKeepsTheOpenImageAfterASync() {
        val day = LocalDate.of(2026, 12, 25)
        val chosen = CalendarPhoto("winter", day, "2", "겨울 산책")
        val earlier = CalendarPhoto("walk", day, "1", "첫눈")
        val added = CalendarPhoto("cake", day, "1", "케이크")
        val photos = mutableStateOf(listOf(chosen, earlier))
        val preview = mutableStateOf(chosen.id)
        val seen = mutableListOf<String>()
        var removed: CalendarPhoto? = null
        compose.setContent {
            BetterTickTheme {
                val list = photos.value
                val index = list.indexOfFirst { it.id == preview.value }
                if (index >= 0) PhotoViewer(list, index, { com.bettertick.R.drawable.skin_peach_kitten },
                    {}, { removed = it }, onCurrent = { preview.value = it; seen.add(it) })
            }
        }
        compose.onNodeWithText("1 / 2").assertIsDisplayed()
        compose.runOnIdle { photos.value = listOf(added, chosen, earlier) }
        compose.onNodeWithText("2 / 3").assertIsDisplayed()
        compose.runOnIdle { assertTrue(seen.toString(), seen.all { it == chosen.id }) }
        val skin = ThemeState.styleSkin
        val dark = ThemeState.darkTheme
        val follow = ThemeState.followSystemDark
        val theme = ThemeState.themeName
        val accent = ThemeState.colorThemeAccent
        try {
            compose.runOnUiThread {
                ThemeState.updateFollowSystemDark(false)
                ThemeState.applyTheme(ThemeState.DARK_THEME_NAME, TickBlue, true)
                ThemeState.applyStyleSkin(StyleSkin.PEACH)
            }
            compose.onNodeWithContentDescription("사진 삭제").performClick()
            compose.onNode(hasText("2026년", substring = true) and hasText("12월 25일", substring = true)).assertIsDisplayed()
            compose.onNodeWithContentDescription("삭제할 사진").assertIsDisplayed()
            compose.onNodeWithText("겨울 산책").assertIsDisplayed()
            compose.onNodeWithText("취소").assertIsDisplayed()
            capture("delete_dark")
            compose.runOnIdle {
                ThemeState.applyTheme("진주색", TickBlue, false)
                ThemeState.applyStyleSkin(StyleSkin.SAGE)
            }
            compose.onNodeWithText("휴지통으로 이동").assertIsDisplayed()
            capture("delete_light")
            // Another device changed the list while the confirmation was open.
            compose.runOnIdle { photos.value = listOf(chosen, earlier) }
            compose.onNodeWithText("휴지통으로 이동").assertDoesNotExist()
            compose.onNodeWithText("1 / 2").assertIsDisplayed()
            compose.runOnIdle { assertNull(removed) }
            compose.onNodeWithContentDescription("사진 삭제").performClick()
            compose.onNodeWithText("휴지통으로 이동").performClick()
            compose.runOnIdle { assertEquals(chosen, removed) }
        } finally {
            compose.runOnUiThread {
                ThemeState.applyTheme(theme, accent, dark)
                ThemeState.applyStyleSkin(skin)
                ThemeState.updateFollowSystemDark(follow)
            }
        }
    }

    @Test fun calendarPhotosStayOnTheirDayAndRequireConfirmationBeforeRemoval() {
        val date = LocalDate.of(2026, 12, 25)
        val photo = CalendarPhoto("fixture", date, "1")
        val day = mutableStateOf(date)
        val preview = mutableStateOf(false)
        var opened: LocalDate? = null
        var added = 0
        var removed: CalendarPhoto? = null
        val album = CalendarAlbum(mapOf(date to listOf(photo)), { com.bettertick.R.drawable.skin_peach_kitten }) { selected, id ->
            opened = selected
            preview.value = id != null
        }
        compose.setContent {
            val large = Density(LocalDensity.current.density, fontScale = 2f)
            androidx.compose.runtime.CompositionLocalProvider(LocalCalendarAlbum provides album, LocalDensity provides large) {
                BetterTickTheme {
                    Box(Modifier.widthIn(max = 320.dp).fillMaxSize()) {
                        SelectedDatePanel(emptyList(), day.value, {}, {}, Modifier.fillMaxSize(),
                            onShowMonth = {}, onShowDay = {}, today = date)
                        com.bettertick.ui.navigation.CalendarAddButtons(day.value, { added++ },
                            { album.open(it, null) }, Modifier.align(androidx.compose.ui.Alignment.BottomEnd).navigationBarsPadding().padding(16.dp))
                    }
                    if (preview.value) PhotoViewer(listOf(photo), 0, album.image,
                        onClose = { preview.value = false }, onRemove = { removed = it; preview.value = false })
                }
            }
        }
        val thumb = compose.onNodeWithContentDescription("12월 25일 사진 1 크게 보기")
        compose.onNodeWithContentDescription("하루 일정 펼치기").assertIsDisplayed()
        compose.onNodeWithText("25일", useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { read ->
                val result = mutableListOf<TextLayoutResult>()
                assertTrue(read(result))
                assertEquals(1, result.single().lineCount)
            }
        thumb.assertIsDisplayed().performClick()
        compose.onNodeWithContentDescription("사진 삭제").performClick()
        compose.onNodeWithText("취소").performClick()
        compose.runOnIdle { assertNull(removed) }
        compose.onNodeWithContentDescription("사진 삭제").performClick()
        compose.onNodeWithText("휴지통으로 이동").performClick()
        compose.runOnIdle { assertEquals(photo, removed); day.value = date.plusDays(1) }
        thumb.assertDoesNotExist()
        val photos = compose.onNodeWithContentDescription("사진 추가 및 관리")
            .assertIsDisplayed().assertHeightIsAtLeast(48.dp).assertWidthIsAtLeast(48.dp)
        val add = compose.onNodeWithContentDescription("할 일 추가").assertIsDisplayed()
        val imageBounds = photos.fetchSemanticsNode().boundsInRoot
        val plusBounds = add.fetchSemanticsNode().boundsInRoot
        assertTrue(imageBounds.bottom < plusBounds.top)
        assertEquals(plusBounds.center.x, imageBounds.center.x, 1f)
        assertNull(add.fetchSemanticsNode().config.getOrNull(SemanticsActions.OnLongClick))
        add.performTouchInput { click() }
        compose.runOnIdle { assertEquals(1, added); assertEquals(date, opened) }
        photos.performTouchInput { click() }
        compose.runOnIdle { assertEquals(1, added); assertEquals(day.value, opened) }
    }

    @Test fun photoFailureCanRetryTheSameImageWithoutZoomingOrLosingThePage() {
        val date = LocalDate.of(2026, 12, 26)
        val photos = listOf(CalendarPhoto("offline", date, "1"), CalendarPhoto("next", date, "1"))
        val context = instrumentation.targetContext
        val file = java.io.File(context.cacheDir, "test-photo-" + java.util.UUID.randomUUID() + ".png")
        val request = coil.request.ImageRequest.Builder(context).data(file).build()
        val edits = PhotoEdits(emptyList(), null, null, { _, _, _, _ -> }, { _, _, _ -> },
            { _, _ -> }, { _, _, _ -> })
        fun waitFor(matcher: SemanticsMatcher) {
            compose.waitUntil(5_000) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
        }
        try {
            compose.setContent {
                BetterTickTheme {
                    PhotoViewer(photos, 0,
                        { if (it.id == "offline") request else com.bettertick.R.drawable.skin_garden_bear },
                        {}, { fail("unexpected delete") }, { edits }, onRefresh = { fail("unexpected list refresh") })
                }
            }
            val failure = hasText("사진을 열지 못했어요", substring = true)
            waitFor(failure)
            compose.onNode(failure).assertIsDisplayed()
            capture("photo_failed")
            compose.onNodeWithContentDescription("사진 확대").assertDoesNotExist()
            compose.onNode(failure).performTouchInput { doubleClick() }
            compose.onNodeWithContentDescription("원래 크기").assertDoesNotExist()
            compose.onNode(failure).performTouchInput { swipeLeft() }
            compose.onNodeWithText("2 / 2").assertIsDisplayed()
            compose.onNodeWithContentDescription("사진 2").performTouchInput { swipeRight() }
            waitFor(failure)
            val retry = compose.onNodeWithText("다시 시도")
            compose.onNodeWithText("사진 목록 새로고침").assertDoesNotExist()
            retry.assertIsDisplayed().performClick()
            waitFor(hasText("사진 목록 새로고침"))
            capture("photo_persistent")
            val bitmap = requireNotNull(context.getDrawable(com.bettertick.R.drawable.skin_peach_kitten)).toBitmap(400, 200)
            file.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            retry.assertIsDisplayed().performClick()
            waitFor(hasContentDescription("사진 확대"))
            compose.onNode(failure).assertDoesNotExist()
            compose.onNodeWithText("1 / 2").assertIsDisplayed()
            compose.onNodeWithContentDescription("사진 1").assertIsDisplayed().performTouchInput { doubleClick() }
            compose.onNodeWithContentDescription("원래 크기").assertIsDisplayed()
            capture("photo_recovered")
        } finally {
            file.delete()
        }
    }

    @Test fun photoZoomDoesNotPageUntilResetAndEditsTheVisibleImage() {
        observeKeyboardWindows()
        val day = LocalDate.of(2026, 12, 25)
        val photos = listOf(CalendarPhoto("first", day, "1"), CalendarPhoto("next", day, "1"))
        val group = PhotoGroup("cafe", day, "2", GroupDetails("오후", "함께 간 빵집", "cafe"))
        var changed: CalendarPhoto? = null
        val edits = PhotoEdits(listOf(group), null, null, { photo, caption, groupId, done ->
            changed = photo.copy(caption = caption, parentId = groupId)
            done()
        }, { _, _, _ -> }, { _, _ -> }, { _, _, _ -> })
        compose.setContent {
            BetterTickTheme {
                PhotoViewer(photos, 0, { com.bettertick.R.drawable.skin_peach_kitten }, {}, {}, { edits })
            }
        }
        val image = compose.onNodeWithContentDescription("사진 1")
        image.assertIsDisplayed()
        val photoBounds = image.getUnclippedBoundsInRoot()
        val close = compose.onNodeWithContentDescription("닫기").getUnclippedBoundsInRoot()
        val edit = compose.onNodeWithContentDescription("사진 정보 편집").getUnclippedBoundsInRoot()
        assertTrue(photoBounds.top <= close.top && photoBounds.bottom >= edit.bottom)
        image.performTouchInput { doubleClick() }
        compose.onNodeWithContentDescription("원래 크기").assertIsDisplayed()
        image.performTouchInput { swipeLeft() }
        compose.onNodeWithText("1 / 2").assertIsDisplayed()
        compose.onNodeWithContentDescription("원래 크기").performClick()
        compose.waitForIdle()
        image.performTouchInput {
            down(0, center - Offset(30f, 0f))
            down(1, center + Offset(30f, 0f))
            moveTo(0, center - Offset(80f, 0f))
            moveTo(1, center + Offset(80f, 0f))
            up(0)
            up(1)
        }
        compose.onNodeWithContentDescription("원래 크기").assertIsDisplayed().performClick()
        compose.waitForIdle()
        image.performTouchInput { swipeLeft() }
        compose.onNodeWithText("2 / 2").assertIsDisplayed()
        compose.onNodeWithContentDescription("사진 정보 편집").performClick()
        val caption = compose.onNode(hasSetTextAction())
        caption.performClick()
        compose.waitUntil(10_000) { imeBounds() != null }
        caption.performTextReplacement("함께 먹은 소금빵")
        // The dialog recenters when the keyboard changes its available height.
        // Finish typing before calculating the touch position of the group.
        instrumentation.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
        compose.waitUntil(10_000) { imeBounds() == null }
        caption.assertTextContains("함께 먹은 소금빵")
        compose.onNodeWithText("오후").performScrollTo().assertIsDisplayed().assertIsNotSelected()
            .performClick().assertIsSelected()
        compose.onNodeWithText("그룹 없음").assertIsNotSelected()
        compose.onNodeWithText("저장").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(photos[1].copy(caption = "함께 먹은 소금빵", parentId = group.id), changed) }
    }

    @Test fun galleryCanRefreshAfterRepeatedFailuresAndReconnectWithLargeText() {
        val date = LocalDate.of(2026, 12, 26)
        val missing = CalendarPhoto("error", date, "1")
        val album = CalendarAlbum(mapOf(date to listOf(missing)), { null }) { _, _ -> }
        val empty = CalendarAlbum(emptyMap(), { null }) { _, _ -> }
        val refreshes = mutableStateOf(0)
        val message = "Google 인증 정보를 확인하지 못했어요. 공식 배포판에서 다시 시도해 주세요."
        val skin = ThemeState.styleSkin
        val dark = ThemeState.darkTheme
        val follow = ThemeState.followSystemDark
        val theme = ThemeState.themeName
        val accent = ThemeState.colorThemeAccent
        try {
            compose.runOnUiThread {
                ThemeState.updateFollowSystemDark(false)
                ThemeState.applyTheme("진주색", TickBlue, false)
                ThemeState.applyStyleSkin(StyleSkin.SAGE)
            }
            compose.setContent {
                val large = Density(LocalDensity.current.density, fontScale = 2f)
                androidx.compose.runtime.CompositionLocalProvider(LocalDensity provides large) {
                    BetterTickTheme {
                        CalendarGallery(if (refreshes.value == 0) album else empty, refreshes.value != 1, null,
                            if (refreshes.value in 1..2) message else null,
                            { refreshes.value++ }, { fail("unexpected gallery close") }, editsFor = {
                                PhotoEdits(emptyList(), null, null, { _, _, _, _ -> }, { _, _, _ -> },
                                    { _, _ -> }, { _, _, _ -> })
                            }, onRemove = { fail("unexpected delete") })
                    }
                }
            }
            compose.onNodeWithContentDescription("사진을 불러오지 못했어요").performClick()
            compose.onNodeWithText("다시 시도").performScrollTo().performClick()
            compose.onNodeWithText("사진 목록 새로고침").performScrollTo().assertIsDisplayed().performClick()
            compose.onNodeWithText("전체 사진").assertIsDisplayed()
            compose.onNodeWithText("사진을 열지 못했어요").assertDoesNotExist()
            compose.onNodeWithText(message).performScrollTo().assertIsDisplayed()
            val connect = compose.onNodeWithText("Google Drive 연결").performScrollTo().assertIsDisplayed()
            compose.waitForIdle()
            capture("photo_connect")
            connect.performClick()
            compose.onNodeWithText("달력에 올린 사진이 아직 없어요").assertDoesNotExist()
            compose.onNodeWithText("다시 시도").performScrollTo().performClick()
            compose.onNodeWithText("달력에 올린 사진이 아직 없어요").performScrollTo().assertIsDisplayed()
            compose.runOnIdle { assertEquals(3, refreshes.value) }
        } finally {
            compose.runOnUiThread {
                ThemeState.applyTheme(theme, accent, dark)
                ThemeState.applyStyleSkin(skin)
                ThemeState.updateFollowSystemDark(follow)
            }
        }
    }

    @Test fun photoCaptureFollowsTheVisibleImageAndStaysOutOfCaptionEdits() {
        val day = LocalDate.of(2032, 5, 6)
        val captureInfo = com.bettertick.ui.screens.calendar.photos.PhotoCapture(
            java.time.LocalDateTime.of(2032, 5, 6, 14, 30), "서울 부근"
        )
        val first = CalendarPhoto("garden", day, "1", "정원 산책", capture = captureInfo)
        val second = CalendarPhoto("plain", day, "1")
        var savedCaption: String? = null
        val edits = PhotoEdits(emptyList(), null, null, { photo, text, _, done ->
            assertEquals(first, photo)
            savedCaption = text
            done()
        }, { _, _, _ -> }, { _, _ -> }, { _, _, _ -> })
        // A bright local fixture behind the labels also exercises contrast on pale photos.
        val fixture = Bitmap.createBitmap(360, 840, Bitmap.Config.ARGB_8888).apply {
            eraseColor(0xfffff9ed.toInt())
            val bear = requireNotNull(compose.activity.getDrawable(com.bettertick.R.drawable.skin_garden_bear))
            bear.setBounds(30, 270, 330, 570)
            bear.draw(android.graphics.Canvas(this))
        }
        compose.setContent {
            BetterTickTheme {
                PhotoViewer(listOf(first, second), 0, { fixture }, {}, { fail("unexpected delete") }, { edits })
            }
        }
        val details = compose.onNodeWithText(captureInfo.label)
        compose.waitUntil(5_000) {
            compose.onAllNodesWithContentDescription("사진 확대").fetchSemanticsNodes().isNotEmpty()
        }
        details.assertIsDisplayed()
        capture("photo_metadata")
        compose.onNodeWithContentDescription(first.caption).performTouchInput { swipeLeft() }
        compose.onNodeWithText("2 / 2").assertIsDisplayed()
        details.assertDoesNotExist()
        compose.onNodeWithContentDescription("사진 2").performTouchInput { swipeRight() }
        details.assertIsDisplayed()
        compose.onNodeWithContentDescription("사진 정보 편집").performClick()
        val field = compose.onNode(hasSetTextAction())
        assertEquals(first.caption, field.fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
        compose.onNode(hasText(captureInfo.label) and hasAnyAncestor(hasScrollAction())).assertIsDisplayed()
        capture("photo_metadata_edit")
        field.performTextReplacement("봄 산책")
        compose.onNodeWithText("저장").performClick()
        compose.runOnIdle { assertEquals("봄 산책", savedCaption) }
    }

    @Test fun galleryUsesCompactDateSectionsAndLargerSinglePhotos() {
        val day = LocalDate.of(2026, 12, 27)
        val photos = listOf(CalendarPhoto("a", day, "1"), CalendarPhoto("b", day, "1"))
        val earlier = day.minusDays(1)
        val alone = CalendarPhoto("solo", earlier, "1")
        val album = CalendarAlbum(mapOf(earlier to listOf(alone), day to photos),
            { com.bettertick.R.drawable.skin_garden_bear }) { _, _ -> }
        compose.setContent {
            BetterTickTheme {
                CalendarGallery(album, true, null, null, {}, {}, editsFor = {
                    PhotoEdits(emptyList(), null, null, { _, _, _, _ -> }, { _, _, _ -> },
                        { _, _ -> }, { _, _, _ -> })
                }, onRemove = {})
            }
        }
        compose.onNodeWithContentDescription("사진 보기 옵션").performClick()
        compose.onNodeWithTag("gallery-layout-DATE").performClick()
        compose.onNodeWithText("2026년 12월").assertIsDisplayed()
        compose.onNodeWithText("12월 27일 일요일").assertIsDisplayed()
        compose.onNodeWithText("12월 26일 토요일").assertIsDisplayed()
        val regular = compose.onNodeWithContentDescription("12월 27일 사진 1 크게 보기")
        val larger = compose.onNodeWithContentDescription("12월 26일 사진 1 크게 보기")
        compose.waitUntil(5_000) {
            compose.onAllNodesWithContentDescription("12월 26일 사진 1 크게 보기")
                .fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodesWithContentDescription("12월 27일 사진 1 크게 보기")
                    .fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(larger.fetchSemanticsNode().boundsInRoot.width > regular.fetchSemanticsNode().boundsInRoot.width)
        capture("gallery_album")
        larger.performClick()
        compose.onNodeWithText("3 / 3").assertIsDisplayed()
        compose.onNodeWithContentDescription("닫기").performClick()
        larger.assertIsDisplayed()
    }

    @Test fun denseGallerySearchAlbumAndViewerUseTheSameFilteredOrder() {
        val day = LocalDate.of(2026, 12, 27)
        val group = PhotoGroup("walk", day, "1", GroupDetails("겨울 산책", "눈 오는 밤", "walk"))
        val a = CalendarPhoto("one", day, "1", "첫눈", group.id)
        val b = CalendarPhoto("two", day, "1", "카페")
        val earlier = day.minusMonths(1)
        val c = CalendarPhoto("older", earlier, "1", "도서관")
        val resources = listOf(com.bettertick.R.drawable.skin_peach_kitten, com.bettertick.R.drawable.skin_moon_bunny,
            com.bettertick.R.drawable.skin_garden_bear)
        val album = CalendarAlbum(mapOf(earlier to listOf(c), day to (listOf(a, b) +
            (1..12).map { CalendarPhoto("sample-$it", day, "1") })),
            { photo -> resources[photo.id.hashCode().and(0x7fffffff) % resources.size] }, mapOf(group.id to group)) { _, _ -> }
        compose.setContent {
            BetterTickTheme {
                CalendarGallery(album, true, null, null, {}, {}, editsFor = {
                    PhotoEdits(emptyList(), null, null, { _, _, _, _ -> }, { _, _, _ -> },
                        { _, _ -> }, { _, _, _ -> })
                }, onRemove = {})
            }
        }
        compose.onNodeWithText("2026년 12월").assertIsDisplayed()
        val first = compose.onNodeWithContentDescription("12월 27일 사진 1 크게 보기").assertIsDisplayed()
        val second = compose.onNodeWithContentDescription("12월 27일 사진 2 크게 보기").assertIsDisplayed()
        assertEquals(first.fetchSemanticsNode().boundsInRoot.width, second.fetchSemanticsNode().boundsInRoot.width, 1f)
        capture("gallery_mosaic")
        compose.onNodeWithContentDescription("사진 보기 옵션").performClick()
        compose.onNodeWithTag("gallery-layout-ALBUM").assertIsDisplayed().performClick()
        compose.onNodeWithText("사진 그룹").assertIsDisplayed()
        compose.onNodeWithText("겨울 산책").assertIsDisplayed().performClick()
        second.assertDoesNotExist()
        first.performClick()
        compose.onNodeWithText("1 / 1").assertIsDisplayed()
        compose.onNodeWithContentDescription("닫기").performClick()
        compose.onNodeWithContentDescription("사진 보기 옵션").performClick()
        compose.onNodeWithTag("gallery-layout-MONTH").performClick()
        compose.onNodeWithContentDescription("사진 검색").performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("카페")
        first.assertDoesNotExist()
        second.assertIsDisplayed().performClick()
        compose.onNodeWithText("1 / 1").assertIsDisplayed()
        compose.onNodeWithContentDescription("닫기").performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("없는 검색어")
        compose.onNodeWithText("검색 결과가 없어요").assertIsDisplayed()
    }

    @Test fun galleryOrdersCalendarDaysAndEditsOnlyTheVisibleDaysGroups() {
        val earlier = LocalDate.of(2026, 12, 31)
        val newer = earlier.plusDays(1)
        val first = CalendarPhoto("new", newer, "1", "새해 아침")
        val last = CalendarPhoto("old", earlier, "1", "올해 마지막 저녁")
        val album = CalendarAlbum(mapOf(earlier to listOf(last), newer to listOf(first)),
            { com.bettertick.R.drawable.skin_peach_kitten }) { _, _ -> }
        var saved: CalendarPhoto? = null
        val groups = listOf(PhotoGroup("one", earlier, "1", GroupDetails("저녁", "", "meal")),
            PhotoGroup("two", newer, "1", GroupDetails("아침", "", "meal")))
        compose.setContent {
            BetterTickTheme {
                CalendarGallery(album, true, null, null, {}, {}, editsFor = { date ->
                    PhotoEdits(groups.filter { it.date == date }, null, null, { photo, _, group, done ->
                        saved = photo.copy(parentId = group)
                        done()
                    }, { _, _, _ -> }, { _, _ -> }, { _, _, _ -> })
                }, onRemove = {})
            }
        }
        val latest = compose.onNodeWithContentDescription("1월 1일 사진 1 크게 보기")
        latest.assertIsDisplayed().performClick()
        compose.onNodeWithText("1 / 2").assertIsDisplayed()
        compose.onNodeWithContentDescription("새해 아침").performTouchInput { swipeLeft() }
        compose.onNodeWithText("2 / 2").assertIsDisplayed()
        compose.onNodeWithContentDescription("사진 정보 편집").performClick()
        compose.onNodeWithText("아침").assertDoesNotExist()
        compose.onNodeWithText("저녁").performScrollTo().performClick()
        compose.onNodeWithText("저장").performClick()
        compose.runOnIdle { assertEquals(last.copy(parentId = "one"), saved) }
        compose.onNodeWithContentDescription("닫기").performClick()
        latest.assertIsDisplayed()
    }

    @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
    @Test fun photoUploadGuideRequiresConfirmationPerAccountAndAllowsReview() {
        val context = instrumentation.targetContext
        val name = "photo-guide-test-" + java.util.UUID.randomUUID()
        val prefs = context.getSharedPreferences(name, 0)
        val guide = PhotoUploadGuide(prefs, "test-album")
        val date = LocalDate.of(2026, 12, 26)
        val account = mutableStateOf("daydrift@example.com")
        val group = mutableStateOf<PhotoGroup?>(null)
        val album = CalendarAlbum(emptyMap(), { null }) { _, _ -> }
        val skin = ThemeState.styleSkin
        val dark = ThemeState.darkTheme
        val follow = ThemeState.followSystemDark
        val theme = ThemeState.themeName
        val accent = ThemeState.colorThemeAccent
        var picks = 0
        fun add() = compose.onNodeWithText("사진 추가", substring = true).performScrollTo().performClick()
        fun snapshot(label: String) {
            compose.waitForIdle()
            capture("guide_$label")
        }
        try {
            compose.runOnUiThread {
                ThemeState.updateFollowSystemDark(false)
                ThemeState.applyTheme(ThemeState.DARK_THEME_NAME, TickBlue, true)
                ThemeState.applyStyleSkin(StyleSkin.PEACH)
            }
            compose.setContent {
                BetterTickTheme {
                    androidx.compose.material3.ModalBottomSheet(
                        onDismissRequest = {},
                        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
                        containerColor = ThemeState.palette.surface
                    ) {
                        DayPhotoSheet(date, emptyList(), album, account.value, true, null, null,
                            {}, {}, { picks++ }, {}, guide, group = group.value)
                    }
                }
            }
            compose.onNodeWithText("사진 올리기").assertDoesNotExist()
            add()
            compose.onNodeWithText("사진 올리기").assertIsDisplayed()
            compose.onNodeWithText("사진 선택").assertIsDisplayed()
            snapshot("peach")
            compose.onNodeWithText("Daydrift / 2026-12-26 / 사진들").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("취소").assertIsDisplayed().performClick()
            compose.runOnIdle {
                assertEquals(0, picks)
                assertFalse(guide.accepted(account.value))
            }
            add()
            compose.onNodeWithText("사진 선택").performClick()
            compose.runOnIdle {
                assertEquals(1, picks)
                assertTrue(PhotoUploadGuide(prefs, "test-album").accepted(" DAYDRIFT@EXAMPLE.COM "))
                assertFalse(PhotoUploadGuide(prefs, "other-album").accepted(account.value))
            }
            add()
            compose.onNodeWithText("사진 올리기").assertDoesNotExist()
            compose.runOnIdle { assertEquals(2, picks) }
            compose.onNodeWithText("업로드 안내").performScrollTo().performClick()
            compose.onNodeWithText("사진 선택").assertDoesNotExist()
            compose.onNodeWithText("닫기").assertIsDisplayed().performClick()
            compose.runOnIdle {
                assertEquals(2, picks)
                ThemeState.applyTheme("진주색", TickBlue, false)
                ThemeState.applyStyleSkin(StyleSkin.SAGE)
                account.value = "daydrift.calendar@example.com"
                group.value = PhotoGroup("cafe", date, "2", GroupDetails("오후", "", "cafe"))
            }
            compose.onNodeWithText("업로드 안내").performScrollTo().performClick()
            compose.onNodeWithText("닫기").performClick()
            add()
            compose.onNodeWithText("사진 올리기").assertIsDisplayed()
            snapshot("sage")
            compose.onNodeWithText("Daydrift / 2026-12-26 / 사진들 / 오후").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Drive 휴지통", substring = true).performScrollTo().assertIsDisplayed()
            snapshot("group")
            compose.onNodeWithText("취소").assertIsDisplayed().performClick()
            compose.runOnIdle {
                assertEquals(2, picks)
                assertFalse(guide.accepted(account.value))
            }
        } finally {
            context.deleteSharedPreferences(name)
            compose.runOnUiThread {
                ThemeState.applyTheme(theme, accent, dark)
                ThemeState.applyStyleSkin(skin)
                ThemeState.updateFollowSystemDark(follow)
            }
        }
    }

    @Test fun groupDraftSurvivesDriveChangesAndSavesOnlyAsANewGroup() {
        val day = LocalDate.of(2026, 12, 25)
        val group = PhotoGroup("lake", day, "1", GroupDetails("산책", "겨울", "nature"))
        val groups = mutableStateOf(listOf(group))
        val album = CalendarAlbum(emptyMap(), { null }) { _, _ -> }
        val guide = PhotoUploadGuide(instrumentation.targetContext.getSharedPreferences("photo-group-test", 0), "test-album")
        val restore = androidx.compose.ui.test.junit4.StateRestorationTester(compose)
        val skin = ThemeState.styleSkin
        val dark = ThemeState.darkTheme
        val follow = ThemeState.followSystemDark
        val theme = ThemeState.themeName
        val accent = ThemeState.colorThemeAccent
        var copy: GroupDetails? = null
        var selected: String? = null
        try {
            compose.runOnUiThread {
                ThemeState.updateFollowSystemDark(false)
                ThemeState.applyTheme(ThemeState.DARK_THEME_NAME, TickBlue, true)
                ThemeState.applyStyleSkin(StyleSkin.PEACH)
            }
            restore.setContent {
                BetterTickTheme {
                    val edits = PhotoEdits(groups.value, null, null, { _, _, _, _ -> },
                        { original, details, saved ->
                            assertNull(original)
                            copy = details
                            saved(PhotoGroup("new", day, "1", details))
                        }, { _, _ -> fail("stale group") }, { _, _, _ -> })
                    Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                        DayPhotoSheet(day, emptyList(), album, "album@example.com", true, null, null,
                            {}, {}, {}, {}, guide, edits, groups.value.firstOrNull()) { selected = it }
                    }
                }
            }
            compose.onNodeWithContentDescription("그룹 편집").performScrollTo().performClick()
            compose.onAllNodes(hasSetTextAction())[0].performTextReplacement("호숫가")
            compose.onNodeWithContentDescription("하트").performScrollTo().performClick()
            compose.onAllNodes(hasSetTextAction())[1].performScrollTo().performTextReplacement("첫눈이 내린 날")
            restore.emulateSavedInstanceStateRestore()
            compose.onNodeWithText("저장").assertIsEnabled()
            compose.onNodeWithText("그룹 해제").performScrollTo().performClick()
            compose.onNodeWithText("해제").assertIsDisplayed()
            compose.runOnIdle {
                groups.value = listOf(group.copy(version = "2", details = group.details.copy(name = "새 이름")))
            }
            compose.onNodeWithText("저장").assertIsNotEnabled()
            compose.onNodeWithText("해제").assertDoesNotExist()
            compose.onNodeWithText("그룹 해제").assertDoesNotExist()
            compose.onNodeWithText("호숫가").assertExists()
            compose.onNodeWithText("첫눈이 내린 날").assertExists()
            val saveCopy = compose.onNodeWithText("새 그룹으로 저장")
            compose.onNodeWithText("그룹이 바뀌었어요.", substring = true).assertIsDisplayed()
            saveCopy.assertIsDisplayed()
            capture("draft_dark")
            compose.runOnIdle {
                ThemeState.applyTheme("진주색", TickBlue, false)
                ThemeState.applyStyleSkin(StyleSkin.SAGE)
                groups.value = emptyList()
            }
            restore.emulateSavedInstanceStateRestore()
            compose.onNodeWithText("저장").assertIsNotEnabled()
            compose.onNodeWithContentDescription("하트").assertIsSelected()
            compose.onNodeWithText("첫눈이 내린 날").assertExists()
            compose.onNodeWithText("그룹이 사라졌어요.", substring = true).assertIsDisplayed()
            saveCopy.assertIsDisplayed()
            capture("draft_light")
            saveCopy.performClick()
            compose.runOnIdle {
                assertEquals(GroupDetails("호숫가", "첫눈이 내린 날", "heart"), copy)
                assertEquals("new", selected)
            }
        } finally {
            compose.runOnUiThread {
                ThemeState.applyTheme(theme, accent, dark)
                ThemeState.applyStyleSkin(skin)
                ThemeState.updateFollowSystemDark(follow)
            }
        }
    }

    @Test fun retiredPhotoGroupExplainsHowToSaveTheCaption() {
        val photo = CalendarPhoto("morning", LocalDate.of(2026, 12, 25), "1", parentId = "bread")
        val groups = mutableStateOf(listOf(PhotoGroup("bread", photo.date, "1", GroupDetails("빵집", "", "cafe"))))
        var saved = false
        compose.setContent {
            BetterTickTheme {
                val edits = PhotoEdits(groups.value, null, null, { _, text, id, done ->
                    assertNull(id)
                    assertEquals("아침 산책", text)
                    saved = true
                    done()
                }, { _, _, _ -> }, { _, _ -> }, { _, _, _ -> })
                PhotoViewer(listOf(photo), 0, { com.bettertick.R.drawable.skin_peach_kitten }, {}, {}, { edits })
            }
        }
        compose.onNodeWithContentDescription("사진 정보 편집").performClick()
        compose.onNode(hasSetTextAction()).performTextReplacement("아침 산책")
        compose.runOnIdle { groups.value = emptyList() }
        compose.onNodeWithText("저장").assertIsNotEnabled()
        compose.onNodeWithText("다시 선택", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("그룹 없음").performScrollTo().performClick()
        compose.onNodeWithText("다시 선택", substring = true).assertDoesNotExist()
        compose.onNodeWithText("저장").assertIsEnabled().performClick()
        compose.runOnIdle { assertTrue(saved) }
    }

    @Test fun photoGroupsSupportLargeTextAndMultipleSelections() {
        val day = LocalDate.of(2026, 12, 25)
        val photos = listOf(CalendarPhoto("first", day, "1"), CalendarPhoto("next", day, "1"))
        val album = CalendarAlbum(mapOf(day to photos), { com.bettertick.R.drawable.skin_peach_kitten }) { _, _ -> }
        val groups = mutableStateOf(emptyList<PhotoGroup>())
        val selected = mutableStateOf<String?>(null)
        val guide = PhotoUploadGuide(instrumentation.targetContext.getSharedPreferences("photo-group-test", 0), "test-album")
        var moved = emptySet<String>()
        compose.setContent {
            val large = Density(LocalDensity.current.density, fontScale = 2f)
            androidx.compose.runtime.CompositionLocalProvider(LocalDensity provides large) {
                BetterTickTheme {
                    val edits = PhotoEdits(groups.value, null, null, { _, _, _, _ -> },
                        { _, details, saved ->
                            val group = PhotoGroup("cafe", day, "1", details)
                            groups.value = listOf(group)
                            saved(group)
                        }, { _, _ -> }, { _, ids, saved -> moved = ids; saved() })
                    Box(Modifier.widthIn(max = 320.dp).fillMaxSize()) {
                        DayPhotoSheet(day, photos, album, "daydrift@example.com", true, null, null,
                            {}, {}, {}, {}, guide, edits, groups.value.find { it.id == selected.value }) { selected.value = it }
                    }
                }
            }
        }
        compose.onNodeWithText("새 그룹").performClick()
        compose.onNodeWithText("저장").assertIsNotEnabled()
        compose.onAllNodes(hasSetTextAction())[0].performTextReplacement("카페 산책")
        compose.onNodeWithContentDescription("카페").performScrollTo().performClick().assertIsSelected()
        compose.onAllNodes(hasSetTextAction())[1].performScrollTo().performTextReplacement("빵이 맛있는 곳")
        compose.onNodeWithText("저장").assertIsDisplayed().performClick()
        compose.runOnIdle {
            assertEquals(GroupDetails("카페 산책", "빵이 맛있는 곳", "cafe"), groups.value.single().details)
            assertEquals("cafe", selected.value)
        }
        compose.onNodeWithText("이 날짜의 사진 묶기").performScrollTo().performClick()
        compose.onNodeWithContentDescription("사진 1").performClick()
        compose.onNodeWithContentDescription("사진 2").performClick()
        compose.onNodeWithText("저장").performClick()
        compose.runOnIdle { assertEquals(setOf("first", "next"), moved) }
    }

    @Test fun calendarPhotoCaptureStaysLocalAndLeavesSourceUnchanged() {
        val context = instrumentation.targetContext
        val resolver = context.contentResolver
        val root = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File.createTempFile("capture-", ".jpg", root)
        try {
            val bitmap = Bitmap.createBitmap(96, 72, Bitmap.Config.ARGB_8888)
            try {
                bitmap.eraseColor(android.graphics.Color.BLUE)
                file.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it)) }
            } finally {
                bitmap.recycle()
            }
            val uri = androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
            // FileProvider exposes no DATE_TAKEN. The new file's modification time must be ignored.
            assertNull(com.bettertick.ui.screens.calendar.photos.readPhotoCapture(resolver, uri))
            android.media.ExifInterface(file.path).apply {
                setAttribute(android.media.ExifInterface.TAG_DATETIME_ORIGINAL, "2025:03:08 14:27:00")
                // Synthetic Seoul city centre, 37.5665 N, 126.9780 E, as EXIF degree/minute/second rationals.
                setAttribute(android.media.ExifInterface.TAG_GPS_LATITUDE_REF, "N")
                setAttribute(android.media.ExifInterface.TAG_GPS_LATITUDE, "37/1,33/1,594/10")
                setAttribute(android.media.ExifInterface.TAG_GPS_LONGITUDE_REF, "E")
                setAttribute(android.media.ExifInterface.TAG_GPS_LONGITUDE, "126/1,58/1,408/10")
                saveAttributes()
            }
            val source = file.readBytes()
            assertNull(com.bettertick.ui.screens.calendar.photos.readPhotoCapture(resolver, android.net.Uri.fromFile(file)))
            val capture = com.bettertick.ui.screens.calendar.photos.readPhotoCapture(resolver, uri)
            assertEquals(java.time.LocalDateTime.of(2025, 3, 8, 14, 27), capture?.takenAt)
            assertTrue(capture?.area.orEmpty().contains("서울"))

            val jpeg = calendarJpeg(resolver, uri)
            assertArrayEquals(source, file.readBytes())
            val upload = jpeg.inputStream().use { android.media.ExifInterface(it) }
            assertNull(upload.getAttribute(android.media.ExifInterface.TAG_DATETIME_ORIGINAL))
            assertNull(upload.getAttribute(android.media.ExifInterface.TAG_DATETIME))
            assertNull(upload.getAttribute(android.media.ExifInterface.TAG_GPS_LATITUDE))
            assertNull(upload.getAttribute(android.media.ExifInterface.TAG_GPS_LONGITUDE))
            assertFalse(upload.getLatLong(FloatArray(2)))
        } finally {
            file.delete()
        }
    }

    @Test fun calendarPhotoImportKeepsTheSourceAndBoundsTheJpeg() {
        val context = instrumentation.targetContext
        val root = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File.createTempFile("sample-", ".png", root)
        try {
            val bitmap = Bitmap.createBitmap(2560, 1280, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(android.graphics.Color.TRANSPARENT)
            file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
            val source = file.readBytes()
            val uri = androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
            val result = calendarJpeg(context.contentResolver, uri)
            assertArrayEquals(source, file.readBytes())
            val image = android.graphics.BitmapFactory.decodeByteArray(result, 0, result.size)
            assertEquals(2048, image.width)
            assertEquals(1024, image.height)
            assertTrue(android.graphics.Color.red(image.getPixel(0, 0)) >= 250)
            image.recycle()
        } finally {
            file.delete()
        }
    }

    @Test fun driveCacheSkipsRepeatRequestsAndRejectsInvalidatedResponses() {
        val context = instrumentation.targetContext
        val name = "usage-test-" + java.util.UUID.randomUUID()
        val prefs = context.getSharedPreferences(name, 0)
        var now = 1_800_000_000_000L
        fun screen(album: String = "A", email: String = "daydrift@example.com") =
            DriveStorageCache(prefs, album, email) { now }
        val total = DriveStorage(25_000_000_000L, null, null)
        val photos = DaydriftUsage(5_000_000_000L, 4, 234)
        val complete = total.copy(daydrift = photos)
        try {
            val first = screen()
            assertTrue(first.beginRefresh(false))
            first.showTotal(total)
            assertEquals(total, first.storage)
            assertNull(screen().storage)
            first.complete(total, photos)
            val second = screen(email = " DAYDRIFT@example.com ")
            assertEquals(complete, second.storage)
            assertFalse(second.beginRefresh(false))
            assertTrue(second.beginRefresh(true))
            assertNull(screen(album = "B").storage)
            assertNull(screen(email = "other@example.com").storage)
            assertFalse(prefs.all.toString().contains("@"))
            now += 599_999L
            assertFalse(second.beginRefresh(false))
            now++
            assertTrue(second.beginRefresh(false))
            second.showTotal(DriveStorage(10, 50, 5))
            assertEquals(complete, second.storage)
            assertEquals(complete, screen().storage)
            first.invalidate()
            second.complete(total, photos)
            assertNull(second.storage)
            assertTrue(second.beginRefresh(false))
            second.complete(total, photos)
            first.reconcile(4)
            assertFalse(screen().beginRefresh(false))
            first.reconcile(3)
            assertNull(screen().storage)
            first.beginRefresh(false)
            first.complete(total, DaydriftUsage(0, 0, 0))
            assertFalse(screen().beginRefresh(false))
            now--
            assertTrue(screen().beginRefresh(false))
        } finally {
            context.deleteSharedPreferences(name)
        }
    }

    @Test fun driveStorageShowsGoogleTotalAndDriveFilesSeparately() {
        val gb = 1024L * 1024 * 1024
        val storage = DriveStorage(9 * gb, 15 * gb, 4 * gb, DaydriftUsage(gb / 2, 20, gb / 8))
        var refreshes = 0
        compose.setContent {
            val large = Density(LocalDensity.current.density, fontScale = 2f)
            androidx.compose.runtime.CompositionLocalProvider(LocalDensity provides large) {
                BetterTickTheme {
                    Box(Modifier.widthIn(max = 320.dp)) {
                        DriveStorageContent(storage, false, null, null) { refreshes++ }
                    }
                }
            }
        }
        compose.onNodeWithText("9 GB / 15 GB").assertIsDisplayed()
        compose.onNodeWithText("60%").assertIsDisplayed()
        compose.onNodeWithText("Drive 파일").assertIsDisplayed()
        compose.onNodeWithText("4 GB").assertIsDisplayed()
        compose.onNodeWithText("Daydrift 사진 20장").assertIsDisplayed()
        compose.onNodeWithText("512 MB").assertIsDisplayed()
        compose.onNodeWithText("휴지통 128 MB 포함").assertIsDisplayed()
        compose.onNodeWithContentDescription("저장용량 새로고침").performClick()
        compose.runOnIdle { assertEquals(1, refreshes) }
    }

    @Test fun accountShowsDaydriftUsageAndRetriesWithoutLosingTheQuota() {
        val skin = ThemeState.styleSkin
        val dark = ThemeState.darkTheme
        val follow = ThemeState.followSystemDark
        val theme = ThemeState.themeName
        val accent = ThemeState.colorThemeAccent
        val mb = 1024L * 1024
        val quota = DriveStorage(242360 * mb, 5L * 1024 * 1024 * mb, 14561 * mb)
        val context = instrumentation.targetContext
        val name = "usage-screen-" + java.util.UUID.randomUUID()
        fun cache() = DriveStorageCache(context.getSharedPreferences(name, 0), "A", "daydrift.calendar@example.com")
        cache().complete(quota, DaydriftUsage(128 * mb, 42, 0))
        val cache = cache()
        val loading = mutableStateOf(cache.beginRefresh(false))
        val error = mutableStateOf<String?>(null)
        var refreshed = false
        fun snapshot(label: String) {
            compose.onRoot().captureToImage()
            capture("storage_$label")
        }
        fun show(text: String, substring: Boolean = false) =
            compose.onNodeWithText(text, substring = substring).performScrollTo().assertIsDisplayed()
        try {
            compose.runOnUiThread {
                ThemeState.updateFollowSystemDark(false)
                ThemeState.applyTheme(ThemeState.DARK_THEME_NAME, TickBlue, true)
                ThemeState.applyStyleSkin(StyleSkin.PEACH)
            }
            compose.setContent {
                BetterTickTheme {
                    Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                        com.bettertick.ui.screens.more.AccountScreen(
                            displayName = "서하늘", email = "daydrift.calendar@example.com", photoUrl = null,
                            isGoogleUser = true, onBack = {}, onRename = { false }, onSignOutAll = {},
                            onDeleteAccount = { error("unexpected delete") },
                            driveStorage = {
                                DriveStorageContent(cache.storage, loading.value, error.value, null) {
                                    refreshed = true
                                    loading.value = cache.beginRefresh(true)
                                }
                            }
                        )
                    }
                }
            }
            show("이메일")
            show("daydrift.calendar@example.com")
            show("128 MB")
            compose.onNodeWithText("Daydrift 사진 42장").assertIsDisplayed()
            compose.onNodeWithText("5%").assertIsDisplayed()
            snapshot("peach")
            compose.onNodeWithContentDescription("저장용량 새로고침").performScrollTo().assertIsEnabled().performClick()
            compose.runOnIdle {
                assertTrue(loading.value)
                cache.showTotal(DriveStorage(0, null, null))
            }
            compose.onNodeWithText("계산 중…").assertDoesNotExist()
            show("128 MB")
            show("14.22 GB")
            snapshot("warm")
            compose.runOnUiThread { loading.value = false; error.value = "offline" }
            show("최근 확인한 용량이에요.", substring = true)
            show("128 MB")
            snapshot("offline")
            compose.runOnUiThread {
                ThemeState.applyTheme("진주색", TickBlue, false)
                ThemeState.applyStyleSkin(StyleSkin.SAGE)
                error.value = null
                cache.complete(quota, DaydriftUsage(128 * mb, 37, 24 * mb))
            }
            show("휴지통 24 MB 포함")
            snapshot("sage")
            compose.runOnUiThread {
                refreshed = false
                cache.invalidate()
                loading.value = cache.beginRefresh(false)
                cache.showTotal(quota)
            }
            show("계산 중…")
            compose.onNodeWithText("0 B").assertDoesNotExist()
            compose.runOnUiThread { loading.value = false }
            show("다시 시도").performClick()
            compose.runOnIdle {
                assertTrue(refreshed)
                cache.showTotal(quota)
                loading.value = false
            }
            show("14.22 GB")
            show("다시 시도")
            snapshot("retry")
            compose.runOnUiThread {
                ThemeState.applyTheme(ThemeState.DARK_THEME_NAME, TickBlue, true)
                ThemeState.applyStyleSkin(StyleSkin.LAVENDER)
                cache.complete(DriveStorage(9 * mb, null, null), DaydriftUsage(0, 0, 0))
            }
            show("0 B")
            compose.onNodeWithText("Daydrift 사진 0장").assertIsDisplayed()
            compose.onNodeWithText("한도 정보 없음", substring = true).assertIsDisplayed()
            snapshot("empty")
        } finally {
            context.deleteSharedPreferences(name)
            compose.runOnUiThread {
                ThemeState.applyTheme(theme, accent, dark)
                ThemeState.applyStyleSkin(skin)
                ThemeState.updateFollowSystemDark(follow)
            }
        }
    }

    @Test fun selectedDayKeepsDateAndClockLabelsReadableWithLargeText() {
        val day = LocalDate.of(2026, 12, 21)
        val start = day.atTime(10, 0).atZone(ZoneId.systemDefault()).toInstant()
        val task = Task(id = "clock", title = "주간", dueDate = Timestamp(Date.from(start)), durationMinutes = 480)
        val selected = mutableStateOf(day)
        var opened = false
        compose.setContent {
            val large = Density(LocalDensity.current.density, fontScale = 2f)
            androidx.compose.runtime.CompositionLocalProvider(LocalDensity provides large) {
                BetterTickTheme {
                    SelectedDatePanel(listOf(task), selected.value, {}, {},
                        Modifier.widthIn(max = 320.dp).fillMaxSize(), onShowMonth = {}, onShowDay = { opened = true })
                }
            }
        }
        fun layout(label: String): TextLayoutResult {
            val results = mutableListOf<TextLayoutResult>()
            compose.onNodeWithText(label, useUnmergedTree = true)
                .assertIsDisplayed().performSemanticsAction(SemanticsActions.GetTextLayoutResult) { read ->
                    assertTrue(read(results))
                }
            return results.single().also {
                assertFalse("Ellipsis in $label", it.isLineEllipsized(0))
                assertTrue("Clipped $label", it.getLineRight(0) <= it.size.width + 1f)
            }
        }
        compose.onNodeWithText("12월 21일 월요일").assertIsDisplayed()
        assertEquals(1, layout("21일").lineCount)
        compose.onNodeWithText("12월 21일", useUnmergedTree = true).assertDoesNotExist()
        assertEquals(1, layout("월요일").lineCount)
        val prefs = com.bettertick.ui.theme.AppPrefs
        val from = prefs.formatTime(java.time.LocalTime.of(10, 0))
        val to = prefs.formatTime(java.time.LocalTime.of(18, 0))
        assertEquals(1, layout("$from -").lineCount)
        assertEquals(1, layout(to).lineCount)
        fun bottom(text: String) = compose.onNodeWithText(text, useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot.bottom
        assertTrue("List name cuts across time range", bottom("기본함") >= bottom(to) - 2f)
        val today = LocalDate.now()
        compose.runOnIdle { selected.value = today }
        val label = today.format(java.time.format.DateTimeFormatter.ofPattern("M월 d일 EEEE", java.util.Locale.KOREAN))
        compose.onNodeWithText(label).assertIsDisplayed()
        assertEquals(1, layout("${today.dayOfMonth}일").lineCount)
        assertEquals(1, layout(label.substringAfterLast(' ')).lineCount)
        layout("오늘")
        compose.onNodeWithText("월 보기").assertDoesNotExist()
        compose.onNodeWithContentDescription("하루 일정 펼치기").assertIsDisplayed().performClick()
        compose.runOnIdle { assertTrue(opened) }
    }

    @Test fun photosAndArrowExpandAgendaAndHorizontalSwipesChangeOneDay() {
        val start = LocalDate.of(2026, 12, 31)
        val selected = mutableStateOf(start.minusDays(1))
        val photos = List(7) { CalendarPhoto("thumb-$it", start, "1") }
        var opened: String? = null
        val byDay = mapOf(start to photos) + (1L..2L).associate { offset ->
            val day = start.minusDays(offset)
            day to List(3) { CalendarPhoto("short-$day-$it", day, "1") }
        }
        val album = CalendarAlbum(byDay, { com.bettertick.R.drawable.skin_peach_kitten }) { _, id ->
            opened = id
        }
        val december = java.time.YearMonth.from(start)
        val lookup = TaskDateLookup(emptyMap())
        compose.setContent {
            androidx.compose.runtime.CompositionLocalProvider(LocalCalendarAlbum provides album) {
                BetterTickTheme {
                    MonthWithAgenda(listOf(december, december.plusMonths(1)), selected.value,
                        { december }, lookup, {}, {}, { fail("Unexpected month change") }, Modifier.fillMaxSize(),
                        onDaySwiped = { selected.value = it }) { date, reveal, layer ->
                        Column(Modifier.fillMaxSize().expandMonthOnDrag(reveal)) {
                            DragAwareWeekStrip(layer, com.bettertick.ui.screens.calendar.components.weekContaining(date),
                                start, date, lookup, null, null, {}, { _, _ -> })
                            SelectedDatePanel(listOf(Task(id = date.toString(), title = "계획 ${date.dayOfMonth}")),
                                date, {}, {}, Modifier.weight(1f).fillMaxWidth().testTag("day"),
                                today = start, headingModifier = Modifier.expandDayOnDrag(reveal),
                                onShowDay = reveal.day::showDay, onShowMonth = reveal::expand,
                                onShowWeek = if (reveal.day.full) reveal.day::showWeek else null)
                        }
                    }
                }
            }
        }
        fun returnToWeek() {
            val actions = compose.onNodeWithText("12월 31일 목요일")
                .fetchSemanticsNode().config[SemanticsActions.CustomActions]
            compose.runOnIdle { assertTrue(actions.single { it.label == "주 보기" }.action()) }
        }
        val arrow = compose.onNodeWithContentDescription("하루 일정 펼치기")
        // The week remains visible. Three fitting thumbnails should allow both day swipes.
        fun swipePhotos(day: Int, left: Boolean) {
            val photo = compose.onNodeWithContentDescription("12월 ${day}일 사진 2 크게 보기")
            val center = photo.assertIsDisplayed().fetchSemanticsNode().boundsInRoot.center
            compose.onRoot().performTouchInput {
                swipe(center, Offset(width * (if (left) .02f else .95f), center.y))
            }
            arrow.assertIsDisplayed()
            compose.runOnIdle { assertNull(opened) }
        }
        capture("calendar_short_strip")
        swipePhotos(30, left = false)
        compose.runOnIdle { assertEquals(start.minusDays(2), selected.value) }
        swipePhotos(29, left = true)
        compose.runOnIdle { assertEquals(start.minusDays(1), selected.value) }
        swipePhotos(30, left = true)
        compose.runOnIdle { assertEquals(start, selected.value) }
        val first = compose.onNodeWithContentDescription("12월 31일 사진 1 크게 보기")
        first.performClick()
        compose.runOnIdle { assertEquals("thumb-0", opened) }
        val center = first.fetchSemanticsNode().boundsInRoot.center
        val unit = compose.activity.resources.displayMetrics.density
        compose.onRoot().performTouchInput { down(center); moveBy(Offset(0f, -82 * unit)); up() }
        returnToWeek()
        arrow.assertIsDisplayed().performClick()
        arrow.assertDoesNotExist()
        val photoY = first.fetchSemanticsNode().boundsInRoot.center.y
        compose.onRoot().performTouchInput { swipe(Offset(width * .8f, photoY), Offset(width * .2f, photoY)) }
        compose.runOnIdle { assertEquals(start, selected.value) }
        val taskY = compose.onNodeWithText("계획 31").fetchSemanticsNode().boundsInRoot.center.y
        compose.onRoot().performTouchInput { swipe(Offset(width * .8f, taskY), Offset(width * .2f, taskY)) }
        compose.onNodeWithContentDescription("삭제").assertIsDisplayed()
        compose.onRoot().performTouchInput { swipe(Offset(width * .06f, taskY), Offset(width * .96f, taskY)) }
        compose.onNodeWithContentDescription("완료").assertIsDisplayed()
        compose.runOnIdle { assertEquals(start, selected.value) }
        val dateY = compose.onNodeWithText("12월 31일 목요일").fetchSemanticsNode().boundsInRoot.center.y
        compose.onRoot().performTouchInput { swipe(Offset(width * .65f, dateY), Offset(width * .05f, dateY)) }
        compose.onNodeWithText("1월 1일 금요일").assertIsDisplayed()
        compose.onNodeWithText("계획 1").assertIsDisplayed()
        arrow.assertDoesNotExist()
        compose.onRoot().performTouchInput { swipe(Offset(width * .05f, dateY), Offset(width * .65f, dateY)) }
        compose.onNodeWithText("12월 31일 목요일").assertIsDisplayed()
        returnToWeek()
        arrow.assertIsDisplayed()
    }

    @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
    @Test fun openingFebruaryKeepsTheRequestedMonthUntilTheCalendarMoves() {
        val february = java.time.YearMonth.of(2026, 2)
        val months = (-2L..6L).map(february::plusMonths)
        val lookup = TaskDateLookup(emptyMap())
        val visible = mutableStateOf<java.time.YearMonth?>(null)
        val anchor = mutableStateOf<LocalDate?>(february.atDay(26))
        val skin = ThemeState.styleSkin
        val dark = ThemeState.darkTheme
        val follow = ThemeState.followSystemDark
        val theme = ThemeState.themeName
        val accent = ThemeState.colorThemeAccent
        try {
            compose.runOnUiThread {
                ThemeState.updateFollowSystemDark(false)
                ThemeState.applyTheme(ThemeState.DARK_THEME_NAME, TickBlue, true)
                ThemeState.applyStyleSkin(StyleSkin.LAVENDER)
            }
            compose.setContent {
                BetterTickTheme {
                    val month = visible.value ?: february
                    Column(Modifier.fillMaxSize().background(ThemeState.palette.background)
                        .statusBarsPadding().navigationBarsPadding()) {
                        androidx.compose.material3.TopAppBar(
                            modifier = Modifier.skinHeader(),
                            windowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
                            colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                                containerColor = androidx.compose.ui.graphics.Color.Transparent),
                            title = { PlannerTitle("${month.monthValue}월", year = month.year) },
                            actions = {
                                com.bettertick.ui.screens.calendar.CalendarHeaderActions(february.atDay(26), {}, {}, {})
                            }
                        )
                        com.bettertick.ui.screens.calendar.components.CalendarWeekdays()
                        androidx.compose.runtime.key(anchor.value) {
                            com.bettertick.ui.screens.calendar.components.ScrollableMonthCalendar(
                                months, null, lookup, february, { fail("unexpected day selection") }, { visible.value = it },
                                Modifier.fillMaxWidth().weight(1f).testTag("months"), initialDate = anchor.value
                            )
                        }
                    }
                }
            }
            val calendar = compose.onNodeWithTag("months")
            fun check(stage: String, expected: java.time.YearMonth) = compose.runOnIdle {
                assertEquals(stage, expected, visible.value)
            }
            check("opened from Feb 26", february)
            capture("opening_dark")
            calendar.performTouchInput { swipeLeft() }
            check("forward", february.plusMonths(1))
            calendar.performTouchInput { swipeRight() }
            check("back to cached February", february)
            compose.runOnIdle {
                ThemeState.applyTheme("진주색", TickBlue, false)
                ThemeState.applyStyleSkin(StyleSkin.SAGE)
                visible.value = null
                anchor.value = null
            }
            check("opened from month start", february)
            capture("opening_light")
            calendar.performTouchInput { swipeUp() }
            compose.runOnIdle { assertTrue(requireNotNull(visible.value) > february) }
        } finally {
            compose.runOnUiThread {
                ThemeState.applyTheme(theme, accent, dark)
                ThemeState.applyStyleSkin(skin)
                ThemeState.updateFollowSystemDark(follow)
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun PlannerTabs(selected: String, onTap: (String) -> Unit) {
        val tabs = listOf("할 일" to BottomNavItem.Tasks.icon, "달력" to BottomNavItem.Calendar.icon,
            "일기" to BottomNavItem.Diary.icon, "근무자용" to com.bettertick.ui.screens.custom.customTabIcon("work"),
            "설정" to BottomNavItem.More.icon)
        androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth().background(ThemeState.palette.surface)
            .navigationBarsPadding()) {
            for ((label, icon) in tabs) {
                BottomNavTab(Modifier.weight(1f).testTag("planner-$label"), icon, label,
                    label == selected, ThemeState.accentColor) { onTap(label) }
            }
        }
    }

    @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
    @Test fun diaryStampsKeepDateAndTabControlsAccessibleAcrossSkins() {
        val month = java.time.YearMonth.of(2031, 6)
        val weeks = (0L..34L).map(month.atDay(1)::plusDays).chunked(7)
        val entries = mapOf(2 to "책방", 5 to "수영", 9 to "장보기", 14 to "전시회", 17 to "산책",
            20 to "요가", 22 to "피크닉", 25 to "독서", 26 to "운동", 28 to "영화")
        val lookup = TaskDateLookup(entries.entries.associate { (number, title) ->
            val day = month.atDay(number)
            day to listOf(Task(id = "plan-$number", title = title,
                dueDate = Timestamp(Date.from(day.atStartOfDay(ZoneId.systemDefault()).toInstant()))))
        })
        var tabTapped = ""
        val selected = mutableStateOf(month.atDay(17))
        val today = month.atDay(8)
        val skin = ThemeState.styleSkin
        val dark = ThemeState.darkTheme
        val follow = ThemeState.followSystemDark
        val theme = ThemeState.themeName
        val accent = ThemeState.colorThemeAccent
        try {
            compose.runOnUiThread {
                ThemeState.updateFollowSystemDark(false)
                ThemeState.applyTheme(ThemeState.DARK_THEME_NAME, TickBlue, true)
                ThemeState.applyStyleSkin(StyleSkin.LAVENDER)
            }
            compose.setContent {
                BetterTickTheme {
                    Column(Modifier.fillMaxSize().background(ThemeState.palette.background)
                        .statusBarsPadding().navigationBarsPadding()) {
                        androidx.compose.material3.TopAppBar(
                            modifier = Modifier.skinHeader().testTag("planner-header"),
                            windowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
                            colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                                containerColor = androidx.compose.ui.graphics.Color.Transparent),
                            title = { PlannerTitle("${month.monthValue}월", year = month.year) },
                            actions = {
                                com.bettertick.ui.screens.calendar.CalendarHeaderActions(today, {}, {}, {})
                            }
                        )
                        com.bettertick.ui.screens.calendar.components.CalendarWeekdays()
                        Box(Modifier.fillMaxWidth().weight(1f)) {
                            com.bettertick.ui.screens.calendar.photos.CalendarPhotoHost(false, {}, {}, photos = {}) {
                                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                                    weeks.forEachIndexed { index, week ->
                                        WeekRow(week, index, weeks, today, selected.value, lookup, { selected.value = it },
                                            height = 96.dp)
                                    }
                                }
                            }
                            Box(Modifier.fillMaxSize().padding(16.dp)) {
                                com.bettertick.ui.navigation.CalendarLeaveButton(
                                    Modifier.align(androidx.compose.ui.Alignment.BottomStart)) {}
                                com.bettertick.ui.navigation.CalendarAddButtons(selected.value, {}, {},
                                    Modifier.align(androidx.compose.ui.Alignment.BottomEnd))
                            }
                        }
                        PlannerTabs("달력") { tabTapped = it }
                    }
                }
            }
            fun capturePlanner(name: String, expectedSkin: StyleSkin, darkMode: Boolean) {
                val bar = compose.onNodeWithTag("planner-header").fetchSemanticsNode().boundsInWindow
                val inset = 6 * compose.activity.resources.displayMetrics.density
                awaitSurfaceColor((bar.left + inset).toInt(), bar.center.y.toInt(),
                    expectedSkin.palette(darkMode).surfaceVariant.toArgb())
                capture(name)
            }
            compose.onNodeWithTag("planner-달력").assertIsSelected()
            compose.onNodeWithText("17").assertIsSelected()
            capturePlanner("planner_lavender", StyleSkin.LAVENDER, true)
            compose.runOnUiThread { ThemeState.applyStyleSkin(StyleSkin.PEACH) }
            compose.onNodeWithTag("planner-근무자용").assertIsNotSelected().performClick()
            compose.runOnIdle { assertEquals("근무자용", tabTapped) }
            compose.onNodeWithText("14").performClick().assertIsSelected()
            capturePlanner("planner_peach_dark", StyleSkin.PEACH, true)
            compose.runOnUiThread { ThemeState.applyTheme("진주색", TickBlue, false) }
            compose.onNodeWithText("14").assertIsSelected()
            capturePlanner("planner_peach_light", StyleSkin.PEACH, false)
            compose.runOnUiThread { ThemeState.applyStyleSkin(StyleSkin.SAGE) }
            compose.onNodeWithTag("planner-달력").assertIsSelected()
            compose.onNodeWithText("8").performClick().assertIsSelected()
            capturePlanner("planner_sage", StyleSkin.SAGE, false)
            for (choice in listOf(StyleSkin.OCEAN, StyleSkin.MAPLE)) {
                compose.runOnUiThread { ThemeState.applyStyleSkin(choice) }
                capturePlanner("planner_" + choice.key + "_light", choice, false)
            }
            compose.runOnUiThread { ThemeState.applyTheme(ThemeState.DARK_THEME_NAME, TickBlue, true) }
            for (choice in listOf(StyleSkin.MAPLE, StyleSkin.OCEAN)) {
                compose.runOnUiThread { ThemeState.applyStyleSkin(choice) }
                capturePlanner("planner_" + choice.key + "_dark", choice, true)
            }
        } finally {
            compose.runOnUiThread {
                ThemeState.applyTheme(theme, accent, dark)
                ThemeState.applyStyleSkin(skin)
                ThemeState.updateFollowSystemDark(follow)
            }
        }
    }

    @Test fun monthSwipesFollowTheVisibleMonthAcrossNewYear() {
        val december = java.time.YearMonth.of(2026, 12)
        val months = (-3L..5L).map(december::plusMonths)
        val lookup = TaskDateLookup(emptyMap())
        var visible: java.time.YearMonth? = null
        compose.setContent {
            BetterTickTheme {
                com.bettertick.ui.screens.calendar.components.ScrollableMonthCalendar(
                    months, null, lookup, december, { fail("Swipe picked a day") }, { visible = it },
                    Modifier.fillMaxWidth().size(320.dp).testTag("months")
                )
            }
        }
        val calendar = compose.onNodeWithTag("months")
        fun check(expected: java.time.YearMonth) = compose.runOnIdle { assertEquals(expected, visible) }
        check(december)
        calendar.performTouchInput { swipeLeft() }
        check(december.plusMonths(1))
        calendar.performTouchInput { swipeRight() }
        check(december)
        calendar.performTouchInput { swipeUp() }
        val scrolled = compose.runOnIdle { requireNotNull(visible) }
        assertTrue(scrolled > december)
        calendar.performTouchInput { swipeRight() }
        check(scrolled.minusMonths(1))
    }

    @Test fun dateHeadingTracksFingerAndReturnsToWeekBeforeMonth() {
        val friday = LocalDate.of(2026, 12, 25)
        val week = (0L..6L).map(friday.minusDays(5)::plusDays)
        val month = java.time.YearMonth.from(friday)
        val tasks = List(32) { Task(id = "day-$it", title = "항목 $it") }
        val lookup = TaskDateLookup(mapOf(friday to tasks))
        val today = mutableStateOf(friday)
        val selected = mutableStateOf<LocalDate?>(friday)
        compose.setContent {
            BetterTickTheme {
                MonthWithAgenda(
                    listOf(month), selected.value, { month }, lookup, {}, {},
                    onExpanded = { selected.value = null }, modifier = Modifier.fillMaxSize()
                ) { date, reveal, layer ->
                    Column(Modifier.fillMaxSize().expandMonthOnDrag(reveal)) {
                        DragAwareWeekStrip(layer, week, today.value, date, lookup, null, null, {}, { _, _ -> })
                        SelectedDatePanel(tasks, date, {}, {},
                            Modifier.fillMaxWidth().weight(1f).then(with(reveal) { Modifier.agendaLayer() }).testTag("agenda"),
                            today = today.value, headingModifier = Modifier.expandDayOnDrag(reveal),
                            onShowWeek = if (reveal.day.full) reveal.day::showWeek else null,
                            onShowDay = reveal.day::showDay, onShowMonth = reveal::expand)
                    }
                }
            }
        }
        val root = compose.onRoot()
        val unit = compose.activity.resources.displayMetrics.density
        fun heading() = compose.onNodeWithText("12월 25일 금요일").fetchSemanticsNode().boundsInRoot
        val resting = heading()
        val panel = compose.onNodeWithTag("agenda")
        val shortHeight = panel.fetchSemanticsNode().boundsInRoot.height
        for ((offset, label) in listOf("그제", "어제", "오늘", "내일", "모레").withIndex()) {
            compose.runOnIdle { today.value = friday.plusDays(2L - offset) }
            // At large font scales the badge sits inside the single TalkBack date heading.
            compose.onNodeWithText(label, useUnmergedTree = true).assertIsDisplayed()
        }
        compose.runOnIdle { today.value = friday }
        fun drag(y: Float) = root.performTouchInput { moveBy(Offset(0f, y * unit)) }
        fun lift() = root.performTouchInput { up() }
        fun start() {
            val point = heading().center
            root.performTouchInput { down(point) }
        }
        start()
        drag(-24f)
        lift()
        assertEquals(resting.top, heading().top, 2f)
        start()
        drag(-64f)
        val held = heading().top
        assertTrue(held in resting.top - 65f * unit..resting.top - 44f * unit)
        compose.mainClock.advanceTimeBy(350)
        assertEquals(held, heading().top, 2f)
        drag(14f)
        assertEquals(held + 14f * unit, heading().top, 2f)
        drag(-28f)
        lift()
        compose.onNodeWithText("주 보기").assertDoesNotExist()
        val full = heading().top
        assertTrue(resting.top - full > 100f * unit)
        assertEquals(resting.top - full, panel.fetchSemanticsNode().boundsInRoot.height - shortHeight, 2f)
        start()
        drag(64f)
        assertTrue(heading().top in full + 44f * unit..full + 65f * unit)
        drag(140f)
        lift()
        compose.onNodeWithContentDescription("하루 일정 펼치기").assertIsDisplayed()
        assertEquals(resting.top, heading().top, 2f)
        start()
        drag(-88f)
        lift()
        panel.performTouchInput { swipeUp() }
        compose.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        assertEquals(resting.top, heading().top, 2f)
        start()
        drag(92f)
        lift()
        panel.assertDoesNotExist()
    }

    @Test fun monthOpensBeforeFingerLiftsOnWeekAndAgenda() {
        val first = LocalDate.of(2026, 12, 13)
        val week = (0L..6L).map(first::plusDays)
        val month = java.time.YearMonth.from(first)
        val tasks = List(32) { Task(id = "pull-$it", title = "일정 $it") }
        val lookup = TaskDateLookup((1..31).associate { day ->
            month.atDay(day) to tasks.take(day % 4)
        })
        val count = mutableStateOf(tasks.size)
        val expanded = mutableStateOf(false)
        var reports = 0
        compose.setContent {
            BetterTickTheme {
                Column(Modifier.fillMaxSize()) {
                    MonthWithAgenda(
                        listOf(month), if (expanded.value) null else first, { month }, lookup,
                        onDateSelected = {}, onVisibleMonthChanged = { reports++ },
                        onExpanded = { expanded.value = true }, modifier = Modifier.weight(1f).fillMaxWidth()
                    ) { date, reveal, weekLayer ->
                        Column(Modifier.fillMaxSize().expandMonthOnDrag(reveal)) {
                            DragAwareWeekStrip(weekLayer, week, first, date, lookup, null, null, {}, { _, _ -> })
                            SelectedDatePanel(tasks.take(count.value), date, {}, {},
                                Modifier.fillMaxWidth().weight(1f).then(with(reveal) { Modifier.agendaLayer() }).testTag("agenda"),
                                headingModifier = Modifier.expandDayOnDrag(reveal),
                                onShowWeek = if (reveal.day.full) reveal.day::showWeek else null,
                                onShowDay = reveal.day::showDay, onShowMonth = reveal::expand)
                        }
                    }
                }
            }
        }
        val root = compose.onRoot()
        val panel = compose.onNodeWithTag("agenda")
        val unit = compose.activity.resources.displayMetrics.density
        fun headingTop() = compose.onNodeWithText("12월 13일 일요일").fetchSemanticsNode().boundsInRoot.top
        val resting = headingTop()
        val center = panel.fetchSemanticsNode().boundsInRoot.center
        fun pullFrom(start: Offset, full: Boolean = false) {
            root.performTouchInput {
                down(start)
                repeat(6) { moveBy(Offset(0f, 12f * unit)) }
            }
            try {
                // Crossing the old 56dp trigger cannot take control away from the finger.
                val held = headingTop()
                assertTrue("Stopped pull should stay under the finger", held in resting + 56f * unit..resting + 73f * unit)
                compose.mainClock.advanceTimeBy(500)
                assertEquals(held, headingTop(), 1f)
                root.performTouchInput { moveBy(Offset(0f, 64f * unit)) }
                assertEquals(held + 64f * unit, headingTop(), 2f)
                root.performTouchInput { moveBy(Offset(0f, -38f * unit)) }
                assertEquals(held + 26f * unit, headingTop(), 2f)
                if (full) {
                    // A complete pull still opens the live month before the finger lifts.
                    root.performTouchInput { moveTo(Offset(start.x, height - 1f)) }
                    panel.assertDoesNotExist()
                    compose.onNode(hasScrollToIndexAction()).assertIsDisplayed()
                }
            } finally {
                root.performTouchInput { up() }
            }
            panel.assertDoesNotExist()
            compose.onNode(hasScrollToIndexAction()).assertIsDisplayed()
            compose.runOnIdle { expanded.value = false }
        }
        root.performTouchInput { down(center); moveBy(Offset(0f, 28f * unit)) }
        try {
            val partial = headingTop()
            assertTrue("Agenda must follow the drag", partial > resting && partial <= resting + 29f * unit)
            root.performTouchInput { moveBy(Offset(0f, 14f * unit)) }
            assertEquals(14f * unit, headingTop() - partial, 2f)
            root.performTouchInput { moveBy(Offset(0f, 72f * unit)) }
            assertEquals(86f * unit, headingTop() - partial, 2f)
            root.performTouchInput { moveBy(Offset(0f, -86f * unit)) }
            assertEquals(partial, headingTop(), 2f)
        } finally {
            root.performTouchInput { up() }
        }
        panel.assertIsDisplayed()
        assertEquals(resting, headingTop(), 1f)
        compose.runOnIdle { assertEquals(0, reports) }
        pullFrom(center)
        // A scrollable day still has to scroll back to the top first.
        panel.performTouchInput { swipeUp() }
        root.performTouchInput { down(center); moveBy(Offset(0f, 64f * unit)); up() }
        panel.assertIsDisplayed()
        compose.runOnIdle { count.value = 0 }
        pullFrom(panel.fetchSemanticsNode().boundsInRoot.center)
        pullFrom(compose.onNodeWithText("12월 13일 일요일").fetchSemanticsNode().boundsInRoot.center)
        pullFrom(compose.onNodeWithText("16", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.center, full = true)
        val actions = compose.onNodeWithText("12월 13일 일요일")
            .fetchSemanticsNode().config[SemanticsActions.CustomActions]
        compose.runOnIdle { assertTrue(actions.single { it.label == "월 보기" }.action()) }
        panel.assertDoesNotExist()
        compose.onNode(hasScrollToIndexAction()).assertIsDisplayed()
    }

    @Test fun photoMarkerStaysOnItsDateWithoutMovingNumbersOrTasks() {
        val week = (20..26).map { LocalDate.of(2026, 12, it) }
        val day = week[5]
        val album = CalendarAlbum(mapOf(day to listOf(
            CalendarPhoto("first", day, "1"), CalendarPhoto("second", day, "1")
        )), { null }) { _, _ -> }
        val lookup = TaskDateLookup(mapOf(day to listOf(Task(id = "trip", title = "산책"))))
        val visible = mutableStateOf(false)
        val scale = mutableStateOf(1f)
        var tapped: LocalDate? = null
        compose.setContent {
            val density = Density(LocalDensity.current.density, scale.value)
            androidx.compose.runtime.CompositionLocalProvider(LocalDensity provides density,
                LocalCalendarAlbum provides if (visible.value) album else null) {
                BetterTickTheme {
                    Box(Modifier.widthIn(max = 320.dp).padding(top = 36.dp)) {
                        WeekRow(week, 0, listOf(week), day, day, lookup, { tapped = it })
                    }
                }
            }
        }
        fun bounds(text: String) = compose.onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val marker = compose.onNodeWithContentDescription("사진 2장", useUnmergedTree = true)
        for (font in listOf(1f, 1.3f, 2f)) {
            compose.runOnIdle { scale.value = font; visible.value = false }
            marker.assertDoesNotExist()
            val date = bounds("25")
            val task = bounds("산책")
            compose.runOnIdle { visible.value = true; tapped = null }
            val icon = marker.assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            assertTrue((date.center - bounds("25").center).getDistance() <= 1f)
            assertEquals(task, bounds("산책"))
            assertTrue(icon.center.x > date.center.x && icon.bottom < date.center.y)
            assertTrue(icon.right <= (date.center.x + bounds("26").center.x) / 2 + 1f)
            marker.performTouchInput { click() }
            compose.runOnIdle { assertEquals(day, tapped) }
        }
    }

    @Test fun accountShowsTaskSyncStateSeparateFromDrive() {
        val pending = com.bettertick.data.model.TaskSyncStatus(com.bettertick.data.model.TaskSyncPhase.WAITING_TO_SEND)
        val status = mutableStateOf(pending)
        compose.setContent {
            BetterTickTheme {
                com.bettertick.ui.screens.more.AccountScreen(
                    displayName = "샘플", email = "sample@example.com", photoUrl = null, isGoogleUser = false,
                    onBack = {}, onRename = { false }, onSignOutAll = {}, onDeleteAccount = { null },
                    taskSync = status.value,
                    driveStorage = { androidx.compose.material3.Text("드라이브 영역") }
                )
            }
        }
        compose.onNodeWithText("할 일 동기화").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("전송 대기").assertIsDisplayed()
        compose.onNodeWithText("서버 확인됨").assertDoesNotExist()
        compose.runOnIdle {
            status.value = com.bettertick.data.model.TaskSyncStatus(
                com.bettertick.data.model.TaskSyncPhase.SERVER_CONFIRMED, confirmedAt = 1767225600000L)
        }
        compose.onNodeWithText("서버 확인됨").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("마지막 서버 확인", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("드라이브 영역").performScrollTo().assertIsDisplayed()
    }

    @Test fun quickAddKeepsDiaryEditsAndIntentionalBlankAcrossTabs() {
        val tab = mutableStateOf(1)
        val state = com.bettertick.QuickDiaryEditorState()
        val entry = mutableStateOf<com.bettertick.data.model.DiaryEntry?>(null)
        compose.setContent {
            BetterTickTheme {
                Column {
                    com.bettertick.QuickAddTabRow(tab.value) { tab.value = it }
                    if (tab.value == 1) {
                        com.bettertick.QuickDiarySheet(entry.value, "어제의 임시 글", state,
                            onSaveDraft = {}, onSave = { fail("Switching tabs must not submit") }, onDismiss = {})
                    }
                }
            }
        }
        val field = compose.onNode(hasSetTextAction())
        field.assertTextContains("어제의 임시 글")
        compose.runOnIdle { entry.value = com.bettertick.data.model.DiaryEntry(content = "이미 저장한 일기") }
        field.assertTextContains("이미 저장한 일기")
        field.performTextReplacement("오늘 정리한 생각")
        compose.onNodeWithText("할일").performClick()
        compose.onNodeWithText("일기").performClick()
        field.assertTextContains("오늘 정리한 생각")
        field.performTextReplacement("")
        compose.onNodeWithText("할일").performClick()
        compose.onNodeWithText("일기").performClick()
        compose.onNodeWithText("오늘 하루는 어땠나요?").assertIsDisplayed()
        compose.runOnIdle { assertEquals("", state.edit) }
    }

    @Test fun quickAddKeepsTaskDraftWhenSwitchingToDiaryAndBack() {
        val date = LocalDate.of(2026, 12, 28)
        val submissions = mutableListOf<com.bettertick.ui.screens.tasks.QuickAddDraft>()
        val tab = mutableStateOf(0)
        compose.setContent {
            BetterTickTheme {
                val draft = rememberQuickAddEditorState(initialTime = java.time.LocalTime.of(14, 0))
                androidx.compose.foundation.layout.Column {
                    com.bettertick.QuickAddTabRow(selectedTab = tab.value, onTabSelected = { tab.value = it })
                    if (tab.value == 0) {
                        TaskInputSheet(initialDate = date, editorState = draft,
                            onAddTask = { submissions += it }, onDismiss = {})
                    }
                }
            }
        }
        val title = compose.onNode(hasImeAction(androidx.compose.ui.text.input.ImeAction.Done))
        title.performTextInput("도서관 가기")
        compose.onNodeWithContentDescription("우선순위").performClick()
        compose.onNodeWithText("높은 우선순위").performClick()
        compose.onNodeWithText("일기").performClick()
        title.assertDoesNotExist()
        compose.onNodeWithText("할일").performClick()
        title.assertTextContains("도서관 가기")
        compose.onNodeWithContentDescription("추가").performClick()
        compose.runOnIdle {
            assertEquals(1, submissions.size)
            assertEquals("도서관 가기", submissions.single().title)
            assertEquals(3, submissions.single().priority)
            assertEquals(date, submissions.single().date)
            assertEquals(java.time.LocalTime.of(14, 0), submissions.single().time)
        }
    }

    @Test fun weeklyPlanCompletionScopeKeepsCalendarFilter() {
        val day = LocalDate.of(2026, 12, 28)
        val time = Timestamp(Date.from(day.atTime(9, 0).atZone(ZoneId.systemDefault()).toInstant()))
        val open = Task(id = "open", title = "샘플", dueDate = time,
            durationMinutes = 30, listId = "dev", tagIds = listOf("work"))
        val tasks = listOf(open,
            open.copy(id = "completed", durationMinutes = 90, isCompleted = true),
            open.copy(id = "study", durationMinutes = 60, listId = "study"),
            open.copy(id = "hidden", durationMinutes = 120, listId = "hidden"),
            open.copy(id = "other-tag", durationMinutes = 120, tagIds = listOf("other")),
            open.copy(id = "canceled", durationMinutes = 120, isAbandoned = true)
        )
        val calendarFilter = com.bettertick.ui.screens.calendar.WeeklyPlanFilter(
            hiddenLists = setOf("hidden"), tags = setOf("work"), showCompleted = false
        )
        val visible = mutableStateOf(true)
        compose.setContent {
            BetterTickTheme {
                if (visible.value) com.bettertick.ui.screens.calendar.WeeklyPlanSheet(
                    day, day, tasks, listOf(TaskList("dev", "개발"), TaskList("study", "공부")),
                    calendarFilter, onDismiss = { visible.value = false })
            }
        }
        val toggle = compose.onNodeWithText("완료 일정 포함")
        fun awaitTotal(total: String) {
            compose.waitUntil(5_000) { compose.onAllNodesWithText(total).fetchSemanticsNodes().isNotEmpty() }
        }
        awaitTotal("1시간 30분")
        toggle.assertIsOff().performClick()
        awaitTotal("3시간")
        toggle.assertIsOn()
        compose.onNodeWithText("총 계획 시간").assertIsDisplayed()
        compose.runOnIdle { visible.value = false }
        toggle.assertDoesNotExist()
        compose.runOnIdle { visible.value = true }
        awaitTotal("1시간 30분")
        toggle.assertIsOff()
        assertFalse(calendarFilter.showCompleted)
    }

    @Test fun weeklyPlanSheetChangesWeekAndKeepsPlannedTimeSeparate() {
        val day = LocalDate.of(2026, 12, 28)
        val zone = ZoneId.systemDefault()
        val time = Timestamp(Date.from(day.atTime(9, 0).atZone(zone).toInstant()))
        val tasks = listOf(Task(id = "weekly-plan", title = "샘플", dueDate = time,
            durationMinutes = 90, listId = "dev"))
        compose.setContent {
            BetterTickTheme {
                com.bettertick.ui.screens.calendar.WeeklyPlanSheet(
                    day, day, tasks, listOf(TaskList("dev", "개발")),
                    com.bettertick.ui.screens.calendar.WeeklyPlanFilter(), onDismiss = {})
            }
        }
        compose.onNodeWithText("주간 계획 시간").assertIsDisplayed()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("1시간 30분").fetchSemanticsNodes().size == 2
        }
        compose.onNodeWithText("개발").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("다음 주").performScrollTo().performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("이 주에는 집계할 일정이 없어요.").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("이번 주").performScrollTo().performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("1시간 30분").fetchSemanticsNodes().size == 2
        }
    }

    @Test fun normalRepeatAndFiltersStayAvailableWithoutWorkOptions() {
        val repeating = mutableStateOf(true)
        compose.setContent {
            BetterTickTheme {
                if (repeating.value) {
                    RepeatPickerDialog(RepeatChoice.None, LocalDate.of(2027, 1, 1),
                        onDismiss = { repeating.value = false }, onPresetSelected = { repeating.value = false },
                        onCustomRequested = { repeating.value = false })
                } else {
                    com.bettertick.ui.screens.calendar.CalendarFilterSheet(
                        listOf(TaskList("work", "업무")), emptyList(), onDismiss = {})
                }
            }
        }
        compose.onNodeWithText("근무 패턴 반복").assertDoesNotExist()
        compose.onNodeWithText("사용자 설정").assertIsDisplayed()
        compose.onNodeWithText("매일").assertIsDisplayed().performClick()
        compose.onNodeWithText("필터 보기 범위").assertIsDisplayed()
        compose.onNodeWithText("주·야·비·휴만 보기").assertDoesNotExist()
        compose.onNodeWithText("업무").assertIsDisplayed()
    }

    @Test fun olderRotationFilterDoesNotHideOrdinarySchedulesAfterUpgrade() {
        val context = compose.activity.applicationContext
        val prefs = context.getSharedPreferences("calendar_view_prefs", 0)
        val oldFlag = prefs.getBoolean("rotation_only", false).takeIf { prefs.contains("rotation_only") }
        val oldDisplay = prefs.getBoolean("show_rotation", false).takeIf { prefs.contains("show_rotation") }
        val oldHidden = prefs.getStringSet("hidden_lists", null)?.toSet()
        val oldTags = prefs.getStringSet("tag_filter", null)?.toSet()
        val calendar = com.bettertick.ui.screens.calendar.CalendarPrefs
        val from = LocalDate.of(2026, 12, 29)
        val skipped = LocalDate.of(2027, 1, 2)
        val last = LocalDate.of(2027, 1, 6)
        val time = Timestamp(Date.from(from.atTime(18, 0).atZone(ZoneId.systemDefault()).toInstant()))
        val basic = Task(id = "manual", title = "야간", dueDate = time, tagIds = listOf("keep"),
            repeatRule = "CUSTOM|ByDueDate|4|Day||", repeatEnd = "DATE:2027-01-09")
        val legacy = basic.copy(id = "legacy", exceptions = listOf(skipped.toString()),
            dayShifts = mapOf(last.toString() to "주"), leaves = mapOf(last.toString() to "전반차"))
        try {
            compose.runOnUiThread {
                prefs.edit().putBoolean("rotation_only", true).remove("show_rotation")
                    .putStringSet("hidden_lists", setOf("hide"))
                    .putStringSet("tag_filter", setOf("keep")).commit()
                calendar.init(context)
                assertFalse(calendar.rotationOnly)
                assertEquals(setOf("hide"), calendar.hiddenListIds)
                assertEquals(setOf("keep"), calendar.tagFilter)
                assertTrue(calendar.passesFilter(Task(title = "운동", tagIds = listOf("keep")), last))
                assertFalse(calendar.showRotation)
                assertFalse(calendar.passesFilter(legacy, last))
                assertFalse(calendar.passesFilter(basic, last))
                calendar.updateShowRotation(true)
                assertFalse(calendar.passesFilter(basic.copy(listId = "hide"), last))
                assertTrue(calendar.passesFilter(legacy, last))
                assertTrue(calendar.passesFilter(basic, last))
                assertTrue(legacy.occursOn(from))
                assertFalse(legacy.occursOn(skipped))
                assertTrue(basic.occursOn(skipped))
                assertTrue(legacy.occursOn(last))
                assertFalse(legacy.occursOn(last.plusDays(4)))
                assertEquals("주", legacy.dayShifts[last.toString()])
                assertEquals("전반차", legacy.leaves[last.toString()])
                assertTrue(prefs.getBoolean("rotation_only", false))
            }
        } finally {
            compose.runOnUiThread {
                prefs.edit().apply {
                    if (oldFlag == null) remove("rotation_only") else putBoolean("rotation_only", oldFlag)
                    if (oldDisplay == null) remove("show_rotation") else putBoolean("show_rotation", oldDisplay)
                    putStringSet("hidden_lists", oldHidden)
                    putStringSet("tag_filter", oldTags)
                }.commit()
                calendar.init(context)
            }
        }
    }

    @Test fun legacyWorkEntriesRenderAsNormalSchedulesWithoutLeaveBadges() {
        val first = LocalDate.of(2026, 12, 13)
        val week = (0L..6L).map(first::plusDays)
        val jihyuDay = first.plusDays(3)
        val annualDay = first.plusDays(4)
        fun shift(day: LocalDate, title: String, leave: String): Task {
            val time = Timestamp(Date.from(day.atTime(18, 0).atZone(ZoneId.systemDefault()).toInstant()))
            return Task(id = title, title = title, dueDate = time, leaves = mapOf(day.toString() to leave))
        }
        val jihyu = shift(jihyuDay, "주간", "지휴")
        val annual = shift(annualDay, "야간", "연차")
        val lookup = mutableStateOf(TaskDateLookup(mapOf(jihyuDay to listOf(jihyu), annualDay to listOf(annual))))
        compose.setContent {
            BetterTickTheme {
                WeekRow(week, 0, listOf(week), first, annualDay, lookup.value, {})
            }
        }
        compose.onNodeWithText("16", useUnmergedTree = true)
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription))
        compose.onNodeWithText("17", useUnmergedTree = true)
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.StateDescription))
        compose.onNodeWithText("주간").assertExists()
        compose.onNodeWithText("야간").assertExists()
        listOf("지휴", "연차", "주간 지휴", "야간 연차").forEach { label ->
            compose.onNodeWithText(label).assertDoesNotExist()
        }
        compose.runOnIdle {
            assertEquals(mapOf(jihyuDay.toString() to "지휴"), lookup.value.tasksOn(jihyuDay).single().leaves)
            assertEquals(mapOf(annualDay.toString() to "연차"), lookup.value.tasksOn(annualDay).single().leaves)
        }

    }

    private fun assertEditorWithinWindow() {
        if (android.os.Build.VERSION.SDK_INT < 35) return
        val host = compose.runOnUiThread { compose.activity.windowManager.currentWindowMetrics.bounds }
        val editor = appBounds()
        assertTrue("Editor exceeds available window: editor=$editor host=$host",
            !editor.isEmpty && host.contains(editor))
    }

    private fun checkKeyboard(page: Boolean) {
        showEditor(page)
        val density = compose.activity.resources.displayMetrics.density
        val first = compose.onNodeWithTag("note-block-first").fetchSemanticsNode().boundsInRoot
        val second = compose.onNodeWithTag("note-block-second").fetchSemanticsNode().boundsInRoot
        // At large font scales a single line can itself be taller than 32dp.
        val line = android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, 23f,
            compose.activity.resources.displayMetrics)
        assertTrue("space between blocks must stay compact", second.top - first.bottom <= 4f * density)
        assertTrue("single-line block gap must stay compact: ${second.top - first.top}",
            second.top - first.top <= maxOf(32f * density, line + 8f * density))
        // Accessibility can briefly report the activity behind the dialog as focused.
        // Only measure the window that actually contains this editor on both sides of the transition.
        compose.waitUntil(10_000) { appBounds().height() > 0 }
        val beforeTop = compose.onNodeWithTag("task-detail-header").fetchSemanticsNode().boundsInRoot.top + appBounds().top
        // A tap that lands before the editor dialog's window has input focus can
        // focus the field without the keyboard ever being shown (seen as flaky
        // timeouts here). Tap again until the keyboard is up, within 20 s.
        val keyboardDeadline = System.currentTimeMillis() + 20_000
        while (imeBounds() == null && System.currentTimeMillis() < keyboardDeadline) {
            val center = compose.onNodeWithTag("note-block-third").fetchSemanticsNode().boundsInRoot.center
            val window = appBounds()
            // Send the tap through Android's window manager, as a user would.
            val tap = "input tap ${(center.x + window.left).toInt()} ${(center.y + window.top).toInt()}"
            android.os.ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(tap)).use { it.readBytes() }
            runCatching { compose.waitUntil(4_000) { imeBounds() != null } }
        }
        if (imeBounds() == null) fail("keyboard never opened after tapping the block; " +
            compose.onNodeWithTag("note-block-third").fetchSemanticsNode().config +
            " windows=" + instrumentation.uiAutomation.windows.joinToString { "${it.type}:${it.title}:${it.isFocused}" } + "; " + imeDiagnostics())
        compose.waitForIdle()
        // The bar right above the keyboard is the Notion-style block bar now
        // (the old bottom toolbar is gone).
        fun bar() = runCatching { compose.onNodeWithTag("block-keyboard-bar").fetchSemanticsNode().boundsInRoot }.getOrNull()
        val settled = runCatching {
            compose.waitUntil(15_000) {
                val keyboard = imeBounds()
                val footer = bar()
                keyboard != null && footer != null && keyboard.top - (footer.bottom + appBounds().top) in (-2f * density)..(24f * density)
            }
        }.isSuccess
        val geometry = "mode=$page ime=${imeBounds()} window=${appBounds()} bar=${bar()} " +
            "actions=${runCatching { compose.onNodeWithTag("task-detail-actions").fetchSemanticsNode().boundsInRoot }.getOrNull()} density=$density"
        println("UI_GEOMETRY $geometry")
        capture("${if (page) "page" else "drawer"}_keyboard")
        assertTrue("block bar must sit right above the keyboard: $geometry", settled)
        assertEditorWithinWindow()
        val ime = requireNotNull(imeBounds())
        val windowBounds = appBounds()
        assertTrue("dialog must not pan above the display: $windowBounds", windowBounds.top >= 0)
        val header = compose.onNodeWithTag("task-detail-header").fetchSemanticsNode().boundsInRoot
        val surface = runCatching { compose.onNodeWithTag("task-detail-surface").fetchSemanticsNode().boundsInRoot }.getOrNull()
        assertTrue("keyboard must not move the header: before=$beforeTop now=${header.top + windowBounds.top} " +
            "header=$header window=$windowBounds surface=$surface ime=$ime density=$density",
            abs(header.top + windowBounds.top - beforeTop) <= 2f * density)
        val footer = compose.onNodeWithTag("block-keyboard-bar").fetchSemanticsNode().boundsInRoot
        val footerBottom = footer.bottom + windowBounds.top
        assertTrue("toolbar must stay above keyboard: $footerBottom vs ${ime.top}", footerBottom <= ime.top + 2f * density)
        assertTrue("no calendar-sized gap above keyboard: ${ime.top - footerBottom}", ime.top - footerBottom <= 24f * density)
        // The drawer's date row scrolls with the document. With 200% text, focusing
        // the third block can move it entirely outside the reduced keyboard viewport.
        if (!page && compose.activity.resources.configuration.fontScale > 1.3f) {
            compose.onNodeWithContentDescription("우선순위").performScrollTo().assertIsDisplayed()
        }
        val flag = compose.onNodeWithContentDescription("우선순위").fetchSemanticsNode().boundsInRoot
        val more = compose.onNodeWithContentDescription("더 보기").fetchSemanticsNode().boundsInRoot
        if (page) {
            // 전체 페이지: 날짜 줄이 뒤로가기 옆 고정 바로 올라간다.
            assertTrue("flag sits in the pinned bar", flag.top >= header.top - 2 && flag.bottom <= header.bottom + 2)
            assertTrue("more sits in the pinned bar", more.top >= header.top - 2 && more.bottom <= header.bottom + 2)
        } else {
            // 우선순위 · 더보기는 헤더가 아니라 그 아래 날짜 줄에 나란히 있다.
            assertTrue("flag sits below the header", flag.top >= header.bottom - 2)
            assertTrue("more sits below the header", more.top >= header.bottom - 2)
        }
        assertTrue("flag and more share the date row",
            abs((flag.top + flag.bottom) / 2 - (more.top + more.bottom) / 2) <= 2f * density)
        // Keep the same document viewport while swapping keyboard → + → Aa → keyboard.
        fun tool(label: String) = compose.onNode(SemanticsMatcher("toolbar action $label") {
            it.config.getOrNull(SemanticsActions.OnClick)?.label == label
        })
        fun assertToolbarPosition() {
            assertEquals("toolbar moved during input mode switch (page=$page)",
                footer.top, requireNotNull(bar()).top, 2f * density)
        }
        tool("블록 추가").performClick()
        compose.waitUntil(10_000) { imeBounds() == null }
        compose.onNodeWithText("기본 블록").assertIsDisplayed()
        assertToolbarPosition()
        tool("블록 종류 바꾸기").performClick()
        compose.onNodeWithText("제목1").assertIsDisplayed()
        assertToolbarPosition()
        tool("블록 종류 바꾸기").performClick()
        compose.waitUntil(10_000) {
            imeBounds() != null && compose.onAllNodesWithTag("block-picker-panel").fetchSemanticsNodes().isEmpty()
        }
        assertToolbarPosition()
        compose.onNodeWithTag("note-block-third").performTextInput(" edited")
        // No 저장 button any more: closing the sheet saves. Back first hides the
        // keyboard, the next one dismisses the editor.
        repeat(3) {
            if (saved == null) {
                instrumentation.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
                compose.waitForIdle()
            }
        }
        compose.runOnIdle { assertTrue(saved?.memos?.any { it.id == "third" && it.text.contains("edited") } == true) }
    }

    /** Default IME and input-method service state, for a failure message. */
    private fun imeDiagnostics(): String {
        fun shell(cmd: String): String = runCatching {
            val pfd = instrumentation.uiAutomation.executeShellCommand(cmd)
            android.os.ParcelFileDescriptor.AutoCloseInputStream(pfd).bufferedReader().use { it.readText() }
        }.getOrDefault("")
        val default = shell("settings get secure default_input_method").trim()
        val state = shell("dumpsys input_method").lines()
            .filter { line -> listOf("mCurMethodId", "mInputShown", "mServedView", "mCurFocusedWindow", "mIsInputViewShown").any { it in line } }
            .take(8).joinToString(" | ") { it.trim() }
        return "default=$default; $state"
    }

    private fun imeBounds(): Rect? = instrumentation.uiAutomation.windows.firstOrNull {
        it.type == AccessibilityWindowInfo.TYPE_INPUT_METHOD
    }?.let { window -> Rect().also { window.getBoundsInScreen(it) }.takeIf { it.height() > 0 } }

    @After fun screenshotOnExit() { capture("${testName.methodName}_end") }

    private fun appBounds(): Rect {
        val bounds = Rect()
        instrumentation.runOnMainSync {
            // Compose boundsInRoot starts at AndroidComposeView. A WM accessibility
            // window may still refer to the hosting activity, IME, or cursor handle.
            if (android.os.Build.VERSION.SDK_INT >= 29) {
                val activityRoot = compose.activity.window.decorView
                val view = android.view.inspector.WindowInspector.getGlobalWindowViews()
                    .asReversed()
                    .filterIsInstance<ViewGroup>()
                    .filter { it !== activityRoot && it.isShown && it.javaClass.simpleName == "DecorView" }
                    .flatMap { it.descendants.toList() }
                    .firstOrNull { it.javaClass.name == "androidx.compose.ui.platform.AndroidComposeView" }
                if (view != null) {
                    val xy = IntArray(2)
                    view.getLocationOnScreen(xy)
                    bounds.set(xy[0], xy[1], xy[0] + view.width, xy[1] + view.height)
                }
            } else {
                instrumentation.uiAutomation.windows.firstOrNull {
                    it.type == AccessibilityWindowInfo.TYPE_APPLICATION && it.isFocused
                }?.getBoundsInScreen(bounds)
            }
        }
        return bounds
    }

    private fun capture(name: String) {
        runCatching {
            // Use a shell screenshot so failures are retained even if bitmap capture is unavailable.
            val command = "screencap -p /data/local/tmp/editor-ui/$name.png"
            android.os.ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command)).use { it.readBytes() }
        }.onFailure { println("UI_CAPTURE_ERROR: $it") }
    }

    @Test fun searchOpensDatedMemoWithoutCompletingAnotherOccurrence() {
        val day = LocalDate.of(2026, 12, 20)
        val task = Task(id = "dated-search", title = "주말 운동", repeatRule = "WEEKLY:SUNDAY",
            dayNotes = mapOf("2026-12-13" to "유리병 챙기기와 고무장갑"),
            memos = listOf(com.bettertick.data.model.TaskMemo(
                id = "dated-search-note", kind = "text", day = day.toString(), text = "유리병 가져오기")))
        var opened: Pair<String, LocalDate>? = null
        var regular: String? = null
        compose.setContent {
            BetterTickTheme {
                com.bettertick.ui.screens.tasks.TaskSearchContent(
                    listOf(task), emptyList(), emptyList(), emptyList(),
                    saveRecent = {}, clearRecent = {},
                    toggleComplete = { fail("A memo search must not complete any occurrence") },
                    openTask = { regular = it.id }, openFilter = {},
                    openDatedTask = { t, date -> opened = t.id to date }, onBack = {}
                )
            }
        }
        val field = compose.onNode(hasSetTextAction())
        field.performTextReplacement("유리병")
        compose.onNodeWithText("날짜별 메모 · 2026년 12월 20일").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(task.id to day, opened); assertNull(regular) }
        field.performTextReplacement("고무장갑")
        compose.onNodeWithText("날짜별 메모 · 2026년 12월 13일").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(task.id to day.minusWeeks(1), opened) }
        field.performTextReplacement("주말")
        compose.onNodeWithText("주말 운동").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(task.id, regular) }
    }

    @Test fun bottomMoreOpensCompactMenuAboveTheLastTabAndKeepsSettingsReachable() {
        val skin = ThemeState.styleSkin
        val dark = ThemeState.darkTheme
        val follow = ThemeState.followSystemDark
        val theme = ThemeState.themeName
        val accent = ThemeState.colorThemeAccent
        val config = mutableStateOf(TabBarConfig(listOf("tasks", "calendar", "diary", "habits", "pages", "more")))
        val route = mutableStateOf(BottomNavItem.More.route)
        val opened = mutableListOf<String>()
        val more = compose.onNodeWithText("더보기")
        val menu = compose.onNodeWithTag("main-overflow-menu")
        val settings = compose.onNodeWithText("설정")
        val pages = compose.onNodeWithText("메모")

        // A popup and the activity have different window origins.
        fun screenBounds(target: SemanticsNodeInteraction): androidx.compose.ui.geometry.Rect {
            val node = target.assertIsDisplayed().fetchSemanticsNode()
            return compose.runOnIdle {
                val xy = IntArray(2)
                (node.root as androidx.compose.ui.platform.ViewRootForTest).view.getLocationOnScreen(xy)
                node.boundsInRoot.translate(xy[0].toFloat(), xy[1].toFloat())
            }
        }
        try {
            compose.runOnUiThread {
                ThemeState.updateFollowSystemDark(false)
                ThemeState.applyTheme(ThemeState.DARK_THEME_NAME, TickBlue, true)
                ThemeState.applyStyleSkin(StyleSkin.LAVENDER)
            }
            compose.setContent {
                BetterTickTheme {
                    Column(Modifier.fillMaxSize().background(ThemeState.palette.background).testTag("tab-host")) {
                        Box(Modifier.weight(1f).statusBarsPadding()) {
                            com.bettertick.ui.screens.more.AppearanceScreen(onBack = {})
                        }
                        MainTabBar(config.value, tabCatalog(), { route.value == it }) {
                            opened += it
                            route.value = it
                        }
                    }
                }
            }
            val host = screenBounds(compose.onNodeWithTag("tab-host"))
            val anchor = screenBounds(more.assertIsSelected())
            more.performClick()
            settings.assertIsSelected()
            pages.assertIsNotSelected()
            val bounds = screenBounds(menu)
            assertTrue("Expected a compact menu above the final tab: $bounds vs $anchor",
                bounds.width < host.width * .75f && bounds.bottom <= anchor.top + 2f &&
                    bounds.center.x > host.center.x && bounds.right >= anchor.center.x)
            capture("more_popup_dark")
            instrumentation.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
            compose.waitUntil(5_000) { compose.onAllNodesWithTag("main-overflow-menu").fetchSemanticsNodes().isEmpty() }
            compose.runOnIdle {
                assertTrue(opened.isEmpty())
                ThemeState.applyTheme(ThemeState.DEFAULT_THEME_NAME, TickBlue, false)
                ThemeState.applyStyleSkin(StyleSkin.OCEAN)
            }
            compose.onNodeWithTag("skin-ocean").assertIsSelected()
            capture("skins_ocean_light")
            more.performClick()
            pages.performClick()
            menu.assertDoesNotExist()
            more.assertIsSelected().performClick()
            pages.assertIsSelected()
            settings.assertIsNotSelected()
            capture("more_popup_light")
            settings.performClick()
            menu.assertDoesNotExist()
            compose.runOnIdle {
                config.value = TabBarConfig(listOf("tasks", "calendar", "more", "diary", "habits", "pages",
                    "pomodoro", "money", "eisenhower", "unknown"), maxTabs = 3)
            }
            more.performClick()
            compose.onNodeWithText("일기").assertIsDisplayed()
            settings.performScrollTo().assertIsDisplayed().assertIsSelected()
            compose.onNodeWithText("아이젠하워 매트릭스").performScrollTo().performClick()
            menu.assertDoesNotExist()
            compose.runOnIdle { config.value = config.value.copy(enabledIds = listOf("tasks", "calendar", "more")) }
            more.assertDoesNotExist()
            compose.onNodeWithText("달력").performClick()
            settings.performClick()
            menu.assertDoesNotExist()
            compose.runOnIdle { assertEquals(listOf("pages", "more", "matrix", "calendar", "more"), opened) }
        } finally {
            compose.runOnUiThread {
                ThemeState.applyTheme(theme, accent, dark)
                ThemeState.applyStyleSkin(skin)
                ThemeState.updateFollowSystemDark(follow)
            }
        }
    }

    @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
    @Test fun tasksTabReturnsFromSettingsWithoutReopeningThePreviousTab() {
        val tasks = BottomNavItem.Tasks
        val settings = BottomNavItem.More
        val calendar = BottomNavItem.Calendar
        compose.setContent {
            BetterTickTheme {
                val nav = rememberNavController()
                val active = nav.currentBackStackEntryAsState().value?.destination?.route
                Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                    NavHost(nav, startDestination = tasks.route, modifier = Modifier.weight(1f)) {
                        composable(tasks.route) {
                            androidx.compose.material3.TextButton(
                                onClick = { nav.openMainTab(settings.route) }
                            ) { androidx.compose.material3.Text("메뉴에서 설정 열기") }
                        }
                        composable(settings.route) { androidx.compose.material3.Text("설정 화면") }
                        composable(calendar.route) { androidx.compose.material3.Text("달력 화면") }
                    }
                    androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth()) {
                        for (item in listOf(tasks, calendar, settings)) {
                            BottomNavTab(Modifier.weight(1f).testTag(item.route), item.icon, item.label,
                                active == item.route, TickBlue) { nav.openMainTab(item.route) }
                        }
                    }
                }
            }
        }
        val menu = compose.onNodeWithText("메뉴에서 설정 열기")
        fun go(item: BottomNavItem) {
            compose.onNodeWithTag(item.route).performClick().assertIsSelected()
        }
        menu.performClick()
        compose.onNodeWithText("설정 화면").assertIsDisplayed()
        go(tasks)
        menu.assertIsDisplayed()
        go(settings)
        go(tasks)
        go(settings)
        go(calendar)
        go(tasks)
        go(tasks)
        menu.assertIsDisplayed().performClick()
        compose.onNodeWithText("설정 화면").assertIsDisplayed()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithTag(tasks.route).assertIsSelected()
        menu.assertIsDisplayed()
    }

    @Test fun taskDrawerShortcutsScrollAndManagePinnedLists() {
        val skin = ThemeState.styleSkin
        val dark = ThemeState.darkTheme
        val follow = ThemeState.followSystemDark
        val theme = ThemeState.themeName
        val accent = ThemeState.colorThemeAccent
        val visibility = SmartListPrefs.visibility
        val selected = mutableStateOf("today")
        val name = mutableStateOf("서하늘")
        val lists = mutableStateOf(emptyList<TaskList>())
        val tags = mutableStateOf(emptyList<Tag>())
        val counts = mapOf(SmartList.TODAY to 52, SmartList.TOMORROW to 3, SmartList.NEXT7 to 57,
            SmartList.INBOX to 74, SmartList.OVERDUE to 9, SmartList.UNDATED to 4,
            SmartList.COMPLETED to 12, SmartList.WONT_DO to 2)
        var action = ""
        var deleted = ""
        fun snapshot(label: String) {
            compose.onRoot().captureToImage()
            capture("drawer_$label")
        }
        val scroll = compose.onNodeWithTag("task-drawer")
        fun row(label: String): SemanticsNodeInteraction {
            scroll.performScrollToNode(hasText(label))
            return compose.onNodeWithText(label).assertIsDisplayed()
        }
        fun tap(node: SemanticsNodeInteraction, expected: String) {
            node.performClick()
            compose.runOnIdle { assertEquals(expected, action) }
        }
        try {
            compose.runOnUiThread {
                ThemeState.updateFollowSystemDark(false)
                ThemeState.applyTheme(ThemeState.DARK_THEME_NAME, TickBlue, true)
                ThemeState.applyStyleSkin(StyleSkin.PEACH)
                SmartList.entries.forEach { SmartListPrefs.update(it, SmartVisibility.SHOW) }
            }
            compose.setContent {
                BetterTickTheme {
                    androidx.compose.material3.ModalNavigationDrawer(
                        drawerState = androidx.compose.material3.rememberDrawerState(androidx.compose.material3.DrawerValue.Open),
                        drawerContent = {
                            com.bettertick.ui.navigation.TaskDrawerSheet {
                                com.bettertick.ui.navigation.DrawerContent(
                                    userName = name.value, userPhotoUrl = null, today = LocalDate.of(2026, 12, 26),
                                    smartCounts = counts, selectedFilter = selected.value, lists = lists.value, tags = tags.value,
                                    taskCountByList = mapOf("board" to 8, "folder" to 2), taskCountByTag = mapOf("tag0" to 6),
                                    onSmartListClick = { selected.value = it.key }, onAccountClick = { action = "account" },
                                    onSearchClick = { action = "search" }, onSettingsClick = { action = "settings" },
                                    onSmartSettingsClick = { action = "smart" },
                                    onListClick = { selected.value = it.id }, onTagClick = { selected.value = "tag:" + it.id },
                                    onAddListClick = { action = "list" }, onAddTagClick = { action = "tag" },
                                    onEditListClick = { action = it.id }, onEditTagsClick = { action = "tags" },
                                    onTogglePin = { list -> lists.value = lists.value.map {
                                        if (it.id == list.id) it.copy(isPinned = !it.isPinned) else it
                                    } },
                                    onDeleteList = { deleted = it.id }
                                )
                            }
                        }
                    ) { Box(Modifier.fillMaxSize()) }
                }
            }
            snapshot("peach_dark")
            tap(compose.onNodeWithContentDescription("설정"), "settings")
            tap(compose.onNodeWithText(name.value), "account")
            tap(compose.onNodeWithTag("drawer-search").assertIsDisplayed(), "search")
            tap(compose.onNodeWithContentDescription("스마트 목록 설정"), "smart")
            row("오늘").assertIsSelected().assertTextContains("52")
            row("기한 지남").performClick()
            row("기한 지남").assertIsSelected().assertTextContains("9")
            row("날짜 없음").performClick()
            row("날짜 없음").assertIsSelected().assertTextContains("4")
            tap(row("목록 추가"), "list")
            tap(row("태그 추가"), "tag")
            row("내일").performClick()
            row("내일").assertIsSelected()
            row("오늘").assertIsNotSelected()
            compose.runOnIdle {
                ThemeState.applyTheme("진주색", androidx.compose.ui.graphics.Color(0xFFD5DBDB), false)
                ThemeState.applyStyleSkin(StyleSkin.SAGE)
                lists.value = listOf(TaskList(id = "folder", name = "장보기", color = "#F6BD82"),
                    TaskList(id = "board", name = "이번 달 프로젝트", isPinned = true, viewType = "kanban", color = "#55968A"))
                tags.value = List(26) { Tag(id = "tag$it", name = when (it) {
                    0 -> "운동"
                    1 -> "약속"
                    else -> "분류 $it"
                }) }
            }
            scroll.performScrollToIndex(0)
            snapshot("sage")
            row("이번 달 프로젝트").performClick()
            row("이번 달 프로젝트").assertIsSelected()
            snapshot("pinned")
            val options = compose.onNodeWithContentDescription("이번 달 프로젝트 목록 옵션")
            options.performClick()
            compose.onNodeWithText("고정 해제").performClick()
            compose.runOnIdle { assertFalse(lists.value.last().isPinned) }
            row("이번 달 프로젝트").performTouchInput { longClick() }
            compose.onNodeWithText("상단 고정").performClick()
            compose.runOnIdle { assertTrue(lists.value.last().isPinned) }
            row("이번 달 프로젝트")
            options.performClick()
            tap(compose.onNodeWithText("편집"), "board")
            options.performClick()
            compose.onNodeWithText("삭제").performClick()
            compose.onNodeWithText("취소").performClick()
            compose.runOnIdle { assertEquals("", deleted) }
            options.performClick()
            compose.onNodeWithText("삭제").performClick()
            compose.onNodeWithText("목록 삭제").performClick()
            compose.runOnIdle { assertEquals("board", deleted) }
            row("내 목록").performClick()
            compose.onNodeWithText("장보기").assertDoesNotExist()
            row("내 목록").performClick()
            row("태그").performClick()
            compose.onNodeWithText("운동").assertDoesNotExist()
            tap(compose.onNodeWithContentDescription("태그 관리"), "tags")
            tap(compose.onNodeWithContentDescription("태그 추가"), "tag")
            row("내 목록")
            tap(compose.onNodeWithContentDescription("목록 추가"), "list")
            row("태그").performClick()
            row("분류 25").performClick()
            row("분류 25").assertIsSelected()
            snapshot("tags")
            row("하지 않음").performClick()
            row("하지 않음").assertIsSelected()
            row("완료").assertTextContains("12")
            compose.runOnIdle {
                selected.value = "today"
                name.value = "하늘의 아주 긴 사용자 이름과 작은 정원"
                ThemeState.applyStyleSkin(StyleSkin.LAVENDER)
                ThemeState.applyTheme(ThemeState.DARK_THEME_NAME, TickBlue, true)
                SmartListPrefs.update(SmartList.TOMORROW, SmartVisibility.HIDE)
            }
            scroll.performScrollToIndex(0)
            compose.onNodeWithText("내일").assertDoesNotExist()
            compose.onNodeWithContentDescription("설정").assertIsDisplayed()
            snapshot("lavender")
            compose.runOnIdle {
                ThemeState.applyTheme("진주색", androidx.compose.ui.graphics.Color(0xFFD5DBDB), false)
                ThemeState.applyStyleSkin(StyleSkin.CLASSIC)
                SmartList.entries.forEach { SmartListPrefs.update(it, SmartVisibility.HIDE) }
            }
            tap(row("스마트 목록 선택"), "smart")
            snapshot("classic")
        } finally {
            compose.runOnUiThread {
                visibility.forEach { (item, value) -> SmartListPrefs.update(item, value) }
                ThemeState.applyTheme(theme, accent, dark)
                ThemeState.updateFollowSystemDark(follow)
                ThemeState.applyStyleSkin(skin)
            }
        }
    }

    @Test fun taskSearchKeepsRecentQueriesAndResultsReachableWithKeyboard() {
        val oldSkin = ThemeState.styleSkin
        val oldDark = ThemeState.darkTheme
        val oldFollow = ThemeState.followSystemDark
        val name = ThemeState.themeName
        val accent = ThemeState.colorThemeAccent
        val recent = mutableStateOf(listOf("전시", "도서관", "#여행", "운동", "정기 검진", "회의", "장보기", "사진 정리"))
        val tasks = listOf(
            Task(id = "a", title = "전시회 예매하기", listId = "p", priority = 2),
            Task(id = "b", title = "주말 전시 일정 확인", listId = "p", isCompleted = true),
            Task(id = "c", title = "전시 도록 반납", notes = "도서관", listId = "p"),
            Task(id = "d", title = "기차표 확인", tagIds = listOf("travel"))
        )
        var opened = ""
        var savedQuery = ""
        val field = compose.onNode(hasSetTextAction())
        observeKeyboardWindows()
        try {
            compose.runOnUiThread {
                compose.activity.enableEdgeToEdge()
                ThemeState.updateFollowSystemDark(false)
                ThemeState.applyTheme(name, TickBlue, false)
                ThemeState.applyStyleSkin(StyleSkin.PEACH)
            }
            compose.setContent {
                BetterTickTheme {
                    Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                        com.bettertick.ui.screens.tasks.TaskSearchContent(
                            tasks, listOf(TaskList(id = "p", name = "개인")) + (1..5).map {
                                TaskList(id = "sample-$it", name = "새 목록 $it")
                            },
                            listOf(com.bettertick.data.model.Tag(id = "travel", name = "여행")), recent.value,
                            saveRecent = { savedQuery = it }, clearRecent = { recent.value = emptyList() },
                            toggleComplete = {}, openTask = { opened = it.id }, openFilter = { opened = it.key }, onBack = {}
                        )
                    }
                }
            }
            val deadline = System.currentTimeMillis() + 20_000
            while (imeBounds() == null && System.currentTimeMillis() < deadline) {
                field.performTouchInput { click() }
                runCatching { compose.waitUntil(4_000) { imeBounds() != null } }
            }
            assertNotNull("Keyboard did not open", imeBounds())
            fun snapshot(label: String) {
                compose.waitForIdle()
                compose.onRoot().captureToImage()
                capture("search_$label")
            }
            snapshot("recent")
            val last = compose.onNodeWithText("사진 정리").performScrollTo().assertIsDisplayed()
            val bounds = last.fetchSemanticsNode().boundsInWindow
            val keyboard = requireNotNull(imeBounds())
            assertTrue("Last search overlaps keyboard: $bounds, $keyboard", bounds.bottom <= keyboard.top + 1f)
            last.performClick()
            field.assertTextContains("사진 정리")
            compose.onNodeWithContentDescription("검색어 지우기").performClick()
            compose.onNodeWithText("전시").performScrollTo().performClick()
            compose.onNodeWithText("3개").assertIsDisplayed()
            snapshot("results")
            compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("주말 전시 일정 확인"))
            compose.onNodeWithText("주말 전시 일정 확인").assertIsDisplayed()
            field.performTextReplacement("도서관")
            compose.onNodeWithText("전시 도록 반납").assertExists()
            field.performTextReplacement("개인")
            compose.onNodeWithTag("search-shortcut/p").assertIsDisplayed().performClick()
            compose.runOnIdle { assertEquals("p", opened) }
            field.performTextReplacement("새 목록")
            val results = compose.onNode(hasScrollToIndexAction())
            results.performScrollToNode(hasText("바로가기 2개 더 보기"))
            compose.onNodeWithText("바로가기 2개 더 보기").performClick()
            results.performScrollToNode(hasText("새 목록 5"))
            compose.onNodeWithTag("search-shortcut/sample-5").assertIsDisplayed().performClick()
            compose.runOnIdle { assertEquals("sample-5", opened) }
            field.performTextReplacement("#여행")
            snapshot("shortcuts")
            compose.onNodeWithTag("search-shortcut/tag:travel").assertIsDisplayed().performClick()
            compose.runOnIdle { assertEquals("tag:travel", opened) }
            compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("기차표 확인"))
            compose.onNodeWithText("기차표 확인").performClick()
            compose.runOnIdle {
                assertEquals("d", opened)
                assertEquals("#여행", savedQuery)
                ThemeState.applyStyleSkin(StyleSkin.LAVENDER)
                ThemeState.applyTheme(name, TickBlue, true)
            }
            field.performTextReplacement("찾을 수 없는 검색어")
            compose.onNodeWithText("검색 결과가 없어요").assertIsDisplayed()
            snapshot("none")
            compose.onNodeWithContentDescription("검색어 지우기").performClick()
            snapshot("dark")
            compose.onNodeWithText("전체 지우기").performClick()
            compose.onNodeWithText("최근 검색").assertDoesNotExist()
            compose.onNodeWithText("무엇을 찾고 있나요?").assertIsDisplayed()
            snapshot("empty")
            compose.runOnUiThread { ThemeState.applyStyleSkin(StyleSkin.SAGE) }
            field.performTextReplacement("전시")
            field.performImeAction()
            compose.runOnIdle { assertEquals("전시", savedQuery) }
            snapshot("sage")
            compose.runOnUiThread {
                ThemeState.applyStyleSkin(StyleSkin.CLASSIC)
                ThemeState.applyTheme(name, androidx.compose.ui.graphics.Color(0xFFD5DBDB), false)
            }
            snapshot("classic")
        } finally {
            compose.runOnUiThread {
                ThemeState.applyTheme(name, accent, oldDark)
                ThemeState.updateFollowSystemDark(oldFollow)
                ThemeState.applyStyleSkin(oldSkin)
            }
        }
    }
}
