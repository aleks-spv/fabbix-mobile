package com.fabbixmb.app.theme

import androidx.compose.ui.graphics.Color

// Zabbix severity palette – IDs 0-5
val SeverityNotClassified = Color(0xFF97AAB3)
val SeverityInfo          = Color(0xFF7499FF)
val SeverityWarning       = Color(0xFFFFC859)
val SeverityAverage       = Color(0xFFFFA059)
val SeverityHigh          = Color(0xFFE97659)
val SeverityDisaster      = Color(0xFFE45959)

/** Readable on every severity color; white is not on the yellow and orange ones. */
val OnSeverity = Color(0xFF1B1B1F)

val StatusAvailable   = Color(0xFF34B36A)
val StatusUnavailable = Color(0xFFE5484D)
val StatusUnknown     = Color(0xFF8B8D98)
