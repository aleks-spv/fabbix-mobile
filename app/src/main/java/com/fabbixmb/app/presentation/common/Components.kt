package com.fabbixmb.app.presentation.common

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fabbixmb.app.R
import com.fabbixmb.app.domain.model.HostAvailability
import com.fabbixmb.app.domain.model.Severity
import com.fabbixmb.app.theme.OnSeverity
import com.fabbixmb.app.theme.StatusAvailable
import com.fabbixmb.app.theme.StatusUnavailable
import com.fabbixmb.app.theme.StatusUnknown

@Composable
fun SymbolIcon(@DrawableRes icon: Int, description: String?, modifier: Modifier = Modifier, tint: Color = LocalContentColor.current) {
    Icon(painterResource(icon), description, modifier, tint)
}

/** The launcher icon as a round badge. */
@Composable
fun AppLogo(size: Dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size).clip(CircleShape).background(colorResource(R.color.ic_launcher_background)), Alignment.Center) {
        // A launcher shows the middle 72 of the 108 units.
        Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.requiredSize(size * 1.5f))
    }
}

@Composable
fun SeverityBadge(severity: Severity, modifier: Modifier = Modifier) {
    Text(
        text = stringResource(severity.labelRes),
        modifier = modifier
            .clip(CircleShape)
            .background(severity.color)
            .padding(horizontal = 10.dp, vertical = 3.dp),
        style = MaterialTheme.typography.labelMediumEmphasized,
        color = OnSeverity,
        maxLines = 1
    )
}

val HostAvailability.color: Color
    get() = when (this) {
        HostAvailability.AVAILABLE -> StatusAvailable
        HostAvailability.UNAVAILABLE -> StatusUnavailable
        HostAvailability.UNKNOWN -> StatusUnknown
    }

val HostAvailability.labelRes: Int
    get() = when (this) {
        HostAvailability.AVAILABLE -> R.string.available
        HostAvailability.UNAVAILABLE -> R.string.unavailable
        HostAvailability.UNKNOWN -> R.string.unknown
    }

@Composable
fun StatusDot(availability: HostAvailability, modifier: Modifier = Modifier) {
    val label = stringResource(availability.labelRes)
    Box(
        modifier
            .size(12.dp)
            .background(availability.color, CircleShape)
            .semantics { contentDescription = label }
    )
}

/** Slimmer than the 56dp Material field, so more of the list fits on the screen. */
@Composable
fun SearchField(query: TextFieldState, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val textStyle = MaterialTheme.typography.bodyMedium
    BasicTextField(
        state = query,
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp),
        textStyle = textStyle.copy(color = colors.onSurface),
        lineLimits = TextFieldLineLimits.SingleLine,
        cursorBrush = SolidColor(colors.primary),
        decorator = { input ->
            Row(
                Modifier.heightIn(min = 40.dp).background(colors.surfaceContainerHigh, CircleShape).padding(start = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SymbolIcon(R.drawable.sym_search, null, Modifier.size(20.dp), colors.onSurfaceVariant)
                Box(Modifier.weight(1f).padding(horizontal = 10.dp), Alignment.CenterStart) {
                    if (query.text.isEmpty()) Text(stringResource(R.string.search), style = textStyle, color = colors.onSurfaceVariant)
                    input()
                }
                if (query.text.isNotEmpty()) {
                    IconButton(onClick = { query.clearText() }, Modifier.size(40.dp)) {
                        SymbolIcon(R.drawable.sym_close, stringResource(R.string.clear), Modifier.size(20.dp), colors.onSurfaceVariant)
                    }
                }
            }
        }
    )
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, style = MaterialTheme.typography.titleSmallEmphasized, color = MaterialTheme.colorScheme.primary)
}

/** Compact line that copies its value when tapped. */
@Composable
fun CopyRow(
    value: String,
    modifier: Modifier = Modifier,
    label: String? = null,
    monospace: Boolean = false,
    sensitive: Boolean = false
) {
    val context = LocalContext.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .clickable(onClickLabel = stringResource(R.string.copy)) { context.copyToClipboard(value, sensitive) }
            .heightIn(min = if (label == null) 36.dp else 44.dp)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            if (label != null) {
                Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(
                value,
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = if (monospace) FontFamily.Monospace else null
            )
        }
        Spacer(Modifier.width(12.dp))
        SymbolIcon(R.drawable.sym_content_copy, null, Modifier.size(16.dp), MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Full-area message: empty lists and first-load errors. Without [icon] it shows the app logo. */
@Composable
fun MessageState(
    @DrawableRes icon: Int?,
    title: String,
    modifier: Modifier = Modifier,
    text: String? = null,
    action: (@Composable () -> Unit)? = null
) {
    Column(
        modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (icon == null) {
            AppLogo(128.dp)
        } else {
            Box(
                Modifier
                    .size(96.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, MaterialShapes.Cookie9Sided.toShape()),
                Alignment.Center
            ) {
                SymbolIcon(icon, null, Modifier.size(40.dp), MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }
        Text(title, style = MaterialTheme.typography.titleLargeEmphasized, textAlign = TextAlign.Center)
        if (text != null) {
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        action?.invoke()
    }
}
