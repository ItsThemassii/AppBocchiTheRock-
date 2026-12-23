package com.bocchifan.app.ui.update

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.bocchifan.app.R
import com.bocchifan.app.data.AppUpdater
import com.bocchifan.app.data.AppUpdater.State
import com.bocchifan.app.ui.components.StickerCard
import com.bocchifan.app.ui.components.UiSound
import com.bocchifan.app.ui.theme.BocchiPink
import com.bocchifan.app.ui.theme.BocchiPinkDeep
import com.bocchifan.app.ui.theme.Ink
import com.bocchifan.app.ui.theme.InkSoft
import com.bocchifan.app.ui.theme.NijikaYellow

/**
 * Estado de la actualización con su botón: "Buscar actualización", la barra de descarga, "Instalar"…
 * Se usa en Ajustes y dentro del aviso de nueva versión.
 */
@Composable
fun UpdatePanel(modifier: Modifier = Modifier) {
    val state by AppUpdater.state
    UpdatePanelContent(state, modifier)
}

/** Igual que [UpdatePanel] pero con un estado concreto (lo usan las capturas automáticas). */
@Composable
internal fun UpdatePanelContent(state: State, modifier: Modifier = Modifier, textColor: Color = Ink, softColor: Color = InkSoft) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when (val s = state) {
            State.Idle -> UpdateButton(stringResource(R.string.update_check), NijikaYellow) { AppUpdater.checkNow() }
            State.Checking -> Message(stringResource(R.string.update_checking), softColor)
            State.UpToDate -> {
                Message(stringResource(R.string.update_up_to_date), textColor)
                UpdateButton(stringResource(R.string.update_check_again), Color.White) { AppUpdater.checkNow() }
            }
            is State.Available -> {
                Message(stringResource(R.string.update_available, s.release.version, s.release.sizeMb), textColor)
                Message(stringResource(R.string.update_wifi_hint), softColor)
                UpdateButton(stringResource(R.string.update_download), BocchiPink) { AppUpdater.download(s.release) }
            }
            is State.Downloading -> {
                val percent = (s.progress.coerceAtLeast(0f) * 100).toInt()
                Message(stringResource(R.string.update_downloading, percent), textColor)
                ProgressBar(s.progress)
            }
            is State.Ready -> {
                Message(stringResource(R.string.update_ready), textColor)
                UpdateButton(stringResource(R.string.update_install), BocchiPink) { AppUpdater.install() }
            }
            is State.NeedsPermission -> {
                Message(stringResource(R.string.update_permission), textColor)
                UpdateButton(stringResource(R.string.update_grant), BocchiPink) { AppUpdater.install() }
            }
            is State.Failed -> {
                val text = when (s.failure) {
                    AppUpdater.Failure.Network -> R.string.update_error_network
                    AppUpdater.Failure.Server -> R.string.update_error_server
                    AppUpdater.Failure.Download -> R.string.update_error_download
                }
                Message(stringResource(text), textColor)
                UpdateButton(stringResource(R.string.update_retry), NijikaYellow) { AppUpdater.checkNow() }
            }
        }
    }
}

/** Aviso que aparece al abrir la app cuando hay una versión nueva en GitHub. */
@Composable
fun UpdatePrompt() {
    val show by AppUpdater.showPrompt
    val state by AppUpdater.state
    val release = when (val s = state) {
        is State.Available -> s.release
        is State.Downloading -> s.release
        is State.Ready -> s.release
        is State.NeedsPermission -> s.release
        else -> null
    }
    if (!show || release == null) return
    val dismiss = { AppUpdater.showPrompt.value = false }
    Dialog(onDismissRequest = dismiss) {
        StickerCard(color = Color.White) {
            Column(Modifier.padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    stringResource(R.string.update_available_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = BocchiPinkDeep,
                    textAlign = TextAlign.Center,
                )
                if (release.notes.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        stringResource(R.string.update_whats_new),
                        style = MaterialTheme.typography.labelLarge,
                        color = Ink,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        release.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSoft,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 160.dp)
                            .verticalScroll(rememberScrollState()),
                    )
                }
                Spacer(Modifier.height(12.dp))
                UpdatePanel(Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                val later = if (state is State.Downloading) R.string.update_background else R.string.update_later
                UpdateButton(stringResource(later), Color.White, sound = UiSound.Back, onClick = dismiss)
            }
        }
    }
}

@Composable
private fun Message(text: String, color: Color) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = color)
}

@Composable
private fun UpdateButton(label: String, color: Color, sound: UiSound = UiSound.Tap, onClick: () -> Unit) {
    StickerCard(color = color, shadow = 3.dp, showTape = false, sound = sound, onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Text(
            label,
            color = Ink,
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
        )
    }
}

@Composable
private fun ProgressBar(progress: Float) {
    val shape = RoundedCornerShape(50)
    Box(
        Modifier
            .fillMaxWidth()
            .height(12.dp)
            .clip(shape)
            .background(BocchiPink.copy(alpha = 0.3f)),
    ) {
        Row(
            Modifier
                .fillMaxWidth(if (progress < 0f) 0.05f else progress.coerceAtLeast(0.02f))
                .height(12.dp)
                .clip(shape)
                .background(BocchiPinkDeep),
        ) {}
    }
}
