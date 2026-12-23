package tw.agentcraft.minimarket.orders

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OrderLookupTests {
    private class FakeClock(var now: Long = 0) : java.time.Clock() {
        override fun getZone(): java.time.ZoneId = java.time.ZoneOffset.UTC
        override fun withZone(zone: java.time.ZoneId?): java.time.Clock = this
        override fun instant(): java.time.Instant = java.time.Instant.ofEpochMilli(now)
    }

    @Test fun `同一訂單編號失敗達上限就封鎖且換 IP 也一樣`() {
        val clock = FakeClock()
        val throttle = LookupThrottle(100, 3, 900_000, clock)
        repeat(3) { assertNull(throttle.blockedFor("ip-$it", "MM-20260101-001")); throttle.failed("ip-$it", "MM-20260101-001") }
        assertEquals(900L, throttle.blockedFor("ip-new", "MM-20260101-001"))
        assertNull(throttle.blockedFor("ip-new", "MM-20260101-002"))
    }

    @Test fun `同一 IP 失敗達上限就封鎖不同編號`() {
        val throttle = LookupThrottle(2, 100, 900_000, FakeClock())
        throttle.failed("ip", "MM-20260101-001"); throttle.failed("ip", "MM-20260101-002")
        assertTrue(throttle.blockedFor("ip", "MM-20260101-003") != null)
        assertNull(throttle.blockedFor("other", "MM-20260101-003"))
    }

    @Test fun `視窗過後解除封鎖且成功會清掉該編號的失敗次數`() {
        val clock = FakeClock()
        val throttle = LookupThrottle(100, 2, 1000, clock)
        throttle.failed("ip", "A"); throttle.failed("ip", "A")
        assertEquals(1L, throttle.blockedFor("x", "A"))
        clock.now = 1000
        assertNull(throttle.blockedFor("x", "A"))
        throttle.failed("ip", "A"); throttle.succeeded("A")
        assertNull(throttle.blockedFor("x", "A"))
    }

    @Test fun `格式不符直接拒絕且不計入失敗`() {
        val throttle = LookupThrottle(1, 1, 1000, FakeClock())
        val service = OrderLookupService(org.mockito.Mockito.mock(org.springframework.jdbc.core.JdbcTemplate::class.java), throttle)
        listOf("" to "123", "MM-1-1" to "123", "MM-20261213-018" to "12", "MM-20261213-018" to "12a", "MM-20261213-018' OR 1=1" to "123").forEach { (no, phone) ->
            assertFailsWith<IllegalArgumentException> { service.lookup("ip", OrderLookupRequest(no, phone)) }
        }
        assertNull(throttle.blockedFor("ip", "MM-20261213-018"))
    }
}
