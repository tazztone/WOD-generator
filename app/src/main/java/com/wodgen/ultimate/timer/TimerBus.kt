package com.wodgen.ultimate.timer

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow

data class TimerNotice(
    val title: String,
    val text: String,
    val isPaused: Boolean,
    val pauseLabel: String,
    val resumeLabel: String
)

object TimerBus {
    val notice = MutableStateFlow<TimerNotice?>(null)
    val commands = MutableSharedFlow<String>(extraBufferCapacity = 4)

    const val CMD_TOGGLE_PAUSE = "toggle_pause"
}
