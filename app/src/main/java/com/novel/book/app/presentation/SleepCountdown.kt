package com.novel.book.app.presentation

import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal fun remainingSleepSeconds(deadline: Long, now: Long) =
    ((deadline - now).coerceAtLeast(0L).plus(999L) / 1000L).toInt()

internal fun sleepClock(seconds: Int) =
    listOf(seconds / 3600, seconds / 60 % 60, seconds % 60).joinToString(":") { it.toString().padStart(2, '0') }

internal class SleepCountdown(private val scope: CoroutineScope) {
    private val ticks = MutableStateFlow(0)
    val remaining = ticks.asStateFlow()
    private var job: Job? = null

    fun cancel() {
        job?.cancel()
        job = null
        ticks.value = 0
    }

    fun set(seconds: Int, onTick: (Int) -> Unit) {
        cancel()
        if (seconds <= 0) return
        ticks.value = seconds
        val deadline = SystemClock.elapsedRealtime() + seconds * 1000L
        job = scope.launch {
            while (true) {
                val now = SystemClock.elapsedRealtime()
                val left = remainingSleepSeconds(deadline, now)
                ticks.value = left
                onTick(left)
                if (left == 0) break
                delay(deadline - now - (left - 1) * 1000L)
            }
        }
    }
}
