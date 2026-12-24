package com.fabbixmb.app.domain.model

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import com.fabbixmb.app.R
import com.fabbixmb.app.theme.*

enum class Severity(
    val id: Int,
    @param:StringRes val labelRes: Int,
    @param:StringRes val shortLabelRes: Int,
    val color: Color
) {
    NOT_CLASSIFIED(0, R.string.severity_not_classified, R.string.severity_not_classified_short, SeverityNotClassified),
    INFO(1, R.string.severity_info, R.string.severity_info_short, SeverityInfo),
    WARNING(2, R.string.severity_warning, R.string.severity_warning_short, SeverityWarning),
    AVERAGE(3, R.string.severity_average, R.string.severity_average_short, SeverityAverage),
    HIGH(4, R.string.severity_high, R.string.severity_high_short, SeverityHigh),
    DISASTER(5, R.string.severity_disaster, R.string.severity_disaster_short, SeverityDisaster);

    companion object {
        fun fromId(id: Int): Severity = entries.firstOrNull { it.id == id } ?: NOT_CLASSIFIED
    }
}
