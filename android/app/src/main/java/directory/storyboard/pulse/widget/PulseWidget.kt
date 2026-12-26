package directory.storyboard.pulse.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import directory.storyboard.pulse.MainActivity
import directory.storyboard.pulse.data.DayBucket
import directory.storyboard.pulse.data.PulseFormatters
import directory.storyboard.pulse.data.PulsePayload
import directory.storyboard.pulse.data.PulseRepository
import directory.storyboard.pulse.data.SecurePrefs
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle as JavaTextStyle
import java.util.Locale

private val BgBlack = Color(0xFF000000)
private val SurfaceDark = Color(0xFF121215)
private val TodayRingBg = Color(0xFF232328)
private val TextPrimary = Color(0xFFFFFFFF)
private val TextSecondary = Color(0xFF8E8E93)
private val TextMuted = Color(0xFF52525B)
private val AccentSignup = Color(0xFFFFFFFF)
private val AccentCheckout = Color(0xFFF59E0B)
private val AccentPaid = Color(0xFF22C55E)

class PulseWidget : GlanceAppWidget() {

    override val sizeMode = SizeMode.Responsive(
        setOf(SMALL_SIZE, MEDIUM_SIZE, LARGE_SIZE)
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = SecurePrefs(context)
        val configured = prefs.isConfigured
        val payload = prefs.getCachedPayload()
        val lastError = prefs.getLastError()

        provideContent {
            val size = LocalSize.current
            if (!configured) {
                EmptyStateWidget(
                    context = context,
                    title = "Pulse",
                    subtitle = "Tap to connect Storyboard"
                )
            } else if (payload == null) {
                val msg = if (lastError == SecurePrefs.ERR_UNAUTHORIZED) {
                    "Invalid token — tap to fix"
                } else {
                    "Can't reach Storyboard — tap to retry"
                }
                EmptyStateWidget(
                    context = context,
                    title = "Pulse",
                    subtitle = msg,
                    retryOnTap = lastError != SecurePrefs.ERR_UNAUTHORIZED
                )
            } else {
                when {
                    size.width < 220.dp -> SmallPulseWidget(context, payload)
                    size.height < 210.dp -> MediumPulseWidget(context, payload)
                    else -> LargeCalendarWidget(context, payload, lastError)
                }
            }
        }
    }

    companion object {
        private val SMALL_SIZE = DpSize(130.dp, 130.dp)
        private val MEDIUM_SIZE = DpSize(270.dp, 130.dp)
        private val LARGE_SIZE = DpSize(290.dp, 290.dp)
    }
}

class RefreshPulseAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val repo = PulseRepository(context)
        repo.fetchLive()
        PulseWidget().updateAll(context)
    }
}

private fun openAppIntent(context: Context, selectedDate: String? = null): Intent {
    return Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        if (selectedDate != null) {
            putExtra(MainActivity.EXTRA_SELECTED_DATE, selectedDate)
        }
    }
}

@Composable
private fun EmptyStateWidget(
    context: Context,
    title: String,
    subtitle: String,
    retryOnTap: Boolean = false
) {
    val action = if (retryOnTap) {
        actionRunCallback<RefreshPulseAction>()
    } else {
        actionStartActivity(openAppIntent(context))
    }
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ColorProvider(BgBlack))
            .cornerRadius(22.dp)
            .padding(14.dp)
            .clickable(action),
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = title,
            style = TextStyle(
                color = ColorProvider(TextPrimary),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        )
        Spacer(GlanceModifier.height(6.dp))
        Text(
            text = subtitle,
            style = TextStyle(
                color = ColorProvider(TextSecondary),
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )
        )
    }
}

