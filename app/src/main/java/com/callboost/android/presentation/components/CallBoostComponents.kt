package com.callboost.android.presentation.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.callboost.android.data.models.DashboardStatusLabel
import com.callboost.android.data.models.DeviceCategory
import com.callboost.android.ui.theme.CallBoostBorder
import com.callboost.android.ui.theme.CallBoostElevatedSurface
import com.callboost.android.ui.theme.CallBoostMotion
import com.callboost.android.ui.theme.rememberReducedMotion
import com.callboost.android.ui.theme.CallBoostError
import com.callboost.android.ui.theme.CallBoostErrorContainer
import com.callboost.android.ui.theme.CallBoostPrimaryAccent
import com.callboost.android.ui.theme.CallBoostPrimaryContainer
import com.callboost.android.ui.theme.CallBoostSuccess
import com.callboost.android.ui.theme.CallBoostSuccessContainer
import com.callboost.android.ui.theme.CallBoostSurface
import com.callboost.android.ui.theme.CallBoostTextMuted
import com.callboost.android.ui.theme.CallBoostTextPrimary
import com.callboost.android.ui.theme.CallBoostTextSecondary
import com.callboost.android.ui.theme.CallBoostWarning
import com.callboost.android.ui.theme.CallBoostWarningContainer

/**
 * Technical surface card with subtle border and optional header accent bar.
 */
@Composable
fun TechnicalCard(
    modifier: Modifier = Modifier,
    elevated: Boolean = false,
    accentBorderColor: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val containerColor = if (elevated) CallBoostElevatedSurface else CallBoostSurface
    val animatedBorderColor by animateColorAsState(
        targetValue = accentBorderColor ?: CallBoostBorder,
        animationSpec = CallBoostMotion.fluidSpring(),
        label = "cardBorder"
    )
    val borderBrush = Brush.verticalGradient(
        colors = listOf(
            if (accentBorderColor != null) animatedBorderColor else Color.White.copy(alpha = 0.10f),
            animatedBorderColor.copy(alpha = 0.85f)
        )
    )

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, borderBrush),
        elevation = CardDefaults.cardElevation(defaultElevation = if (elevated) 6.dp else 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            content = content
        )
    }
}

/**
 * Status pill badge for the 8 core CallBoost operational statuses.
 */
@Composable
fun StatusPillBadge(
    statusLabel: DashboardStatusLabel,
    modifier: Modifier = Modifier
) {
    val (bgColor, dotColor, textColor) = when (statusLabel) {
        DashboardStatusLabel.MONITORING -> Triple(CallBoostPrimaryContainer, CallBoostPrimaryAccent, CallBoostTextPrimary)
        DashboardStatusLabel.CALL_DETECTED -> Triple(CallBoostWarningContainer, CallBoostWarning, Color(0xFFFFE5B4))
        DashboardStatusLabel.ACTIVE_CALL -> Triple(CallBoostSuccessContainer, CallBoostSuccess, Color(0xFFC2FBE1))
        DashboardStatusLabel.ENHANCEMENT_AVAILABLE -> Triple(CallBoostSuccessContainer, CallBoostSuccess, Color(0xFFC2FBE1))
        DashboardStatusLabel.EXPERIMENTAL -> Triple(CallBoostWarningContainer, CallBoostWarning, Color(0xFFFFE5B4))
        DashboardStatusLabel.UNSUPPORTED -> Triple(CallBoostErrorContainer, CallBoostError, Color(0xFFFFD8DB))
        DashboardStatusLabel.PERMISSION_REQUIRED -> Triple(CallBoostErrorContainer, CallBoostError, Color(0xFFFFD8DB))
        DashboardStatusLabel.SERVICE_PAUSED -> Triple(CallBoostElevatedSurface, CallBoostTextMuted, CallBoostTextSecondary)
    }

    val animatedBg by animateColorAsState(
        targetValue = bgColor,
        animationSpec = CallBoostMotion.fluidSpring(),
        label = "pillBg"
    )
    val animatedDot by animateColorAsState(
        targetValue = dotColor,
        animationSpec = CallBoostMotion.fluidSpring(),
        label = "pillDot"
    )

    Surface(
        modifier = modifier,
        color = animatedBg,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, animatedDot.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(animatedDot)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = statusLabel.displayText.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = textColor,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Semantic verification tag badge (Verified, Experimental, Warning, Error).
 */
@Composable
fun SemanticTagBadge(
    text: String,
    color: Color,
    containerColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = containerColor,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.4f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

/**
 * Hardware LED step bar meter for visualizing STREAM_VOICE_CALL volume steps and DSP gain headroom.
 */
@Composable
fun SegmentedSignalMeter(
    currentStep: Int,
    maxStep: Int,
    activeColor: Color = CallBoostPrimaryAccent,
    experimentalStepCount: Int = 0,
    modifier: Modifier = Modifier
) {
    val safeMax = maxStep.coerceIn(1, 25)
    val totalSegments = safeMax + experimentalStepCount.coerceIn(0, 6)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(14.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        for (i in 1..totalSegments) {
            val isExperimentalSegment = i > safeMax
            val isLit = if (!isExperimentalSegment) {
                i <= currentStep
            } else {
                true
            }
            val segmentColor by animateColorAsState(
                targetValue = when {
                    isExperimentalSegment -> CallBoostWarning
                    isLit -> activeColor
                    else -> CallBoostBorder.copy(alpha = 0.55f)
                },
                animationSpec = CallBoostMotion.snappySpring(),
                label = "segmentColor$i"
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(3.dp))
                    .background(segmentColor)
            )
        }
    }
}

/**
 * Key-value telemetry readout row using JetBrains Mono for technical precision.
 */
@Composable
fun TelemetryKeyValueRow(
    label: String,
    value: String,
    valueColor: Color = CallBoostTextPrimary,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = CallBoostTextSecondary,
            modifier = Modifier.weight(0.45f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = valueColor,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(0.55f)
        )
    }
}

/**
 * Returns the canonical icon for each DeviceCategory.
 */
fun iconForDeviceCategory(category: DeviceCategory): ImageVector = when (category) {
    DeviceCategory.WIRED_IEM -> Icons.Default.Headphones
    DeviceCategory.PHONE_SPEAKER -> Icons.Default.PhoneInTalk
    DeviceCategory.BLUETOOTH -> Icons.Default.Bluetooth
}

/**
 * Section header with electric blue vertical indicator bar.
 */
@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    accentColor: Color = CallBoostPrimaryAccent,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(18.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(accentColor, accentColor.copy(alpha = 0.5f))
                        )
                    )
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = CallBoostTextPrimary
            )
        }
        if (!subtitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = CallBoostTextSecondary,
                modifier = Modifier.padding(start = 14.dp)
            )
        }
    }
}

/**
 * Animated progress bar for dB / gain metrics.
 */
@Composable
fun GainBarIndicator(
    fraction: Float,
    color: Color,
    modifier: Modifier = Modifier
) {
    val reducedMotion = rememberReducedMotion()
    val clamped = fraction.coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = clamped,
        animationSpec = CallBoostMotion.fluidSpring(),
        label = "gainFraction"
    )
    val displayFraction = if (reducedMotion) clamped else animatedFraction
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(CallBoostBorder.copy(alpha = 0.6f))
            .border(0.5.dp, CallBoostBorder, RoundedCornerShape(4.dp))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(displayFraction)
                .fillMaxHeight()
                .clip(RoundedCornerShape(4.dp))
                .background(color)
        )
    }
}
