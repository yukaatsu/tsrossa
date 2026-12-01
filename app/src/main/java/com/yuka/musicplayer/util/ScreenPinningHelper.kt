package com.yuka.musicplayer.util

import android.content.Context
import android.content.ContextWrapper
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Stable

fun Context.findComponentActivity(): ComponentActivity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is ComponentActivity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

@Stable
class ScreenPinningState(
    val isTaskLocked: Boolean,
    val toggleLockTask: () -> Unit
)
