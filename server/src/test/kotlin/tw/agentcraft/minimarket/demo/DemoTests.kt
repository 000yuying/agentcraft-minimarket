package tw.agentcraft.minimarket.demo

import org.junit.jupiter.api.Test
import org.springframework.mock.env.MockEnvironment
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.mock.web.MockHttpServletResponse
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import org.springframework.test.web.servlet.result.MockMvcResultMatchers.*
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.test.*

class DemoTests {
    private val password = "unit-test-only-014"
    private fun settings(mode: String = "true", secret: String = password) = DemoSettings(MockEnvironment()
        .withProperty("MINIMARKET_DEMO_MODE", mode).withProperty("MINIMARKET_DEMO_PASSWORD", secret))

    @Test fun `API 開啟回傳雙角色與密碼且不快取 關閉回404`() {
        val mvc = MockMvcBuilders.standaloneSetup(DemoController(settings())).build()
        mvc.perform(get("/api/demo")).andExpect(status().isOk).andExpect(header().string("Cache-Control", "no-store"))
            .andExpect(jsonPath("$.reset_minutes").value(60)).andExpect(jsonPath("$.accounts[0].role").value("MANAGER"))
            .andExpect(jsonPath("$.accounts[1].email").value("staff@test.com")).andExpect(jsonPath("$.password").value(password))
        MockMvcBuilders.standaloneSetup(DemoController(settings("false"))).build().perform(get("/api/demo")).andExpect(status().isNotFound)
        assertNull(DemoController(settings(secret="short")).demo().body!!.password)
    }
    @Test fun `三個重置閘門各自拒絕且資料庫須含獨立demo段落`() {
        assertFailsWith<IllegalArgumentException> { settings("false").checkReset("mini_demo") }
        assertFailsWith<IllegalArgumentException> { settings().checkReset("minimarket_demonstration") }
        assertFailsWith<IllegalArgumentException> { settings(secret="short").checkReset("mini_demo") }
        settings().checkReset("minimarket_demo")
        settings().checkReset("minimarket-demo-test")
        assertFalse(DemoSettings.validPassword("密".repeat(25)))
    }
    @Test fun `不接受萬用或無效代理 未設定不信任任何來源`() {
        for (value in listOf("*", "localhost", "192.0.2.1/33", "10.0.0.1,", "bad", "999.0.0.1"))
            assertFailsWith<IllegalArgumentException> { TrustedForwarding(value) }
        assertTrue(TrustedForwarding.parse("").isEmpty())
        TrustedForwarding("192.0.2.0/24,2001:db8::/32")
    }
    @Test fun `可信代理兩訪客分開計數 偽造左側無效 下單第11次429`() {
        val forwarding = TrustedForwarding("192.0.2.0/24")
        val throttle = WriteThrottle(clock = Clock.fixed(Instant.EPOCH, ZoneOffset.UTC))
        fun call(client: String, peer: String = "192.0.2.1"): Pair<Int,String> {
            val request = MockHttpServletRequest("POST", "/api/orders").apply {
                servletPath = "/api/orders"; remoteAddr = peer
                addHeader("X-Forwarded-For", client); addHeader("Forwarded", "for=1.1.1.1")
                addHeader("X-Forwarded-Proto", "https")
            }
            val response = MockHttpServletResponse()
            var resolved = ""
            forwarding.doFilter(request, response, FilterChain { req, res ->
                resolved = (req as HttpServletRequest).remoteAddr
                assertNull(req.getHeader("Forwarded"))
                throttle.doFilter(req, res, FilterChain { _, _ -> })
            })
            return response.status to resolved
        }
        repeat(10) { assertEquals(200 to "198.51.100.1", call("1.1.1.$it, 198.51.100.1")) }
        assertEquals(429 to "198.51.100.1", call("8.8.8.8, 198.51.100.1"))
        assertEquals(200 to "198.51.100.2", call("198.51.100.2"))
        assertEquals(200 to "203.0.113.5", call("198.51.100.3", "203.0.113.5"))
        assertEquals(200 to "198.51.100.4", call("bad, 198.51.100.4"))
        assertEquals(200 to "192.0.2.1", call("198.51.100.4, bad"))
    }
    @Test fun `需登入寫入第61次拒絕`() {
        val limiter = WriteThrottle(clock = Clock.fixed(Instant.EPOCH, ZoneOffset.UTC))
        repeat(60) { assertTrue(limiter.allow("198.51.100.1", false)) }
        assertFalse(limiter.allow("198.51.100.1", false))
    }
}
