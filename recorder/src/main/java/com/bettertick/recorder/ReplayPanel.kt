package com.bettertick.recorder

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Composable
internal fun ReplayPanel(replay: ReplayState.Status, regularRecording: Boolean, onStart: (Int) -> Unit) {
    val ctx = LocalContext.current
    val prefs = remember(ctx) { ctx.getSharedPreferences("replay_ui", 0) }
    var seconds by rememberSaveable { mutableIntStateOf(prefs.getInt("seconds", 30)) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("리플레이 녹음", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                if (replay.active) TextButton(
                    enabled = !replay.stopping,
                    onClick = { ReplayService.send(ctx, ReplayService.STOP) },
                ) { Text("끄기") }
            }
            if (replay.active) {
                Text(
                    if (replay.stopping) "마이크 종료 중"
                    else if (!replay.listening) "마이크 시작 중"
                    else "마이크 사용 중 · ${formatDuration(replay.availableMs)} / ${replay.seconds}초",
                    style = MaterialTheme.typography.bodyMedium,
                )
                LinearProgressIndicator(
                    progress = { (replay.availableMs / (replay.seconds * 1000f)).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                )
                FilledTonalButton(
                    enabled = replay.listening && !replay.saving && replay.availableMs >= 100,
                    onClick = { ReplayService.send(ctx, ReplayService.SAVE) },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (replay.saving) "저장 중…" else "직전 ${replay.seconds}초 저장") }
                TextButton(
                    enabled = replay.listening && replay.availableMs >= 100,
                    onClick = { ReplayService.send(ctx, ReplayService.MARK) },
                ) { Text("책갈피 표시") }
                Text("끄면 아직 저장하지 않은 소리는 사라져요. 알림에서도 저장하거나 끌 수 있어요.",
                    style = MaterialTheme.typography.bodySmall)
            } else {
                Text(
                    if (regularRecording) "일반 녹음을 중지한 뒤 켤 수 있어요."
                    else "켜둔 동안 최근 소리만 기억하고, 버튼을 누른 순간의 직전 구간만 휴대폰에 저장해요.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    replayIntervals.forEach { n ->
                        FilterChip(
                            selected = n == seconds, enabled = !regularRecording,
                            onClick = { seconds = n; prefs.edit().putInt("seconds", n).apply() },
                            label = { Text(if (n >= 60) "${n / 60}분" else "${n}초") },
                        )
                    }
                }
                OutlinedButton(enabled = !regularRecording, onClick = { onStart(seconds) }) { Text("리플레이 켜기") }
            }
            replay.message?.let { message ->
                Text(
                    message,
                    color = if (replay.error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}
