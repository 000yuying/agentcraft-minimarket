package tw.agentcraft.minimarket.admin

import org.junit.jupiter.api.*
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import java.net.*
import java.net.http.*
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.test.assertFalse
import kotlin.test.assertFailsWith

@Tag("integration")
@EnabledIfEnvironmentVariable(named="MINI_TEST_DATABASE_URL", matches=".+")
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestMethodOrder(MethodOrderer.OrderAnnotation::class)
class AdminIntegrationTests {
    companion object {
        @JvmStatic @DynamicPropertySource fun database(registry: DynamicPropertyRegistry) {
            val url = System.getenv("MINI_TEST_DATABASE_URL")
            require(url.endsWith("/agentcraft_mini_s004_test")) { "只允許 MiniMarket 專用測試資料庫" }
            registry.add("spring.datasource.url") { url }
            registry.add("spring.datasource.username") { System.getenv("MINI_TEST_DATABASE_USERNAME") }
            registry.add("spring.datasource.password") { System.getenv("MINI_TEST_DATABASE_PASSWORD") }
        }
    }
    @LocalServerPort private var port: Int = 0
    @Autowired private lateinit var accounts: Accounts
    @Autowired private lateinit var jdbc: JdbcTemplate
    private var cookies = CookieManager(null, CookiePolicy.ACCEPT_ALL)
    private var client = HttpClient.newBuilder().cookieHandler(cookies).build()
    private val password = "synthetic-password-2026"
    @BeforeEach fun seed() {
        jdbc.update("DELETE FROM store_accounts WHERE username IN ('s005-manager','s005-staff')")
        for ((username, role) in listOf("s005-manager" to "MANAGER", "s005-staff" to "STAFF")) {
            accounts.create(username, role, password.toCharArray(), password.toCharArray())
        }
        jdbc.update("INSERT INTO products(id,name,unit_price,stock) VALUES (95005,'登入測試商品',1,10) ON CONFLICT (id) DO UPDATE SET stock=10")
        cookies = CookieManager(null, CookiePolicy.ACCEPT_ALL)
        client = HttpClient.newBuilder().cookieHandler(cookies).build()
    }
    private fun call(path: String, form: String? = null): HttpResponse<String> {
        val builder = HttpRequest.newBuilder(URI("http://127.0.0.1:$port$path")).timeout(java.time.Duration.ofSeconds(15))
        if (form == null) builder.GET() else builder.header("Content-Type", "application/x-www-form-urlencoded").POST(HttpRequest.BodyPublishers.ofString(form))
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString())
    }
    private fun token(path: String) = URLEncoder.encode(Regex("name='_csrf' value='([^']+)'").find(call(path).body())!!.groupValues[1], Charsets.UTF_8)
    private fun login(username: String = "s005-manager", secret: String = password) = call("/login", "username=$username&password=$secret&_csrf=${token("/login")}")

    @Test fun `示範 seed 重跑更新角色及密碼且只留一筆`() {
        val first = java.util.UUID.randomUUID().toString()
        val second = java.util.UUID.randomUUID().toString()
        val encoder = org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder()
        try {
            jdbc.update("DELETE FROM store_accounts WHERE username='manager@test.com'")
            accounts.seedDemo(first.toCharArray())
            jdbc.update("UPDATE store_accounts SET role='STAFF' WHERE username='manager@test.com'")
            accounts.seedDemo(second.toCharArray())
            accounts.seedDemo(second.toCharArray())
            val account = accounts.loadUserByUsername("manager@test.com")
            assertTrue(account.authorities.any { it.authority == "ROLE_MANAGER" })
            assertTrue(encoder.matches(second, account.password))
            assertFalse(encoder.matches(first, account.password))
            assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM store_accounts WHERE username='manager@test.com'", Int::class.java))
        } finally { jdbc.update("DELETE FROM store_accounts WHERE username='manager@test.com'") }
    }

    @Test @Order(1) fun `真實資料庫建立帳號雜湊及重複失敗`() {
        val hash = jdbc.queryForObject("SELECT password_hash FROM store_accounts WHERE username='s005-manager'", String::class.java)!!
        assertTrue(hash.startsWith("$" + "2"))
        assertFalse(hash.contains(password))
        assertEquals("帳號已存在", assertFailsWith<IllegalArgumentException> { accounts.create("s005-manager", "MANAGER", password.toCharArray(), password.toCharArray()) }.message)
    }
    @Test @Order(2) fun `未登入後台導向登入且訪客頁仍可讀`() {
        assertEquals(302, call("/admin").statusCode())
        assertTrue(call("/admin").headers().firstValue("location").orElse("").endsWith("/login"))
        assertEquals(200, call("/").statusCode())
        assertEquals(200, call("/api/products").statusCode())
        assertEquals(403, call("/api/private-probe").statusCode())
    }
    @Test @Order(3) fun `店長登入可看訂單庫存並調整`() {
        val cookieHeaders = call("/login").headers().allValues("set-cookie").joinToString(";")
        assertTrue(cookieHeaders.contains("HttpOnly", ignoreCase=true))
        assertTrue(cookieHeaders.contains("SameSite=Lax", ignoreCase=true))
        assertEquals(302, login().statusCode())
        val page = call("/admin")
        assertEquals(200, page.statusCode())
        assertTrue(page.body().contains("訂單"))
        assertTrue(call("/admin/products").body().contains("登入測試商品"))
        assertEquals(302, call("/admin/stock", "productId=95005&stock=8&_csrf=${token("/admin")}").statusCode())
        assertEquals(8, jdbc.queryForObject("SELECT stock FROM products WHERE id=95005", Int::class.java))
        assertEquals(400, call("/admin/stock", "productId=95005&stock=-1&_csrf=${token("/admin")}").statusCode())
    }
    @Test @Order(4) fun `店員唯讀且偽造操作被拒絕`() {
        login("s005-staff")
        assertEquals(200, call("/admin").statusCode())
        assertFalse(call("/admin/products").body().contains("調整庫存</button>"))
        assertEquals(403, call("/admin/stock", "productId=95005&stock=8&_csrf=${token("/admin")}").statusCode())
        assertEquals(10, jdbc.queryForObject("SELECT stock FROM products WHERE id=95005", Int::class.java))
    }
    @Test @Order(5) fun `缺少 CSRF 無法登入調庫存或登出`() {
        assertEquals(403, call("/login", "username=s005-manager&password=$password").statusCode())
        login()
        assertEquals(403, call("/admin/stock", "productId=95005&stock=8").statusCode())
        assertEquals(403, call("/logout", "").statusCode())
    }
    @Test @Order(6) fun `登出後舊 Session 失效`() {
        login()
        val oldCookie = cookies.cookieStore.cookies.first { it.name == "JSESSIONID" }.value
        assertEquals(302, call("/logout", "_csrf=${token("/admin")}").statusCode())
        assertEquals(302, call("/admin").statusCode())
        val oldRequest = HttpRequest.newBuilder(URI("http://127.0.0.1:$port/admin")).header("Cookie", "JSESSIONID=$oldCookie").GET().build()
        assertEquals(302, HttpClient.newHttpClient().send(oldRequest, HttpResponse.BodyHandlers.ofString()).statusCode())
    }
    @Test @Order(7) fun `錯誤密碼與未知帳號顯示相同通用訊息`() {
        assertTrue(login(secret="wrong-password").headers().firstValue("location").orElse("").contains("error"))
        val known = call("/login?error").body()
        login("unknown-test-account", "wrong-password")
        val unknown = call("/login?error").body()
        assertTrue(known.contains("登入失敗，請檢查帳密或稍後再試。"))
        assertTrue(unknown.contains("登入失敗，請檢查帳密或稍後再試。"))
        assertEquals(302, call("/admin").statusCode())
        login() // 清除此 IP 失敗計數
    }
    @Test @Order(8) fun `店長可依序推進且拒絕跳級倒退及重送`() {
        val id = java.util.UUID.randomUUID()
        jdbc.update("INSERT INTO guest_orders(id,request_key,fingerprint,total) VALUES (?,?,?,0)", id, id, "status-test")
        try {
            login()
            fun update(status: String) = call("/admin/orders/$id/status", "status=$status&_csrf=${token("/admin/orders")}").statusCode()
            val dashboard = call("/admin").body()
            assertTrue(dashboard.contains("開始備貨</button>"))
            assertTrue(dashboard.contains("近 14 天訂單"))
            assertTrue(dashboard.contains("title='$id'"))
            assertTrue(dashboard.contains("aria-label=訂單分頁"))
            assertEquals(200, call("/admin?status=NEW&page=999").statusCode())
            assertEquals(400, update("COMPLETED"))
            assertEquals(302, update("PREPARING"))
            assertEquals("PREPARING", jdbc.queryForObject("SELECT status FROM guest_orders WHERE id=?", String::class.java, id))
            assertEquals(400, update("NEW"))
            assertEquals(400, update("PREPARING"))
            assertEquals(302, update("COMPLETED"))
            assertEquals(400, update("COMPLETED"))
            assertEquals(400, update("INVALID"))
        } finally { jdbc.update("DELETE FROM guest_orders WHERE id=?", id) }
    }
    @Test @Order(9) fun `店員狀態唯讀及缺少 CSRF 均拒絕推進`() {
        val id = java.util.UUID.randomUUID()
        jdbc.update("INSERT INTO guest_orders(id,request_key,fingerprint,total) VALUES (?,?,?,0)", id, id, "security-test")
        try {
            login("s005-staff")
            val page = call("/admin/orders")
            assertTrue(page.body().contains("新訂單"))
            assertFalse(page.body().contains("開始備貨</button>"))
            assertFalse(page.body().contains("店長操作"))
            assertEquals(403, call("/admin/orders/$id/status", "status=PREPARING&_csrf=${token("/admin/orders")}").statusCode())
            login()
            assertEquals(403, call("/admin/orders/$id/status", "status=PREPARING").statusCode())
            assertEquals("NEW", jdbc.queryForObject("SELECT status FROM guest_orders WHERE id=?", String::class.java, id))
        } finally { jdbc.update("DELETE FROM guest_orders WHERE id=?", id) }
    }
    @Test @Order(9) fun `明細列出揀貨清單並可推進，狀態過期時帶回最新內容`() {
        val id = java.util.UUID.randomUUID()
        jdbc.update("INSERT INTO guest_orders(id,request_key,fingerprint,total,phone_last3) VALUES (?,?,?,2,'678')", id, id, "detail-test")
        jdbc.update("INSERT INTO guest_order_lines(order_id,product_id,name,unit_price,quantity,subtotal) VALUES (?,95005,'<b>測試</b>',1,2,2)", id)
        val number = jdbc.queryForObject("SELECT order_no FROM guest_orders WHERE id=?", String::class.java, id)!!
        try {
            assertEquals(302, call("/admin/orders/$id").statusCode())
            login("s005-staff")
            val readonly = call("/admin/orders/$id").body()
            assertTrue(readonly.contains(number) && readonly.contains("678") && readonly.contains("&lt;b&gt;測試&lt;/b&gt;"))
            assertFalse(readonly.contains("<b>測試</b>"))
            assertFalse(readonly.contains("開始備貨</button>"))
            assertEquals(404, call("/admin/orders/${java.util.UUID.randomUUID()}").statusCode())
            login()
            fun advance(status: String) = call("/admin/orders/$id/status", "status=$status&from=detail&_csrf=${token("/admin")}")
            assertFalse(call("/admin/orders/$id").body().contains("data-pick="))
            assertTrue(advance("PREPARING").headers().firstValue("location").orElse("").endsWith("/admin/orders/$id"))
            assertTrue(call("/admin/orders/$id").body().contains("required form=pick-form data-pick='95005'"))
            assertTrue(advance("PREPARING").headers().firstValue("location").orElse("").endsWith("notice=stale"))
            assertTrue(call("/admin/orders/$id?notice=stale").body().contains("已被更新"))
            advance("COMPLETED")
            assertFalse(call("/admin/orders/$id").body().contains("data-pick="))
        } finally {
            jdbc.update("DELETE FROM guest_order_lines WHERE order_id=?", id)
            jdbc.update("DELETE FROM guest_orders WHERE id=?", id)
        }
    }
    @Test @Order(9) fun `可用編號片段或識別碼搜尋，條件保留在分頁籤且安全輸出`() {
        val id = java.util.UUID.randomUUID(); val other = java.util.UUID.randomUUID()
        for (key in listOf(id, other)) jdbc.update("INSERT INTO guest_orders(id,request_key,fingerprint,total) VALUES (?,?,?,0)", key, key, "search-test")
        fun number(key: java.util.UUID) = jdbc.queryForObject("SELECT order_no FROM guest_orders WHERE id=?", String::class.java, key)!!
        try {
            login()
            for (query in listOf(number(id), number(id).lowercase(), "%23" + number(id), id.toString().take(13))) {
                val body = call("/admin?q=$query").body()
                assertTrue(body.contains("title='$id'"), query)
                assertFalse(body.contains("title='$other'"), query)
            }
            // 流水號只比對編號結尾，不會因為日期或識別碼含有相同數字而混入其他訂單。
            val tail = number(id).substringAfterLast('-')
            assertTrue(call("/admin?q=$tail").body().let { it.contains("title='$id'") && !it.contains("title='$other'") })
            assertTrue(call("/admin?q=${number(id).substring(6, 9)}").body().let { !it.contains("title='$id'") || number(id).endsWith(number(id).substring(6, 9)) })
            assertTrue(call("/admin?q=${number(id)}").body().contains("/admin?status=NEW&amp;q=${number(id)}"))
            val hostile = call("/admin?q=%27%3E%3Cscript%3Ex").body()
            assertTrue(hostile.contains("找不到符合") && !hostile.contains("'><script>x"))
        } finally { for (key in listOf(id, other)) jdbc.update("DELETE FROM guest_orders WHERE id=?", key) }
    }
    @Test @Order(10) fun `同 IP 五次失敗後即使正確密碼也暫停登入`() {
        repeat(5) { login(secret="wrong-password") }
        assertTrue(login().headers().firstValue("location").orElse("").contains("error"))
        assertEquals(302, call("/admin").statusCode())
    }
}
