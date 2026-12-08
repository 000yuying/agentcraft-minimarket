package tw.agentcraft.minimarket.admin

import org.junit.jupiter.api.Test
import org.mockito.Mockito.*
import org.springframework.dao.DuplicateKeyException
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import kotlin.test.*
import java.time.*

/** 僅驗證輸入規則與雜湊；不是 PostgreSQL 整合測試。 */
class AccountTests {
    private val jdbc = mock(JdbcTemplate::class.java)
    private val encoder = BCryptPasswordEncoder(4)
    private val accounts = Accounts(jdbc, encoder)
    @Test fun `建立帳號只寫入可驗證的雜湊並清除輸入`() {
        val password = "synthetic-password-2026".toCharArray()
        accounts.create("test-manager", "MANAGER", password, password.copyOf())
        val capture = org.mockito.ArgumentCaptor.forClass(String::class.java)
        verify(jdbc).update(eq("INSERT INTO store_accounts(username,password_hash,role) VALUES (?,?,?)"), eq("test-manager"), capture.capture(), eq("MANAGER"))
        assertTrue(encoder.matches("synthetic-password-2026", capture.value))
        assertFalse(capture.value.contains("synthetic"))
        assertTrue(password.all { it == '\u0000' })
    }
    @Test fun `拒絕太短密碼`() {
        assertFailsWith<IllegalArgumentException> { accounts.create("test", "STAFF", "short".toCharArray(), "short".toCharArray()) }
        verifyNoInteractions(jdbc)
    }
    @Test fun `拒絕確認不一致`() {
        assertFailsWith<IllegalArgumentException> { accounts.create("test", "STAFF", "synthetic-password".toCharArray(), "different-password".toCharArray()) }
        verifyNoInteractions(jdbc)
    }
    @Test fun `重複帳號明確失敗`() {
        doThrow(DuplicateKeyException("duplicate")).`when`(jdbc).update(anyString(), anyString(), anyString(), anyString())
        assertEquals("帳號已存在", assertFailsWith<IllegalArgumentException> { accounts.create("test", "STAFF", "synthetic-password".toCharArray(), "synthetic-password".toCharArray()) }.message)
    }
    @Test fun `拒絕超過 BCrypt 位元組上限`() {
        assertFailsWith<IllegalArgumentException> { accounts.create("test", "STAFF", "密".repeat(25).toCharArray(), "密".repeat(25).toCharArray()) }
    }
    @Test fun `拒絕未知角色`() {
        assertFailsWith<IllegalArgumentException> { accounts.create("test", "ROOT", "synthetic-password".toCharArray(), "synthetic-password".toCharArray()) }
    }
    @Test fun `第五次失敗暫停且十五分鐘後恢復`() {
        var now = Instant.EPOCH
        val clock = object : Clock() {
            override fun getZone(): ZoneId = ZoneOffset.UTC
            override fun withZone(zone: ZoneId): Clock = this
            override fun instant(): Instant = now
        }
        val throttle = LoginThrottle(clock)
        repeat(4) { throttle.failed("test-ip") }
        assertFalse(throttle.blocked("test-ip"))
        throttle.failed("test-ip")
        assertTrue(throttle.blocked("test-ip"))
        assertFalse(throttle.blocked("other-ip"))
        now = now.plusSeconds(901)
        assertFalse(throttle.blocked("test-ip"))
    }
    @Test fun `登入成功清除失敗次數`() {
        val throttle = LoginThrottle()
        repeat(4) { throttle.failed("test-ip") }
        throttle.succeeded("test-ip")
        throttle.failed("test-ip")
        assertFalse(throttle.blocked("test-ip"))
    }
}
