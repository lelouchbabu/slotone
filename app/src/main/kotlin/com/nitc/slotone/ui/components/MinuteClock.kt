package com.nitc.slotone.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

@Composable
fun currentMinute(): LocalDateTime = produceState(LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES)) {
    while (true) {
        delay(60_000L - System.currentTimeMillis() % 60_000L)
        value = LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES)
    }
}.value
