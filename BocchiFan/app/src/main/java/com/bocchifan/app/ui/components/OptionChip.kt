package com.bocchifan.app.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.bocchifan.app.ui.theme.BocchiPink
import com.bocchifan.app.ui.theme.Ink

/** Opción para elegir: se pinta y se "hunde" cuando está elegida. */
@Composable
fun OptionChip(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    StickerCard(
        color = if (selected) BocchiPink else Color.White,
        shadow = if (selected) 1.dp else 4.dp,
        showTape = false,
        onClick = onClick,
        modifier = modifier,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = Ink,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 4.dp),
        )
    }
}
