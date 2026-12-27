package com.bettertick

import com.bettertick.ui.theme.TextPrimary
import com.bettertick.ui.theme.TextSecondary
import com.bettertick.ui.theme.TextTertiary
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bettertick.data.export.DiaryTxtExporter
import com.bettertick.data.model.DiaryEntry
import com.bettertick.data.repository.AuthRepository
import com.bettertick.data.repository.DiaryDraftRepository
import com.bettertick.data.repository.DiaryRepository
import kotlinx.coroutines.delay
import com.bettertick.ui.screens.tasks.QuickAddViewModel
import com.bettertick.ui.screens.tasks.components.rememberQuickAddEditorState
import com.bettertick.ui.screens.tasks.components.TaskInputSheet
import com.bettertick.ui.theme.BetterTickTheme
import com.bettertick.ui.theme.ThemeState
import com.bettertick.ui.theme.skinHeader
import com.bettertick.ui.theme.DarkSurface
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class QuickAddDiaryViewModel @Inject constructor(
    private val diaryRepository: DiaryRepository,
    private val draftRepository: DiaryDraftRepository,
    private val txtExporter: DiaryTxtExporter
) : ViewModel() {
    private val _todayEntry = MutableStateFlow<DiaryEntry?>(null)
    val todayEntry: StateFlow<DiaryEntry?> = _todayEntry.asStateFlow()

    private val _isLoaded = MutableStateFlow(false)
    val isLoaded: StateFlow<Boolean> = _isLoaded.asStateFlow()

    val todayDraft: String? get() = draftRepository.getDraft(LocalDate.now().toString())

    init {
        viewModelScope.launch {
            diaryRepository.observeEntryForDate(LocalDate.now().toString())
                .collect { entry ->
                    _todayEntry.value = entry
                    _isLoaded.value = true
                }
        }
    }

    fun saveDraft(content: String) {
        if (content.isBlank()) return
        draftRepository.saveDraft(LocalDate.now().toString(), content)
    }

    fun deleteDraft() {
        draftRepository.deleteDraft(LocalDate.now().toString())
    }

    fun save(content: String) {
        if (content.isBlank()) return
        viewModelScope.launch {
            val existing = _todayEntry.value
            val entry = existing?.copy(content = content)
                ?: DiaryEntry(dateStr = LocalDate.now().toString(), content = content)
            diaryRepository.saveEntry(entry)
            draftRepository.deleteDraft(LocalDate.now().toString())
            txtExporter.export(entry)
        }
    }
}

@AndroidEntryPoint
class QuickAddActivity : ComponentActivity() {
    @Inject lateinit var auth: AuthRepository
    private var initialDay by mutableStateOf(LocalDate.now())

    companion object {
        // Glance PendingIntents are identified by their data URI, not their extras.
        internal fun widgetIntent(context: Context, day: LocalDate, widgetId: Int) =
            Intent(context, QuickAddActivity::class.java).apply {
                action = "com.bettertick.QUICK_ADD"
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                data = Uri.parse("bettertick://widget/quick-add/$day?w=$widgetId")
            }

        internal fun initialTaskDay(intent: Intent, today: LocalDate = LocalDate.now()): LocalDate {
            val uri = intent.data ?: return today
            if (uri.scheme != "bettertick" || uri.host != "widget" ||
                uri.pathSegments.size != 2 || uri.pathSegments.first() != "quick-add") return today
            return runCatching { LocalDate.parse(uri.lastPathSegment) }
                .getOrNull()?.takeIf { it.year in 1..9999 } ?: today
        }
    }

