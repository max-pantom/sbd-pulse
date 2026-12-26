package directory.storyboard.pulse.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import directory.storyboard.pulse.data.AbStats
import directory.storyboard.pulse.data.DayBucket
import directory.storyboard.pulse.data.DayEvent
import directory.storyboard.pulse.data.EventType
import directory.storyboard.pulse.data.PulseFormatters
import directory.storyboard.pulse.data.PulsePayload
import directory.storyboard.pulse.data.VariantStats
import directory.storyboard.pulse.ui.theme.PulseColors
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun PulseDashboardScreen(
    payload: PulsePayload?,
    lastSyncMs: Long,
    isRefreshing: Boolean,
    errorBanner: String?,
    isUnauthorized: Boolean,
    initialSelectedDate: String?,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val today = remember { PulseFormatters.todayLagos() }
    var visibleMonth by remember { mutableStateOf(YearMonth.from(today)) }
    var selectedDate by remember { mutableStateOf<LocalDate?>(today) }
    val haptic = LocalHapticFeedback.current

    LaunchedEffect(initialSelectedDate) {
        if (!initialSelectedDate.isNullOrBlank()) {
            runCatching { LocalDate.parse(initialSelectedDate) }.getOrNull()?.let { parsed ->
                selectedDate = parsed
                visibleMonth = YearMonth.from(parsed)
            }
        }
    }

    val dayMap = remember(payload) { payload?.days?.associateBy { it.date }.orEmpty() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PulseColors.Black)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        // Top Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(
                                if (errorBanner != null) PulseColors.Checkout else PulseColors.Paid
                            )
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Pulse",
                        color = PulseColors.TextPrimary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp
                    )
                }
                Text(
                    text = formatSyncAge(lastSyncMs),
                    color = PulseColors.TextMuted,
                    fontSize = 11.sp
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onRefresh, enabled = !isRefreshing) {
                    if (isRefreshing) {
                        CircularProgressIndicator(
                            color = PulseColors.TextPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh",
                            tint = PulseColors.TextSecondary
                        )
                    }
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        tint = PulseColors.TextSecondary
                    )
                }
            }
        }

        // Graceful Offline / 401 Banner
        if (errorBanner != null) {
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isUnauthorized) Color(0xFF230E0E) else PulseColors.CheckoutSurface)
                    .border(
                        1.dp,
                        if (isUnauthorized) Color(0xFF4C1D1D) else Color(0xFF4D350F),
                        RoundedCornerShape(14.dp)
                    )
                    .clickable { if (isUnauthorized) onOpenSettings() else onRefresh() }
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Text(
                    text = errorBanner,
                    color = if (isUnauthorized) PulseColors.ErrorRed else PulseColors.Checkout,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        // Summary Metrics Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetricTile(
                label = "USERS",
                value = payload?.totals?.users?.toString() ?: "—",
                accent = PulseColors.TextPrimary,
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                label = "TODAY",
                value = payload?.today?.signups?.toString() ?: "—",
                accent = PulseColors.Signup,
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                label = "CKOUT",
                value = payload?.today?.checkouts?.toString() ?: "—",
                accent = PulseColors.Checkout,
                modifier = Modifier.weight(1f)
            )
            MetricTile(
                label = "NET REV",
                value = PulseFormatters.formatCurrency(payload?.totals?.revenueUsdNet),
                accent = PulseColors.Paid,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(18.dp))

        // Month Calendar Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(PulseColors.Surface)
                .border(1.dp, PulseColors.Border, RoundedCornerShape(22.dp))
                .padding(14.dp)
        ) {
            // Month nav row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = visibleMonth.month.getDisplayName(TextStyle.FULL, Locale.US) + " " + visibleMonth.year,
                    color = PulseColors.TextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (visibleMonth != YearMonth.from(today)) {
                        Text(
                            text = "Today",
                            color = PulseColors.TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(PulseColors.SurfaceElevated)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    visibleMonth = YearMonth.from(today)
                                    selectedDate = today
                                }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            visibleMonth = visibleMonth.minusMonths(1)
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(Icons.Rounded.ChevronLeft, "Previous month", tint = PulseColors.TextSecondary)
                    }
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            visibleMonth = visibleMonth.plusMonths(1)
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(Icons.Rounded.ChevronRight, "Next month", tint = PulseColors.TextSecondary)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Weekday header
            Row(modifier = Modifier.fillMaxWidth()) {
                listOf("M", "T", "W", "T", "F", "S", "S").forEach { d ->
                    Text(
                        text = d,
                        color = PulseColors.TextMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Calendar Grid
            val firstOfMonth = visibleMonth.atDay(1)
            val leadingBlanks = firstOfMonth.dayOfWeek.value - DayOfWeek.MONDAY.value
            val cells = buildList<LocalDate?> {
                repeat(leadingBlanks) { add(null) }
                for (d in 1..visibleMonth.lengthOfMonth()) add(visibleMonth.atDay(d))
                while (size % 7 != 0) add(null)
            }
            val weeks = cells.chunked(7)

            weeks.forEach { week ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    week.forEach { date ->
                        if (date == null) {
                            Spacer(Modifier.weight(1f).aspectRatio(1f))
                        } else {
                            val bucket = dayMap[date.toString()]
                            val isToday = date == today
                            val isSelected = date == selectedDate
                            val isFuture = date.isAfter(today)
                            CalendarDayCell(
                                date = date,
                                bucket = bucket,
                                isToday = isToday,
                                isSelected = isSelected,
                                isFuture = isFuture,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    selectedDate = if (selectedDate == date) null else date
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Legend
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                LegendDot(PulseColors.Signup, "Signup")
                LegendDot(PulseColors.Checkout, "Checkout")
                LegendDot(PulseColors.Paid, "Paid ($)")
            }
        }

        Spacer(Modifier.height(14.dp))

        // Expanding Day Detail Card (spring animation)
        AnimatedVisibility(
            visible = selectedDate != null,
            enter = fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) +
                expandVertically(spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)),
            exit = fadeOut() + shrinkVertically()
        ) {
            val date = selectedDate
            if (date != null) {
                DayDetailCard(
                    date = date,
                    bucket = dayMap[date.toString()]
                )
            }
        }

        if (payload != null) {
            Spacer(Modifier.height(14.dp))
            AbSplitCard(ab = payload.ab, visits24h = payload.today.visits24h, mobilePct = payload.today.mobilePct)
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun MetricTile(label: String, value: String, accent: Color, modifier: Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(PulseColors.Surface)
            .border(1.dp, PulseColors.Border, RoundedCornerShape(16.dp))
            .padding(horizontal = 10.dp, vertical = 12.dp)
    ) {
        Text(
            text = label,
            color = PulseColors.TextMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.6.sp,
            maxLines = 1
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = value,
            color = accent,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CalendarDayCell(
    date: LocalDate,
    bucket: DayBucket?,
    isToday: Boolean,
    isSelected: Boolean,
    isFuture: Boolean,
    onClick: () -> Unit,
    modifier: Modifier
) {
    val bgColor = when {
        isSelected -> PulseColors.SurfaceElevated
        else -> Color.Transparent
    }
    val borderColor = when {
        isSelected -> PulseColors.TextPrimary
        isToday -> Color(0xFF52525B)
        else -> Color.Transparent
    }

    Column(
        modifier = modifier
            .aspectRatio(0.95f)
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .border(if (isSelected || isToday) 1.dp else 0.dp, borderColor, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = date.dayOfMonth.toString(),
            color = when {
                isSelected || isToday -> PulseColors.TextPrimary
                isFuture -> PulseColors.TextMuted
                else -> PulseColors.TextSecondary
            },
            fontSize = 13.sp,
            fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium
        )
        Spacer(Modifier.height(4.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.height(10.dp)
        ) {
            if (bucket != null) {
                if (bucket.paid > 0) {
                    Text(
                        text = "$",
                        color = PulseColors.Paid,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                repeat(minOf(bucket.checkouts, 2)) {
                    Box(
                        modifier = Modifier
                            .size(4.5.dp)
                            .clip(CircleShape)
                            .background(PulseColors.Checkout)
                    )
                }
                repeat(minOf(bucket.signups, 3)) {
                    Box(
                        modifier = Modifier
                            .size(4.5.dp)
                            .clip(CircleShape)
                            .background(PulseColors.Signup)
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(5.dp))
        Text(text = label, color = PulseColors.TextMuted, fontSize = 11.sp)
    }
}

@Composable
private fun DayDetailCard(date: LocalDate, bucket: DayBucket?) {
    val titleFormatter = remember { DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(PulseColors.Surface)
            .border(1.dp, PulseColors.Border, RoundedCornerShape(20.dp))
            .animateContentSize(spring(dampingRatio = Spring.DampingRatioMediumBouncy))
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = date.format(titleFormatter),
                color = PulseColors.TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "${PulseFormatters.formatCompact(bucket?.visits)} visits",
                color = PulseColors.TextSecondary,
                fontSize = 12.sp
            )
        }

        Spacer(Modifier.height(10.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DayCountPill("${bucket?.signups ?: 0} signups", PulseColors.Signup, PulseColors.SurfaceElevated)
            DayCountPill("${bucket?.checkouts ?: 0} checkouts", PulseColors.Checkout, PulseColors.CheckoutSurface)
            DayCountPill("${bucket?.paid ?: 0} paid", PulseColors.Paid, PulseColors.PaidSurface)
        }

        Spacer(Modifier.height(14.dp))

        val events = bucket?.events.orEmpty()
        if (events.isEmpty()) {
            Text(
                text = "No signups, checkouts, or payments recorded.",
                color = PulseColors.TextMuted,
                fontSize = 13.sp
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                events.forEach { ev -> EventRow(ev) }
            }
        }
    }
}

@Composable
private fun DayCountPill(text: String, fg: Color, bg: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .padding(horizontal = 9.dp, vertical = 4.dp)
    ) {
        Text(text = text, color = fg, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun EventRow(event: DayEvent) {
    val accent = when (event.type) {
        EventType.PAID -> PulseColors.Paid
        EventType.CHECKOUT -> PulseColors.Checkout
        EventType.SIGNUP -> PulseColors.Signup
    }
    val badgeBg = when (event.type) {
        EventType.PAID -> PulseColors.PaidSurface
        EventType.CHECKOUT -> PulseColors.CheckoutSurface
        EventType.SIGNUP -> PulseColors.SurfaceElevated
    }
    val typeLabel = when (event.type) {
        EventType.PAID -> "Paid $"
        EventType.CHECKOUT -> "Checkout"
        EventType.SIGNUP -> "Signup"
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(badgeBg)
                .border(1.dp, accent.copy(alpha = 0.45f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (event.type == EventType.PAID) "$" else PulseFormatters.initials(event.label),
                color = accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = event.label,
                color = PulseColors.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = PulseFormatters.formatLagosTime(event.time),
                color = PulseColors.TextMuted,
                fontSize = 11.sp
            )
        }
        Text(
            text = typeLabel,
            color = accent,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun AbSplitCard(ab: AbStats, visits24h: Int?, mobilePct: Int?) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(PulseColors.Surface)
            .border(1.dp, PulseColors.Border, RoundedCornerShape(20.dp))
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "A/B Pricing Split",
                color = PulseColors.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            val trafficLabel = buildString {
                append("24h: ${PulseFormatters.formatCompact(visits24h)}")
                if (mobilePct != null) append(" · ${mobilePct}% mobile")
            }
            Text(
                text = trafficLabel,
                color = PulseColors.TextMuted,
                fontSize = 11.sp
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            VariantBox("GAP", ab.gap, Modifier.weight(1f))
            VariantBox("STAGE", ab.stage, Modifier.weight(1f))
        }
    }
}

@Composable
private fun VariantBox(name: String, stats: VariantStats, modifier: Modifier) {
    val rate = if (stats.views > 0) {
        String.format(Locale.US, "%.1f%%", (stats.checkouts.toDouble() / stats.views) * 100.0)
    } else "0.0%"
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(PulseColors.SurfaceElevated)
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(name, color = PulseColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(rate, color = PulseColors.Checkout, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = "${stats.views} views · ${stats.checkouts} ckout · ${stats.paid} paid",
            color = PulseColors.TextSecondary,
            fontSize = 11.sp
        )
    }
}

private fun formatSyncAge(lastSyncMs: Long): String {
    if (lastSyncMs <= 0L) return "Not synced yet"
    val diffSec = ((System.currentTimeMillis() - lastSyncMs) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60 -> "Updated just now"
        diffSec < 3600 -> "Updated ${diffSec / 60}m ago"
        else -> "Updated ${diffSec / 3600}h ago"
    }
}
