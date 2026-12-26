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
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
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
import directory.storyboard.pulse.data.LogoCache
import directory.storyboard.pulse.data.RenewalMath
import directory.storyboard.pulse.data.Subscription
import directory.storyboard.pulse.data.SubscriptionStore
import directory.storyboard.pulse.data.UpcomingCharge
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle as JavaTextStyle
import java.util.Locale

private val CardWhite = Color(0xFFFFFFFF)
private val PillBg = Color(0xFFF3F3F0)
private val TodayBg = Color(0xFF111113)
private val TextPrimary = Color(0xFF111113)
private val TextSecondary = Color(0xFF6E6E73)
private val TextMuted = Color(0xFF9A9AA0)

class PulseWidget : GlanceAppWidget() {

    override val sizeMode = SizeMode.Responsive(
        setOf(SMALL_SIZE, MEDIUM_SIZE, LARGE_SIZE)
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val store = SubscriptionStore(context)
        val subs = store.loadSubscriptions()
        val rate = store.usdToNgnRate
        val today = LocalDate.now()
        val upcoming = RenewalMath.upcomingCharges(subs, today)

        // Preload logos for the next 3 charges if cached or reachable
        upcoming.take(3).forEach { u ->
            if (u.subscription.domain.isNotBlank()) {
                LogoCache.load(context, u.subscription.domain)
            }
        }

        provideContent {
            val size = LocalSize.current
            if (subs.isEmpty()) {
                EmptyWidget(context)
            } else {
                when {
                    size.width < 220.dp -> SmallNextChargeWidget(context, upcoming.firstOrNull())
                    size.height < 210.dp -> MediumUpcomingWidget(context, subs, upcoming, today, rate)
                    else -> LargeCalendarWidget(context, subs, today, rate)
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

private fun openAppIntent(context: Context, selectedDate: String? = null): Intent {
    return Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        if (selectedDate != null) {
            putExtra(MainActivity.EXTRA_SELECTED_DATE, selectedDate)
        }
    }
}

@Composable
private fun EmptyWidget(context: Context) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ColorProvider(CardWhite))
            .cornerRadius(24.dp)
            .padding(16.dp)
            .clickable(actionStartActivity(openAppIntent(context))),
        verticalAlignment = Alignment.CenterVertically,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Pulse",
            style = TextStyle(color = ColorProvider(TextPrimary), fontSize = 15.sp, fontWeight = FontWeight.Bold)
        )
        Spacer(GlanceModifier.height(6.dp))
        Text(
            text = "Tap to import or add subscriptions",
            style = TextStyle(color = ColorProvider(TextSecondary), fontSize = 12.sp, textAlign = TextAlign.Center)
        )
    }
}

@Composable
private fun SmallNextChargeWidget(context: Context, next: UpcomingCharge?) {
    if (next == null) {
        EmptyWidget(context)
        return
    }
    val sub = next.subscription
    val accent = Color(sub.category.accentHex)
    val logo = LogoCache.getCachedSync(context, sub.domain)

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ColorProvider(CardWhite))
            .cornerRadius(24.dp)
            .padding(14.dp)
            .clickable(actionStartActivity(openAppIntent(context, next.chargeDate.toString()))),
        verticalAlignment = Alignment.Top
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (logo != null) {
                Image(
                    provider = ImageProvider(logo),
                    contentDescription = sub.service,
                    modifier = GlanceModifier.size(28.dp).cornerRadius(8.dp)
                )
            } else {
                Box(
                    modifier = GlanceModifier
                        .size(28.dp)
                        .background(ColorProvider(accent))
                        .cornerRadius(8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = RenewalMath.initials(sub.service),
                        style = TextStyle(color = ColorProvider(Color.White), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    )
                }
            }
            Spacer(GlanceModifier.defaultWeight())
            Box(
                modifier = GlanceModifier
                    .background(ColorProvider(PillBg))
                    .cornerRadius(8.dp)
                    .padding(horizontal = 6.dp, vertical = 3.dp)
            ) {
                Text(
                    text = RenewalMath.formatDaysUntil(next.daysUntil),
                    style = TextStyle(color = ColorProvider(TextPrimary), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                )
            }
        }

        Spacer(GlanceModifier.defaultWeight())

        Text(
            text = sub.service,
            maxLines = 1,
            style = TextStyle(color = ColorProvider(TextSecondary), fontSize = 12.sp, fontWeight = FontWeight.Medium)
        )
        Spacer(GlanceModifier.height(2.dp))
        Text(
            text = RenewalMath.formatNative(sub.amount, sub.currency),
            maxLines = 1,
            style = TextStyle(color = ColorProvider(TextPrimary), fontSize = 20.sp, fontWeight = FontWeight.Bold)
        )
    }
}