@Composable
private fun SmallPulseWidget(context: Context, payload: PulsePayload) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ColorProvider(BgBlack))
            .cornerRadius(22.dp)
            .padding(14.dp)
            .clickable(actionStartActivity(openAppIntent(context))),
        verticalAlignment = Alignment.Top
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "PULSE",
                style = TextStyle(
                    color = ColorProvider(TextMuted),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            Spacer(GlanceModifier.defaultWeight())
            if (payload.today.paid > 0) {
                Box(
                    modifier = GlanceModifier
                        .background(ColorProvider(Color(0xFF14532D)))
                        .cornerRadius(8.dp)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "$",
                        style = TextStyle(
                            color = ColorProvider(AccentPaid),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        }

        Spacer(GlanceModifier.defaultWeight())

        Text(
            text = payload.today.signups.toString(),
            style = TextStyle(
                color = ColorProvider(TextPrimary),
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold
            )
        )
        Text(
            text = "signups today",
            style = TextStyle(
                color = ColorProvider(TextSecondary),
                fontSize = 11.sp
            )
        )

        Spacer(GlanceModifier.height(6.dp))

        Text(
            text = "${PulseFormatters.formatCompact(payload.today.visits24h)} visits",
            style = TextStyle(
                color = ColorProvider(TextMuted),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        )
    }
}

@Composable
private fun MediumPulseWidget(context: Context, payload: PulsePayload) {
    val today = PulseFormatters.todayLagos()
    val last7 = (6 downTo 0).map { offset -> today.minusDays(offset.toLong()) }
    val dayMap = payload.days.associateBy { it.date }

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ColorProvider(BgBlack))
            .cornerRadius(22.dp)
            .padding(14.dp)
            .clickable(actionStartActivity(openAppIntent(context)))
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MediumStatPill("USERS", payload.totals.users.toString(), TextPrimary, GlanceModifier.defaultWeight())
            MediumStatPill("TODAY", payload.today.signups.toString(), AccentSignup, GlanceModifier.defaultWeight())
            MediumStatPill("CKOUT", payload.today.checkouts.toString(), AccentCheckout, GlanceModifier.defaultWeight())
            MediumStatPill("REV", PulseFormatters.formatCurrency(payload.totals.revenueUsdNet), AccentPaid, GlanceModifier.defaultWeight())
        }

        Spacer(GlanceModifier.defaultWeight())

        Row(modifier = GlanceModifier.fillMaxWidth()) {
            for (date in last7) {
                val iso = date.toString()
                val bucket = dayMap[iso]
                val isToday = date == today
                Column(
                    modifier = GlanceModifier
                        .defaultWeight()
                        .background(ColorProvider(if (isToday) TodayRingBg else SurfaceDark))
                        .cornerRadius(10.dp)
                        .padding(vertical = 6.dp, horizontal = 2.dp)
                        .clickable(actionStartActivity(openAppIntent(context, iso))),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = date.dayOfWeek.getDisplayName(JavaTextStyle.NARROW, Locale.US),
                        style = TextStyle(color = ColorProvider(TextMuted), fontSize = 9.sp)
                    )
                    Spacer(GlanceModifier.height(2.dp))
                    Text(
                        text = date.dayOfMonth.toString(),
                        style = TextStyle(
                            color = ColorProvider(if (isToday) TextPrimary else TextSecondary),
                            fontSize = 12.sp,
                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium
                        )
                    )
                    Spacer(GlanceModifier.height(4.dp))
                    EventDotsRow(bucket)
                }
                if (date != last7.last()) {
                    Spacer(GlanceModifier.width(4.dp))
                }
            }
        }
    }
}

@Composable
private fun MediumStatPill(label: String, value: String, color: Color, modifier: GlanceModifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.Start) {
        Text(
            text = label,
            style = TextStyle(color = ColorProvider(TextMuted), fontSize = 9.sp, fontWeight = FontWeight.Bold)
        )
        Text(
            text = value,
            style = TextStyle(color = ColorProvider(color), fontSize = 16.sp, fontWeight = FontWeight.Bold)
        )
    }
}

