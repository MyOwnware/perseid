package app.myownware.perseid.feature.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.state.rememberPlaybackSpeedState
import app.myownware.perseid.R
import app.myownware.perseid.core.design.DesignSize
import app.myownware.perseid.core.design.choiceChipColors
import app.myownware.perseid.core.locale.formatSpeed
import app.myownware.perseid.core.locale.ltrToken
import app.myownware.perseid.core.player.SLEEP_END_OF_FILE
import app.myownware.perseid.core.player.SLEEP_OFF
import kotlinx.coroutines.delay

@Composable
internal fun PlayerOptions(playback: Playback) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(DesignSize.Small, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SpeedChip(playback)
        SleepChip(playback)
        RepeatButton(playback.player)
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun SpeedChip(playback: Playback) {
    val state = rememberPlaybackSpeedState(playback.player)
    val locale = LocalConfiguration.current.locales[0]
    var open by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = state.playbackSpeed != 1f,
            onClick = { open = true },
            enabled = state.isEnabled,
            label = { Text(ltrToken(formatSpeed(state.playbackSpeed, locale), locale)) },
            modifier = Modifier.heightIn(min = DesignSize.TouchTarget),
            colors = choiceChipColors(),
        )
        DropdownMenu(open, { open = false }) {
            PlaybackSpeeds.forEach { speed ->
                DropdownMenuItem(text = { Text(ltrToken(formatSpeed(speed, locale), locale)) }, onClick = {
                    open = false
                    state.updatePlaybackSpeed(speed)
                })
            }
        }
    }
}

@Composable
private fun SleepChip(playback: Playback) {
    val ends = playback.sleepEnds.value
    var open by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = ends != SLEEP_OFF,
            onClick = { open = true },
            label = { Text(sleepLabel(ends)) },
            modifier = Modifier.heightIn(min = DesignSize.TouchTarget),
            leadingIcon = { Icon(painterResource(R.drawable.ic_bedtime), null, Modifier.size(18.dp)) },
            colors = choiceChipColors(),
        )
        DropdownMenu(open, { open = false }) {
            SleepChoices.forEach { minutes ->
                DropdownMenuItem(text = { Text(sleepChoiceLabel(minutes)) }, onClick = {
                    open = false
                    playback.setSleep(minutes)
                })
            }
        }
    }
}

@Composable
private fun sleepLabel(ends: Long): String =
    when (ends) {
        SLEEP_OFF -> stringResource(R.string.player_sleep)
        SLEEP_END_OF_FILE -> stringResource(R.string.player_sleep_end_of_file)
        else -> stringResource(R.string.player_sleep_minutes, minutesLeft(ends).toString())
    }

@Composable
private fun sleepChoiceLabel(minutes: Long): String =
    when (minutes) {
        SLEEP_OFF -> stringResource(R.string.player_sleep_off)
        SLEEP_END_OF_FILE -> stringResource(R.string.player_sleep_end_of_file)
        else -> stringResource(R.string.player_sleep_minutes, minutes.toString())
    }

@Composable
private fun minutesLeft(ends: Long): Long {
    val now by produceState(System.currentTimeMillis(), ends) {
        while (true) {
            value = System.currentTimeMillis()
            delay(SLEEP_TICK_MS)
        }
    }
    return sleepMinutesLeft(ends, now)
}

internal fun sleepMinutesLeft(
    ends: Long,
    now: Long,
): Long = ((ends - now).coerceAtLeast(0) + MINUTE_MS - 1) / MINUTE_MS

private const val SPEED_STEP = 0.25f
private const val SLOWEST_STEPS = 2
private const val FASTEST_STEPS = 8
private const val QUARTER_HOUR = 15L
private const val HALF_HOUR = 30L
private const val HOUR = 60L
private val PlaybackSpeeds = (SLOWEST_STEPS..FASTEST_STEPS).map { it * SPEED_STEP }
private val SleepChoices = listOf(SLEEP_OFF, QUARTER_HOUR, HALF_HOUR, HOUR, SLEEP_END_OF_FILE)
private const val SLEEP_TICK_MS = 1_000L
private const val MINUTE_MS = 60_000L