@Composable
private fun MediumUpcomingWidget(
    context: Context,
    subs: List<Subscription>,
    upcoming: List<UpcomingCharge>,
    today: LocalDate,
    rate: Double
) {
    val monthTotal = RenewalMath.monthTotalNgn(subs, YearMonth.from(today), rate)

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ColorProvider(CardWhite))
            .cornerRadius(24.dp)
            .padding(14.dp)
            .clickable(actionStartActivity(openAppIntent(context)))
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "UPCOMING",
                style = TextStyle(color = ColorProvider(TextMuted), fontSize = 10.sp, fontWeight = FontWeight.Bold)
            )
            Spacer(GlanceModifier.defaultWeight())
            Text(
                text = RenewalMath.formatNgnWithUsd(monthTotal, rate) + "/mo",
                style = TextStyle(color = ColorProvider(TextPrimary), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            )
        }

        Spacer(GlanceModifier.height(8.dp))

        upcoming.take(3).forEachIndexed { idx, item ->
            val sub = item.subscription
            val accent = Color(sub.category.accentHex)
            val logo = LogoCache.getCachedSync(context, sub.domain)
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp)
                    .clickable(actionStartActivity(openAppIntent(context, item.chargeDate.toString()))),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (logo != null) {
                    Image(
                        provider = ImageProvider(logo),
                        contentDescription = sub.service,
                        modifier = GlanceModifier.size(18.dp).cornerRadius(5.dp)
                    )
                } else {
                    Box(
                        modifier = GlanceModifier
                            .size(18.dp)
                            .background(ColorProvider(accent))
                            .cornerRadius(5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = sub.service.take(1).uppercase(),
                            style = TextStyle(color = ColorProvider(Color.White), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        )
                    }
                }
                Spacer(GlanceModifier.width(8.dp))
                Text(
                    text = sub.service,
                    maxLines = 1,
                    modifier = GlanceModifier.defaultWeight(),
                    style = TextStyle(color = ColorProvider(TextPrimary), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                )
                Text(
                    text = RenewalMath.formatDaysUntil(item.daysUntil),
                    style = TextStyle(color = ColorProvider(TextMuted), fontSize = 10.sp)
                )
                Spacer(GlanceModifier.width(8.dp))
                Text(
                    text = RenewalMath.formatNative(sub.amount, sub.currency),
                    style = TextStyle(color = ColorProvider(TextPrimary), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                )
            }
            if (idx < 2) Spacer(GlanceModifier.height(2.dp))
        }
    }
}

@Composable
private fun LargeCalendarWidget(
    context: Context,
    subs: List<Subscription>,
    today: LocalDate,
    rate: Double
) {
    val month = YearMonth.from(today)
    val monthMap = RenewalMath.mapMonthCharges(subs, month)
    val monthTotal = RenewalMath.monthTotalNgn(subs, month, rate)
    val firstOfMonth = month.atDay(1)
    val leadingBlanks = firstOfMonth.dayOfWeek.value - DayOfWeek.MONDAY.value
    val cells: List<LocalDate?> = buildList {
        repeat(leadingBlanks) { add(null) }
        for (d in 1..month.lengthOfMonth()) add(month.atDay(d))
        while (size % 7 != 0) add(null)
    }
    val weeks = cells.chunked(7)
    val monthLabel = month.month.getDisplayName(JavaTextStyle.FULL, Locale.US) + " " + month.year

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ColorProvider(CardWhite))
            .cornerRadius(24.dp)
            .padding(12.dp)
    ) {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .clickable(actionStartActivity(openAppIntent(context))),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = monthLabel,
                style = TextStyle(color = ColorProvider(TextPrimary), fontSize = 15.sp, fontWeight = FontWeight.Bold)
            )
            Spacer(GlanceModifier.defaultWeight())
            Text(
                text = RenewalMath.formatNgnWithUsd(monthTotal, rate),
                style = TextStyle(color = ColorProvider(TextSecondary), fontSize = 11.sp, fontWeight = FontWeight.Medium)
            )
        }

        Spacer(GlanceModifier.height(8.dp))

        Row(modifier = GlanceModifier.fillMaxWidth()) {
            listOf("M", "T", "W", "T", "F", "S", "S").forEach { wd ->
                Box(modifier = GlanceModifier.defaultWeight(), contentAlignment = Alignment.Center) {
                    Text(
                        text = wd,
                        style = TextStyle(color = ColorProvider(TextMuted), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    )
                }
            }
        }

        Spacer(GlanceModifier.height(4.dp))

        for (week in weeks) {
            Row(
                modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (date in week) {
                    if (date == null) {
                        Spacer(GlanceModifier.defaultWeight())
                    } else {
                        val daySubs = monthMap[date].orEmpty()
                        val isToday = date == today
                        val hasCharge = daySubs.isNotEmpty()
                        Column(
                            modifier = GlanceModifier
                                .defaultWeight()
                                .background(ColorProvider(when {
                                    isToday -> TodayBg
                                    hasCharge -> PillBg
                                    else -> CardWhite
                                }))
                                .cornerRadius(8.dp)
                                .padding(vertical = 3.dp)
                                .clickable(actionStartActivity(openAppIntent(context, date.toString()))),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = date.dayOfMonth.toString(),
                                style = TextStyle(
                                    color = ColorProvider(if (isToday) Color.White else TextPrimary),
                                    fontSize = 11.sp,
                                    fontWeight = if (isToday || hasCharge) FontWeight.Bold else FontWeight.Normal
                                )
                            )
                            Spacer(GlanceModifier.height(2.dp))
                            if (daySubs.isNotEmpty()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    daySubs.take(3).forEachIndexed { idx, s ->
                                        Box(
                                            modifier = GlanceModifier
                                                .size(5.dp)
                                                .background(ColorProvider(Color(s.category.accentHex)))
                                                .cornerRadius(3.dp)
                                        ) {}
                                        if (idx < minOf(daySubs.size, 3) - 1) {
                                            Spacer(GlanceModifier.width(2.dp))
                                        }
                                    }
                                }
                            } else {
                                Spacer(GlanceModifier.height(5.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
