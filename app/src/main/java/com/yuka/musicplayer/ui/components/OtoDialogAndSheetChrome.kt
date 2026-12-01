package com.yuka.musicplayer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yuka.musicplayer.ui.theme.LocalAccentColor
import com.yuka.musicplayer.ui.theme.OtoBodyFont
import com.yuka.musicplayer.ui.theme.OtoDisplayFont
import com.yuka.musicplayer.ui.theme.m3OnSurface
import com.yuka.musicplayer.ui.theme.m3OnSurfaceVariant

/**
 * Material 3 Expressive Sheet Chrome mirroring Oto Music res/layout/a3.xml:
 * - Uppercase accent eyebrow (11.sp)
 * - Bold display title (22.sp) + optional trailing widget (pill toggle, copy/share, badge)
 * - Optional supporting description
 */
@Composable
fun OtoM3ESheetChrome(
    eyebrow: String? = null,
    title: String,
    description: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val accent = LocalAccentColor.current
    Column(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (!eyebrow.isNullOrBlank()) {
                        Text(
                            text = eyebrow.uppercase(),
                            color = accent,
                            fontFamily = OtoBodyFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            letterSpacing = 1.1.sp,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                    }
                    Text(
                        text = title,
                        color = m3OnSurface(),
                        fontFamily = OtoDisplayFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (trailing != null) {
                    Spacer(modifier = Modifier.width(12.dp))
                    trailing()
                }
            }
            if (!description.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = description,
                    color = m3OnSurfaceVariant(),
                    fontFamily = OtoBodyFont,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        content()
    }
}

/**
 * Material 3 Expressive Dialog Scaffold mirroring Oto Music DialogScaffold (res/layout/i7.xml + cn.xml):
 * - Header with optional contextual icon + bold title + description
 * - Hairline tonal dividers framing body content
 * - 48.dp pill negative/positive action buttons with WCAG AA contrast foreground
 */
@Composable
fun OtoDialogScaffold(
    title: String,
    description: String? = null,
    icon: (@Composable () -> Unit)? = null,
    negativeText: String? = null,
    onNegative: (() -> Unit)? = null,
    positiveText: String,
    onPositive: () -> Unit,
    positiveDestructive: Boolean = false,
    positiveEnabled: Boolean = true,
    modifier: Modifier = Modifier,
    content: (@Composable ColumnScope.() -> Unit)? = null
) {
    val accent = LocalAccentColor.current
    val dividerColor = m3OnSurface().copy(alpha = 0.08f)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (icon != null) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (positiveDestructive) Color(0xFFEF5350).copy(alpha = 0.14f)
                            else accent.copy(alpha = 0.14f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    icon()
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = m3OnSurface(),
                    fontFamily = OtoDisplayFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 19.sp
                )
                if (!description.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = description,
                        color = m3OnSurfaceVariant(),
                        fontFamily = OtoBodyFont,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                }
            }
        }

        if (content != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
                    .height(1.dp)
                    .background(dividerColor)
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 14.dp)
            ) {
                content()
            }
        } else {
            Spacer(modifier = Modifier.height(10.dp))
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(dividerColor)
        )

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!negativeText.isNullOrBlank() && onNegative != null) {
                OtoTonalButton(
                    text = negativeText,
                    onClick = onNegative,
                    filled = false,
                    modifier = Modifier.weight(1f)
                )
            }
            OtoTonalButton(
                text = positiveText,
                onClick = onPositive,
                filled = true,
                destructive = positiveDestructive,
                enabled = positiveEnabled,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