@Composable
private fun LargeCalendarWidget(context: Context, payload: PulsePayload, lastError: String?) {
    val today = PulseFormatters.todayLagos()
    val month = YearMonth.from(today)
    val firstOfMonth = month.atDay(1)
    val leadingBlanks = firstOfMonth.dayOfWeek.value - DayOfWeek.MONDAY.value // 0..6
    val totalDays = month.lengthOfMonth()
    val cells: List<LocalDate?> = buildList {
        repeat(leadingBlanks) { add(null) }
        for (d in 1..totalDays) add(month.atDay(d))
        while (size % 7 != 0) add(null)
    }
    val weeks = cells.chunked(7)
    val dayMap = payload.days.associateBy { it.date }
    val monthLabel = month.month.getDisplayName(JavaTextStyle.FULL, Locale.US) + " " + month.year

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ColorProvider(BgBlack))
            .cornerRadius(24.dp)
            .padding(12.dp)
    ) {
        // Header: Month + Net Rev + Refresh
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = GlanceModifier
                    .defaultWeight()
                    .clickable(actionStartActivity(openAppIntent(context)))
            ) {
                Text(
                    text = monthLabel,
                    style = TextStyle(
                        color = ColorProvider(TextPrimary),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                val sub = if (lastError != null) {
                    "Offline · cached"
                } else {
                    "${payload.totals.users} users · ${PulseFormatters.formatCurrency(payload.totals.revenueUsdNet)} net"
                }
                Text(
                    text = sub,
                    style = TextStyle(
                        color = ColorProvider(if (lastError != null) AccentCheckout else TextSecondary),
                        fontSize = 10.sp
                    )
                )
            }
            Box(
                modifier = GlanceModifier
                    .background(ColorProvider(SurfaceDark))
                    .cornerRadius(10.dp)
                    .padding(horizontal = 8.dp, vertical = 5.dp)
                    .clickable(actionRunCallback<RefreshPulseAction>())
            ) {
                Text(
                    text = "↻",
                    style = TextStyle(
                        color = ColorProvider(TextPrimary),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }

        Spacer(GlanceModifier.height(8.dp))

        // Weekday labels
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            listOf("M", "T", "W", "T", "F", "S", "S").forEach { wd ->
                Box(modifier = GlanceModifier.defaultWeight(), contentAlignment = Alignment.Center) {
                    Text(
                        text = wd,
                        style = TextStyle(
                            color = ColorProvider(TextMuted),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        }

        Spacer(GlanceModifier.height(4.dp))

        // Month weeks
        for (week in weeks) {
            Row(
                modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (date in week) {
                    if (date == null) {
                        Spacer(GlanceModifier.defaultWeight())
                    } else {
                        val iso = date.toString()
                        val bucket = dayMap[iso]
                        val isToday = date == today
                        val isFuture = date.isAfter(today)
                        Column(
                            modifier = GlanceModifier
                                .defaultWeight()
                                .background(ColorProvider(if (isToday) TodayRingBg else BgBlack))
                                .cornerRadius(8.dp)
                                .padding(vertical = 3.dp)
                                .clickable(actionStartActivity(openAppIntent(context, iso))),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = date.dayOfMonth.toString(),
                                style = TextStyle(
                                    color = ColorProvider(
                                        when {
                                            isToday -> TextPrimary
                                            isFuture -> TextMuted
                                            else -> TextSecondary
                                        }
                                    ),
                                    fontSize = 11.sp,
                                    fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal
                                )
                            )
                            Spacer(GlanceModifier.height(2.dp))
                            EventDotsRow(bucket)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EventDotsRow(bucket: DayBucket?) {
    if (bucket == null || bucket.totalActivity == 0) {
        Spacer(GlanceModifier.height(5.dp))
        return
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (bucket.paid > 0) {
            Text(
                text = "$",
                style = TextStyle(
                    color = ColorProvider(AccentPaid),
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            Spacer(GlanceModifier.width(2.dp))
        }
        if (bucket.checkouts > 0) {
            Box(
                modifier = GlanceModifier
                    .size(4.dp)
                    .background(ColorProvider(AccentCheckout))
                    .cornerRadius(2.dp)
            ) {}
            Spacer(GlanceModifier.width(2.dp))
        }
        if (bucket.signups > 0) {
            Box(
                modifier = GlanceModifier
                    .size(4.dp)
                    .background(ColorProvider(AccentSignup))
                    .cornerRadius(2.dp)
            ) {}
        }
    }
}
