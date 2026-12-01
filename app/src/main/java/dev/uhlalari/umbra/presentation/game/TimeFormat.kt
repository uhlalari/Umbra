package dev.uhlalari.umbra.presentation.game

fun formatElapsed(millis: Long): String {
    val totalSeconds = millis.coerceAtLeast(0L) / 1_000L
    return "%02d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}
