package tw.agentcraft.minimarket.admin

import org.junit.jupiter.api.Test
import kotlin.test.*

/** 建帳 CLI 參數解析：--password-stdin 放在任何位置都要生效。 */
class AccountArgsTests {
    private val expected = mapOf("--username" to "test-staff", "--role" to "STAFF")

    @Test fun `password-stdin 放在最前、中間、最後都生效`() {
        listOf(
            arrayOf("--password-stdin", "--username", "test-staff", "--role", "STAFF"),
            arrayOf("--username", "test-staff", "--password-stdin", "--role", "STAFF"),
            arrayOf("--username", "test-staff", "--role", "STAFF", "--password-stdin"),
            arrayOf("--role=STAFF", "--username=test-staff", "--password-stdin"),
        ).forEach { args ->
            val parsed = AccountArgs.parse(args)
            assertTrue(parsed.passwordStdin, args.joinToString(" "))
            assertEquals(expected, parsed.options, args.joinToString(" "))
        }
    }
    @Test fun `未指定 password-stdin 時為互動模式`() {
        assertFalse(AccountArgs.parse(arrayOf("--username", "test-staff")).passwordStdin)
    }
    @Test fun `缺值時不會把 password-stdin 吞成帳號或角色`() {
        assertFailsWith<IllegalArgumentException> { AccountArgs.parse(arrayOf("--username", "--password-stdin", "--role", "STAFF")) }
        assertFailsWith<IllegalArgumentException> { AccountArgs.parse(arrayOf("--username", "test-staff", "--role", "--password-stdin")) }
        assertFailsWith<IllegalArgumentException> { AccountArgs.parse(arrayOf("--username", "test-staff", "--role")) }
    }
    @Test fun `拒絕命令列密碼、未知與重複參數`() {
        assertFailsWith<IllegalArgumentException> { AccountArgs.parse(arrayOf("--password", "x")) }
        assertFailsWith<IllegalArgumentException> { AccountArgs.parse(arrayOf("--password=x")) }
        assertFailsWith<IllegalArgumentException> { AccountArgs.parse(arrayOf("--role", "STAFF", "--role=MANAGER")) }
    }
}
