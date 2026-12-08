package tw.agentcraft.minimarket.admin

import org.junit.jupiter.api.Test
import kotlin.test.*

class DemoAccountTests {
    private val env = mapOf("DATABASE_URL" to "jdbc:postgresql://localhost:5432/agentcraft_mini_s004_test")
    private fun configured() = env + ("MINI_DEMO_PASSWORD" to java.util.UUID.randomUUID().toString())

    @Test fun `密碼缺漏或空白拒絕`() {
        for (settings in listOf(env, env + ("MINI_DEMO_PASSWORD" to " "))) {
            assertFailsWith<IllegalArgumentException> { DemoAccount.password(settings) }
        }
    }
    @Test fun `正式環境及正式 profile 拒絕`() {
        for (key in listOf("APP_ENV", "app.env", "SPRING_PROFILES_ACTIVE", "spring.profiles.active", "SPRING_PROFILES_INCLUDE")) {
            assertFailsWith<IllegalArgumentException> { DemoAccount.password(configured() + (key to "production")) }
        }
    }
    @Test fun `拒絕非本機及非白名單資料庫`() {
        for (url in listOf("jdbc:postgresql://remote/agentcraft_mini_s004_test", "jdbc:postgresql://localhost/production")) {
            assertFailsWith<IllegalArgumentException> { DemoAccount.password(configured() + ("DATABASE_URL" to url)) }
        }
        assertTrue(DemoAccount.password(configured()).isNotEmpty())
    }
    @Test fun `seed 不接受帳號角色或其他密碼來源`() {
        assertTrue(AccountArgs.parse(arrayOf("--seed-demo")).seedDemo)
        for (extra in listOf(arrayOf("--password-stdin"), arrayOf("--role", "STAFF"), arrayOf("--username=x"))) {
            assertFailsWith<IllegalArgumentException> { AccountArgs.parse(arrayOf("--seed-demo", *extra)) }
        }
    }
}
