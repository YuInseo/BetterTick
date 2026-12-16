package com.bettertick.recorder

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import java.io.File
import java.io.IOException

@Composable
internal fun TranscriptSettingsCard(config: TranscriptConfig?, onSave: (TranscriptConfig?) -> Unit) {
    var edit by remember { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("가사형 자막 · OpenAI", style = MaterialTheme.typography.titleMedium)
            Text(
                if (config == null) "자막 서버를 연결하면 녹음을 글로 바꿀 수 있어요."
                else if (config.automatic) "재생할 때 새 자막을 자동으로 만들어요."
                else "가사형 자막 화면에서 직접 변환을 시작해요.",
                style = MaterialTheme.typography.bodySmall,
            )
            Row {
                OutlinedButton(onClick = { edit = true }) { Text("서버 설정") }
                if (config != null) TextButton(onClick = { onSave(null) }) { Text("연결 정보 지우기") }
            }
        }
    }
    if (edit) {
        var server by remember { mutableStateOf(config?.server.orEmpty()) }
        var pairing by remember { mutableStateOf(config?.pairing.orEmpty()) }
        var automatic by remember { mutableStateOf(config?.automatic ?: false) }
        val updated = TranscriptConfig.create(server, pairing, automatic)
        AlertDialog(
            onDismissRequest = { edit = false },
            title = { Text("OpenAI 자막 서버") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("ChatGPT 로그인과 별개예요. 직접 운영하는 HTTPS 자막 서버 주소와 연결 코드가 필요해요.")
                    OutlinedTextField(
                        value = server, onValueChange = { server = it.take(512); automatic = false },
                        label = { Text("HTTPS 서버 주소") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    )
                    OutlinedTextField(
                        value = pairing, onValueChange = { pairing = it.take(128); automatic = false },
                        label = { Text("서버 연결 코드 (API 키 아님)") }, singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("재생할 때 자동으로 변환", Modifier.weight(1f))
                        Switch(checked = automatic, onCheckedChange = { automatic = it })
                    }
                    Text(
                        "변환하면 음성이 지정한 서버를 거쳐 OpenAI로 전송되고 API 비용이 발생할 수 있어요. 공유할 권한이 있는 녹음만 선택해 주세요.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            },
            confirmButton = { TextButton(enabled = updated != null, onClick = { updated?.let(onSave); edit = false }) { Text("저장") } },
            dismissButton = { TextButton(onClick = { edit = false }) { Text("취소") } },
        )
    }
}

@Composable
internal fun TranscriptPlayer(
    file: File, title: String, player: PlayerHolder, config: TranscriptConfig?,
    onDismiss: () -> Unit, onSettings: () -> Unit,
) {
    val context = LocalContext.current
    val client = remember(context) { TranscriptClient(context) }
    var lines by remember(file) { mutableStateOf<List<TranscriptLine>?>(null) }
    var busy by remember(file) { mutableStateOf(false) }
    var progress by remember(file) { mutableStateOf("") }
    var failure by remember(file) { mutableStateOf<String?>(null) }
    var manual by remember(file) { mutableIntStateOf(0) }
    var confirm by remember(file) { mutableStateOf(false) }
    var autoRequest by remember(file) { mutableStateOf(player.playing == file.name) }
    var position by remember(file) { mutableLongStateOf(player.position(file)) }
    var follow by remember(file) { mutableStateOf(true) }
    val listState = rememberLazyListState()
    val loaded = lines
    val active = if (loaded == null) -1 else activeTranscriptLine(loaded, position)
    LaunchedEffect(file, manual, config, autoRequest) {
        val cached = client.load(file)
        if (cached != null) {
            lines = cached
            return@LaunchedEffect
        }
        if (config == null || (manual == 0 && (!config.automatic || !autoRequest))) return@LaunchedEffect
        failure = null
        busy = true
        progress = "자막 확인 중…"
        try {
            lines = client.generate(file, config, retry = manual > 0) { progress = it }
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            failure = e.message?.takeIf { it.any { c -> c in '가'..'힣' } }
                ?: "자막 서버에 연결하지 못했어요. 서버 주소와 인터넷을 확인해 주세요."
        } catch (_: Exception) {
            failure = "자막 응답을 읽지 못했어요."
        } finally {
            busy = false
        }
    }
    LaunchedEffect(file, player.playing) {
        if (config?.automatic == true && player.playing == file.name) autoRequest = true
        position = player.position(file)
        while (player.playing == file.name) {
            delay(180)
            position = player.position(file)
        }
    }
    LaunchedEffect(active, follow) {
        if (follow && active >= 0) listState.animateScrollToItem((active - 1).coerceAtLeast(0))
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("가사형 자막", style = MaterialTheme.typography.headlineSmall)
                        Text(title, style = MaterialTheme.typography.bodySmall)
                    }
                    TextButton(onClick = onDismiss) { Text("닫기") }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilledTonalButton(onClick = { player.togglePause(file); position = player.position(file) }) {
                        Text(if (player.playing == file.name) "일시정지" else "재생")
                    }
                    Text(formatDuration(position))
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { follow = !follow }) { Text(if (follow) "따라가기 켜짐" else "따라가기 꺼짐") }
                }
                HorizontalDivider()
                if (loaded != null) {
                    Text("자막 시간은 말하기 구간 기준이라 실제 발화와 조금 다를 수 있어요.",
                        style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(vertical = 8.dp))
                    if (loaded.isEmpty()) Text("변환된 말소리를 찾지 못했어요.")
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        state = listState,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        itemsIndexed(loaded) { i, line ->
                            Row(
                                Modifier.fillMaxWidth().background(
                                    if (i == active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                    RoundedCornerShape(12.dp),
                                ).clickable {
                                    player.playFrom(file, line.startMs)
                                    position = line.startMs
                                }.padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(formatDuration(line.startMs), style = MaterialTheme.typography.labelMedium)
                                Text(line.text, fontWeight = if (i == active) FontWeight.Bold else FontWeight.Normal)
                            }
                        }
                    }
                } else {
                    Spacer(Modifier.height(14.dp))
                    if (busy) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        Text(progress, modifier = Modifier.padding(top = 10.dp))
                        Text("변환을 기다리는 동안 녹음은 들을 수 있어요.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        Text(failure ?: "음성을 변환하면 여기에서 자막을 보며 들을 수 있어요.")
                        if (config == null) TextButton(onClick = onSettings) { Text("자막 서버 설정") }
                        else FilledTonalButton(onClick = { confirm = true }) { Text(if (failure == null) "자막 만들기" else "다시 확인") }
                    }
                }
            }
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("이 녹음을 자막으로 바꿀까?") },
        text = { Text("파일이 연결한 서버와 OpenAI로 전송돼요. 진행 중이면 상태만 확인하고, 실패한 작업을 다시 시작하면 API 비용이 추가로 들 수 있어요.") },
        confirmButton = { TextButton(onClick = { confirm = false; manual++ }) { Text("변환") } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("취소") } },
    )
}
