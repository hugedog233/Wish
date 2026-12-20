package com.mt.wish.ui.components

fun formatRemaining(millis: Long): String {
    if (millis <= 0) return "已完成"
    val totalMinutes = (millis + 59_999) / 60_000
    val days = totalMinutes / (24 * 60)
    val hours = (totalMinutes % (24 * 60)) / 60
    val minutes = totalMinutes % 60
    val builder = StringBuilder()
    if (days > 0) builder.append("${days}天")
    if (hours > 0) builder.append("${hours}小时")
    if (minutes > 0 || builder.isEmpty()) builder.append("${minutes}分钟")
    return builder.toString()
}

/** Formats an epoch timestamp as HH:mm in UTC+8 (CN server time used by most profiles). */
fun formatClock(epochMillis: Long, offsetHours: Int = 8): String {
    val shifted = epochMillis + offsetHours * 3_600_000L
    val totalSeconds = shifted / 1000
    val hour = ((totalSeconds / 3600) % 24).toInt()
    val minute = ((totalSeconds / 60) % 60).toInt()
    val hh = if (hour < 10) "0$hour" else "$hour"
    val mm = if (minute < 10) "0$minute" else "$minute"
    return "$hh:$mm"
}

fun formatEtaText(etaAt: Long?, now: Long): String? {
    if (etaAt == null) return null
    val remaining = etaAt - now
    return if (remaining <= 0) "已完成" else "${formatRemaining(remaining)}后 · ${formatClock(etaAt)}"
}

fun formatPercent(value: Float): String = "${(value * 100).toInt()}%"