    // The overlay is singleInstance. A second tap may reuse an existing Activity.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        initialDay = initialTaskDay(intent)
    }

    @Suppress("DEPRECATION")
    private fun enableLockScreenDisplay() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val km = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
            if (km.isKeyguardLocked) {
                km.requestDismissKeyguard(this, null)
            }
        } else {
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
            )
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (auth.currentUser == null) {
            Toast.makeText(this, "앱에서 로그인한 뒤 다시 추가해 주세요.", Toast.LENGTH_LONG).show()
            finish()
            return
        }
        initialDay = initialTaskDay(intent)
        enableLockScreenDisplay()
        enableEdgeToEdge()
        setContent {
            BetterTickTheme {
                com.bettertick.update.ProtectEditFromUpdate()
                val taskVm: QuickAddViewModel = hiltViewModel()
                val diaryVm: QuickAddDiaryViewModel = hiltViewModel()
                var selectedTab by remember { mutableStateOf(0) }
                val taskDraft = rememberQuickAddEditorState()
                val diaryDraft = remember { QuickDiaryEditorState() }
                val todayEntry by diaryVm.todayEntry.collectAsState()
                val restoredDiaryDraft = remember { diaryVm.todayDraft }
                val saveState by taskVm.overlaySave.collectAsState()
                val saving = saveState == QuickAddViewModel.OverlaySave.SAVING
                BackHandler(enabled = saving) { }
                LaunchedEffect(saveState) {
                    if (saveState == QuickAddViewModel.OverlaySave.SAVED) finish()
                }

                // Full-screen dim, also behind the status and navigation bars (a dialog
                // window left undimmed strips there) — tap outside to close.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.45f))
                        .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                            if (!saving) finish()
                        }
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .imePadding(),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        // Full width, right on the keyboard (no gap showing the home screen).
                        Surface(
                            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                            color = DarkSurface,
                            shadowElevation = 12.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                // Taps on the sheet don't close it.
                                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                        ) {
                            // The sheet runs to the screen bottom; its content stays above the nav bar.
                            Column(Modifier.navigationBarsPadding()) {
                                QuickAddTabRow(
                                    selectedTab = selectedTab,
                                    onTabSelected = { if (!saving) selectedTab = it }
                                )
                                HorizontalDivider(color = TextPrimary.copy(alpha = 0.06f))
                                when (selectedTab) {
                                    0 -> {
                                        val qaLists by taskVm.lists.collectAsState()
                                        val qaTags by taskVm.tags.collectAsState()
                                        if (saveState == QuickAddViewModel.OverlaySave.FAILED) {
                                            Text("저장하지 못했어요. 로그인 상태를 확인하고 다시 추가해 주세요.",
                                                color = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp))
                                        }
                                        if (saving) androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
                                        TaskInputSheet(
                                            initialDate = initialDay,
                                            editorState = taskDraft,
                                            onAddTask = taskVm::saveFromOverlay,
                                            onDismiss = { if (!saving) finish() },
                                            lists = qaLists,
                                            tags = qaTags,
                                            onCreateTag = { taskVm.createTag(it) }
                                        )
                                    }
                                    else -> QuickDiarySheet(
                                        todayEntry = todayEntry,
                                        diskDraft = restoredDiaryDraft,
                                        editor = diaryDraft,
                                        onSaveDraft = diaryVm::saveDraft,
                                        onSave = { content ->
                                            diaryVm.save(content)
                                            finish()
                                        },
                                        onDismiss = { finish() }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun QuickAddTabRow(
    selectedTab: Int,
    onTabSelected: (Int) -> Unit
) {
    val cozy = ThemeState.styleSkin.isCozy
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .skinHeader()
            .padding(start = 8.dp, end = 8.dp, top = 4.dp),
        horizontalArrangement = Arrangement.Start
    ) {
        listOf("할일", "일기").forEachIndexed { index, label ->
            val isSelected = selectedTab == index
            Column(
                modifier = Modifier
                    .clickable { onTabSelected(index) }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    color = if (cozy) TextPrimary.copy(alpha = if (isSelected) 1f else .76f)
                        else if (isSelected) MaterialTheme.colorScheme.primary else TextSecondary
                )
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .width(28.dp)
                        .height(2.dp)
                        .background(
                            if (!isSelected) Color.Transparent else if (cozy) TextPrimary else MaterialTheme.colorScheme.primary,
                            RoundedCornerShape(1.dp)
                        )
                )
            }
        }
    }
}

/** A null edit is untouched; an empty edit was intentionally cleared in this session. */
internal class QuickDiaryEditorState {
    var edit by mutableStateOf<String?>(null)

    fun content(todayEntry: DiaryEntry?, diskDraft: String?): String = edit ?: todayEntry?.content ?: diskDraft.orEmpty()
}

@Composable
internal fun QuickDiarySheet(
    todayEntry: DiaryEntry?,
    diskDraft: String?,
    editor: QuickDiaryEditorState,
    onSaveDraft: (String) -> Unit,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val isEditing = todayEntry != null
    val text = editor.content(todayEntry, diskDraft)
    val focusRequester = remember { FocusRequester() }
    val dateLabel = LocalDate.now().format(
        DateTimeFormatter.ofPattern("M월 d일 (E)", Locale.KOREAN)
    )

    // Auto-save draft after 1.5s of inactivity
    LaunchedEffect(text) {
        if (text.isNotBlank()) {
            delay(1500)
            onSaveDraft(text)
        }
    }

    // Save draft on dismiss if text is non-blank
    val handleDismiss = {
        if (text.isNotBlank()) onSaveDraft(text)
        onDismiss()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 12.dp, bottom = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isEditing) "오늘의 일기 · 수정 중" else "오늘의 일기",
                style = MaterialTheme.typography.bodySmall,
                color = if (isEditing) MaterialTheme.colorScheme.primary.copy(alpha = 0.8f)
                        else TextSecondary
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = dateLabel,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }

        Spacer(Modifier.height(14.dp))

        BasicTextField(
            value = text,
            onValueChange = { editor.edit = it },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 80.dp, max = 220.dp)
                .focusRequester(focusRequester),
            textStyle = TextStyle(
                fontSize = 16.sp,
                color = MaterialTheme.colorScheme.onBackground,
                lineHeight = 26.sp
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            decorationBox = { inner ->
                if (text.isEmpty()) {
                    Text(
                        "오늘 하루는 어땠나요?",
                        style = TextStyle(fontSize = 16.sp, color = TextTertiary)
                    )
                }
                inner()
            }
        )

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = handleDismiss) {
                Text("취소", color = TextSecondary)
            }
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = { if (text.isNotBlank()) onSave(text) else onDismiss() },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Text(if (isEditing) "수정" else "저장")
            }
        }
    }

    LaunchedEffect(Unit) { focusRequester.requestFocus() }
}
