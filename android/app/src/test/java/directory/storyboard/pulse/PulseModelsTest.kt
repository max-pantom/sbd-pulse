package directory.storyboard.pulse

import directory.storyboard.pulse.data.EventType
import directory.storyboard.pulse.data.PulseFormatters
import directory.storyboard.pulse.data.PulseJsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PulseModelsTest {

    @Test
    fun parsesFullPayloadAndNullableFields() {
        val json = """
            {
              "generated_at": "2026-12-26T09:00:00.000Z",
              "totals": {
                "users": 42,
                "free": 40,
                "pro": 2,
                "studio": 0,
                "paying_external": 1,
                "revenue_usd_net": 27.7
              },
              "today": {
                "visits_24h": null,
                "signups": 3,
                "checkouts": 1,
                "paid": 0,
                "mobile_pct": null
              },
              "ab": {
                "gap": { "views": 100, "checkouts": 6, "paid": 1 },
                "stage": { "views": 95, "checkouts": 1, "paid": 0 }
              },
              "days": [
                {
                  "date": "2026-12-25",
                  "signups": 2,
                  "checkouts": 2,
                  "paid": 1,
                  "visits": 1240,
                  "events": [
                    { "type": "paid", "label": "Kevin", "time": "2026-12-25T14:20:00Z" },
                    { "type": "signup", "label": "Christian", "time": "2026-12-25T19:05:00Z" }
                  ]
                }
              ]
            }
        """.trimIndent()

        val payload = PulseJsonParser.parse(json)
        assertEquals(42, payload.totals.users)
        assertEquals(27.7, payload.totals.revenueUsdNet!!, 0.001)
        assertNull(payload.today.visits24h)
        assertEquals(1, payload.ab.gap.paid)
        assertEquals(1, payload.days.size)
        assertEquals(EventType.PAID, payload.days[0].events[0].type)
        assertEquals("Kevin", payload.days[0].events[0].label)
    }

    @Test
    fun formatsHelpersCleanly() {
        assertEquals("KE", PulseFormatters.initials("Kevin"))
        assertEquals("CN", PulseFormatters.initials("Christian Nelson"))
        assertEquals("$27.70", PulseFormatters.formatCurrency(27.7))
        assertEquals("$30", PulseFormatters.formatCurrency(30.0))
        assertEquals("—", PulseFormatters.formatCurrency(null))
        assertEquals("1.2k", PulseFormatters.formatCompact(1240))
    }
}
