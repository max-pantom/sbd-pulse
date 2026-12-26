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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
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
import directory.storyboard.pulse.data.BillingCycle
import directory.storyboard.pulse.data.RenewalMath
import directory.storyboard.pulse.data.Subscription
import directory.storyboard.pulse.ui.theme.PulseLight
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun CalendarDashboardScreen(
    subscriptions: List<Subscription>,
    usdToNgnRate: Double,
    initialSelectedDate: String?,
    statusMessage: String?,
    onDismissStatus: () -> Unit,
    onImportJson: () -> Unit,
    onAddSubscription: (defaultDate: LocalDate?) -> Unit,
    onEditSubscription: (Subscription) -> Unit,
    onOpenSettings: () -> Unit
) {
    val today = remember { LocalDate.now() }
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

    val monthMap = remember(subscriptions, visibleMonth) {
        RenewalMath.mapMonthCharges(subscriptions, visibleMonth)
    }
    val thisMonthNgn = remember(subscriptions, visibleMonth, usdToNgnRate) {
        RenewalMath.monthTotalNgn(subscriptions, visibleMonth, usdToNgnRate)
    }
    val next7DaysNgn = remember(subscriptions, today, usdToNgnRate) {
        RenewalMath.upcoming7DaysTotalNgn(subscriptions, today, usdToNgnRate)
    }
    val yearlyNgn = remember(subscriptions, usdToNgnRate) {
        RenewalMath.yearlyTotalNgn(subscriptions, usdToNgnRate)
    }
    val upcoming = remember(subscriptions, today) {
        RenewalMath.upcomingCharges(subscriptions, today)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PulseLight.Canvas)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 12.dp)
    ) {
        // Top Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Pulse",
                    color = PulseLight.TextPrimary,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp
                )
                Text(
                    text = if (subscriptions.isEmpty()) "Subscriptions" else "${subscriptions.size} active subscriptions",
                    color = PulseLight.TextSecondary,
                    fontSize = 12.sp
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onImportJson) {
                    Icon(Icons.Rounded.FileUpload, "Import JSON", tint = PulseLight.TextPrimary)
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Rounded.Settings, "Settings", tint = PulseLight.TextPrimary)
                }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(PulseLight.TextPrimary)
                        .clickable { onAddSubscription(selectedDate) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Add, "Add subscription", tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }
        }

        if (!statusMessage.isNullOrBlank()) {
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(PulseLight.Card)
                    .border(1.dp, PulseLight.Divider, RoundedCornerShape(14.dp))
                    .clickable { onDismissStatus() }
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text(text = statusMessage, color = PulseLight.TextPrimary, fontSize = 13.sp)
            }
        }

        Spacer(Modifier.height(14.dp))

        // Summary Header Cards: This Month / Next 7 Days / Yearly
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SummaryCard(
                label = "THIS MONTH",
                value = RenewalMath.formatNgnWithUsd(thisMonthNgn, usdToNgnRate),
                modifier = Modifier.weight(1f)
            )
            SummaryCard(
                label = "NEXT 7 DAYS",
                value = RenewalMath.formatNgnWithUsd(next7DaysNgn, usdToNgnRate),
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(PulseLight.Card)
                .border(1.dp, PulseLight.Divider, RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 11.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "YEARLY TOTAL",
                color = PulseLight.TextMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.7.sp
            )
            Text(
                text = RenewalMath.formatNgnWithUsd(yearlyNgn, usdToNgnRate),
                color = PulseLight.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(Modifier.height(16.dp))

        // Empty State Callout if no subscriptions yet
        if (subscriptions.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(PulseLight.Card)
                    .border(1.dp, PulseLight.Divider, RoundedCornerShape(22.dp))
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Your subscription calendar",
                    color = PulseLight.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Import your subscriptions.json file or add subscriptions manually. Everything stays local on your phone.",
                    color = PulseLight.TextSecondary,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 19.sp
                )
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onImportJson,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PulseLight.TextPrimary, contentColor = Color.White)
                    ) {
                        Text("Import JSON", fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = { onAddSubscription(today) },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Add manually", color = PulseLight.TextPrimary)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        // Interactive Month Calendar Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(PulseLight.Card)
                .border(1.dp, PulseLight.Divider, RoundedCornerShape(24.dp))
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = visibleMonth.month.getDisplayName(TextStyle.FULL, Locale.US) + " " + visibleMonth.year,
                    color = PulseLight.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.3).sp
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (visibleMonth != YearMonth.from(today)) {
                        Text(
                            text = "Today",
                            color = PulseLight.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(PulseLight.ChipBg)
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
                        Icon(Icons.Rounded.ChevronLeft, "Previous month", tint = PulseLight.TextSecondary)
                    }
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            visibleMonth = visibleMonth.plusMonths(1)
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(Icons.Rounded.ChevronRight, "Next month", tint = PulseLight.TextSecondary)
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(modifier = Modifier.fillMaxWidth()) {
                listOf("M", "T", "W", "T", "F", "S", "S").forEach { wd ->
                    Text(
                        text = wd,
                        color = PulseLight.TextMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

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
                            Spacer(Modifier.weight(1f).aspectRatio(0.92f))
                        } else {
                            val daySubs = monthMap[date].orEmpty()
                            val isToday = date == today
                            val isSelected = date == selectedDate
                            DayCell(
                                date = date,
                                subs = daySubs,
                                isToday = isToday,
                                isSelected = isSelected,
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
        }

        Spacer(Modifier.height(12.dp))

        // Smoothly expanding Day Detail Card (spring animation)
        AnimatedVisibility(
            visible = selectedDate != null,
            enter = fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) +
                expandVertically(spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow)),
            exit = fadeOut() + shrinkVertically()
        ) {
            val date = selectedDate
            if (date != null) {
                val daySubs = monthMap[date].orEmpty()
                ExpandedDayCard(
                    date = date,
                    subs = daySubs,
                    usdToNgnRate = usdToNgnRate,
                    onEdit = onEditSubscription,
                    onAddForDate = { onAddSubscription(date) }
                )
            }
        }

        // All Subscriptions List
        if (upcoming.isNotEmpty()) {
            Spacer(Modifier.height(18.dp))
            Text(
                text = "UPCOMING RENEWALS",
                color = PulseLight.TextMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            Spacer(Modifier.height(8.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(PulseLight.Card)
                    .border(1.dp, PulseLight.Divider, RoundedCornerShape(22.dp))
            ) {
                val dateFmt = remember { DateTimeFormatter.ofPattern("MMM d", Locale.US) }
                upcoming.forEachIndexed { idx, item ->
                    val sub = item.subscription
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onEditSubscription(sub) }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SubBrandBadge(sub = sub, size = 38.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = sub.service,
                                color = PulseLight.TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val meta = buildString {
                                append(item.chargeDate.format(dateFmt))
                                append(" · ")
                                append(RenewalMath.formatDaysUntil(item.daysUntil))
                                if (sub.plan.isNotBlank()) append(" · " + sub.plan)
                            }
                            Text(
                                text = meta,
                                color = PulseLight.TextSecondary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = RenewalMath.formatNative(sub.amount, sub.currency),
                                color = PulseLight.TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (sub.cycle == BillingCycle.YEARLY) "/yr" else "/mo",
                                color = PulseLight.TextMuted,
                                fontSize = 11.sp
                            )
                        }
                    }
                    if (idx < upcoming.lastIndex) {
                        HorizontalDivider(color = PulseLight.Divider, thickness = 0.75.dp, modifier = Modifier.padding(start = 64.dp))
                    }
                }
            }
        }

        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun SummaryCard(label: String, value: String, modifier: Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(PulseLight.Card)
            .border(1.dp, PulseLight.Divider, RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text(
            text = label,
            color = PulseLight.TextMuted,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.7.sp
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = value,
            color = PulseLight.TextPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    subs: List<Subscription>,
    isToday: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier
) {
    val bg = when {
        isSelected -> PulseLight.ChipBg
        subs.isNotEmpty() -> Color(0xFFFAFAF8)
        else -> Color.Transparent
    }
    val borderColor = when {
        isSelected -> PulseLight.TextPrimary
        subs.isNotEmpty() -> PulseLight.Divider
        else -> Color.Transparent
    }

    Column(
        modifier = modifier
            .aspectRatio(0.92f)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(if (isSelected || subs.isNotEmpty()) 1.dp else 0.dp, borderColor, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Box(
            modifier = if (isToday) {
                Modifier.size(20.dp).clip(CircleShape).background(PulseLight.TextPrimary)
            } else Modifier.height(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = date.dayOfMonth.toString(),
                color = if (isToday) Color.White else PulseLight.TextPrimary,
                fontSize = 11.sp,
                fontWeight = if (isToday || subs.isNotEmpty()) FontWeight.Bold else FontWeight.Medium
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.height(16.dp)
        ) {
            subs.take(2).forEach { s ->
                SubBrandBadge(sub = s, size = 14.dp, circular = true)
            }
            if (subs.size > 2) {
                Text(
                    text = "+${subs.size - 2}",
                    color = PulseLight.TextMuted,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun ExpandedDayCard(
    date: LocalDate,
    subs: List<Subscription>,
    usdToNgnRate: Double,
    onEdit: (Subscription) -> Unit,
    onAddForDate: () -> Unit
) {
    val fmt = remember { DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US) }
    val dayNgn = subs.sumOf { RenewalMath.toNgn(it.amount, it.currency, usdToNgnRate) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(PulseLight.Card)
            .border(1.dp, PulseLight.Divider, RoundedCornerShape(22.dp))
            .animateContentSize(spring(dampingRatio = Spring.DampingRatioMediumBouncy))
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = date.format(fmt),
                color = PulseLight.TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            if (subs.isNotEmpty()) {
                Text(
                    text = RenewalMath.formatNgnWithUsd(dayNgn, usdToNgnRate),
                    color = PulseLight.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            } else {
                Text(
                    text = "+ Add",
                    color = PulseLight.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(PulseLight.ChipBg)
                        .clickable { onAddForDate() }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        if (subs.isEmpty()) {
            Text(
                text = "No renewals scheduled on this day.",
                color = PulseLight.TextMuted,
                fontSize = 13.sp
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                subs.forEach { sub ->
                    val accent = Color(sub.category.accentHex)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(PulseLight.Canvas)
                            .clickable { onEdit(sub) }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SubBrandBadge(sub = sub, size = 38.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = sub.service,
                                    color = PulseLight.TextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(Modifier.width(6.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(accent.copy(alpha = 0.12f))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = sub.category.label,
                                        color = accent,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            val detail = sub.note.ifBlank { sub.plan }
                            if (detail.isNotBlank()) {
                                Text(
                                    text = detail,
                                    color = PulseLight.TextSecondary,
                                    fontSize = 12.sp,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = RenewalMath.formatNative(sub.amount, sub.currency),
                                color = PulseLight.TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            if (sub.currency.uppercase(Locale.US) != "NGN") {
                                val ngn = RenewalMath.toNgn(sub.amount, sub.currency, usdToNgnRate)
                                Text(
                                    text = RenewalMath.formatNgnCompact(ngn),
                                    color = PulseLight.TextMuted,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
