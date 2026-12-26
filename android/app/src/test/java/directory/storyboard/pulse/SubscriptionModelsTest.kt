package directory.storyboard.pulse

import directory.storyboard.pulse.data.BillingCycle
import directory.storyboard.pulse.data.RenewalMath
import directory.storyboard.pulse.data.SubCategory
import directory.storyboard.pulse.data.Subscription
import directory.storyboard.pulse.data.SubscriptionJsonCodec
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class SubscriptionModelsTest {

    @Test
    fun parsesImportSchemaAndComputesTotals() {
        val raw = """
            {
              "version": 1,
              "usd_to_ngn_rate": 1395,
              "subscriptions": [
                {
                  "id": "claude",
                  "service": "Claude",
                  "plan": "Claude Pro",
                  "domain": "claude.ai",
                  "amount": 21.5,
                  "currency": "USD",
                  "cycle": "monthly",
                  "latest_charge_date": "2026-12-02",
                  "next_renewal_date": "2027-01-02",
                  "category": "AI",
                  "note": "Stripe"
                },
                {
                  "id": "spotify",
                  "service": "Spotify",
                  "plan": "Individual",
                  "domain": "spotify.com",
                  "amount": 1600,
                  "currency": "NGN",
                  "cycle": "monthly",
                  "latest_charge_date": "2026-11-28",
                  "next_renewal_date": "2026-12-28",
                  "category": "Media"
                }
              ]
            }
        """.trimIndent()

        val (subs, rate) = SubscriptionJsonCodec.parseImport(raw)
        assertEquals(2, subs.size)
        assertEquals(1395.0, rate!!, 0.01)
        assertEquals(SubCategory.AI, subs[0].category)
        assertEquals(BillingCycle.MONTHLY, subs[0].cycle)

        val dec2026 = YearMonth.of(2026, 12)
        val monthNgn = RenewalMath.monthTotalNgn(subs, dec2026, 1395.0)
        assertEquals(21.5 * 1395.0 + 1600.0, monthNgn, 0.01)

        val today = LocalDate.of(2026, 12, 26)
        val upcoming = RenewalMath.upcomingCharges(subs, today)
        assertEquals("Spotify", upcoming[0].subscription.service)
        assertEquals(2L, upcoming[0].daysUntil)
        assertEquals("Claude", upcoming[1].subscription.service)
        assertEquals(7L, upcoming[1].daysUntil)
    }

    @Test
    fun formatsNairaWithUsdAndNativeCurrencies() {
        assertEquals("₦55,800 ($40.00)", RenewalMath.formatNgnWithUsd(55800.0, 1395.0))
        assertEquals("₦16,500", RenewalMath.formatNative(16500.0, "NGN"))
        assertEquals("$21.50", RenewalMath.formatNative(21.5, "USD"))
        assertEquals("CL", RenewalMath.initials("Claude"))
        assertEquals("YP", RenewalMath.initials("YouTube Premium"))
    }
}
