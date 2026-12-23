package tw.agentcraft.minimarket.demo

import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import tw.agentcraft.minimarket.admin.Accounts
import tw.agentcraft.minimarket.orders.OrderService
import tw.agentcraft.minimarket.orders.CartRequest
import tw.agentcraft.minimarket.cart.domain.CartLine
import java.util.UUID
import kotlin.test.*

@Tag("integration")
@EnabledIfEnvironmentVariable(named="MINI_DEMO_TEST_DATABASE_URL", matches=".+")
@org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
@SpringBootTest(properties=["MINIMARKET_DEMO_MODE=true", "MINIMARKET_DEMO_PASSWORD=integration-test-only-014"])
class DemoResetIntegrationTests {
    companion object {
        @JvmStatic @DynamicPropertySource fun database(registry: DynamicPropertyRegistry) {
            val url = System.getenv("MINI_DEMO_TEST_DATABASE_URL")
            require(url.endsWith("/minimarket_demo_test")) { "僅允許可清除的 minimarket_demo_test 資料庫" }
            registry.add("spring.datasource.url") { url }
            registry.add("spring.datasource.username") { System.getenv("MINI_TEST_DATABASE_USERNAME") }
            registry.add("spring.datasource.password") { System.getenv("MINI_TEST_DATABASE_PASSWORD") }
        }
    }
    @Autowired private lateinit var transactionManager: org.springframework.transaction.PlatformTransactionManager
    @Autowired private lateinit var mvc: org.springframework.test.web.servlet.MockMvc
    @Autowired private lateinit var reset: DemoReset
    @Autowired private lateinit var jdbc: JdbcTemplate
    @Autowired private lateinit var accounts: Accounts
    @Autowired private lateinit var orders: OrderService
    @Test fun `重置兩次結果一致且兩帳號均能通過登入驗證`() {
        reset.reset()
        val first = demoCatalog().first()
        val lineCount = jdbc.queryForObject("SELECT count(*) FROM guest_order_lines", Int::class.java)
        fun products() = jdbc.queryForList("SELECT * FROM products ORDER BY id")
        val expected = products()
        val generation = jdbc.queryForObject("SELECT generation FROM demo_generation", Long::class.java)!!
        orders.create(UUID.randomUUID(), CartRequest(listOf(CartLine(first.id, 1))))
        accounts.create("temporary", "STAFF", "temporary-test-014".toCharArray(), "temporary-test-014".toCharArray())
        reset.reset()
        assertEquals(expected, products())
        assertEquals(DEMO_ORDERS, jdbc.queryForObject("SELECT count(*) FROM guest_orders", Int::class.java))
        assertEquals(lineCount, jdbc.queryForObject("SELECT count(*) FROM guest_order_lines", Int::class.java))
        assertEquals(2, jdbc.queryForObject("SELECT count(*) FROM store_accounts", Int::class.java))
        assertEquals(generation+1, jdbc.queryForObject("SELECT generation FROM demo_generation", Long::class.java))
        var session: org.springframework.mock.web.MockHttpSession? = null
        for (email in listOf("manager@test.com", "staff@test.com")) {
            val loginPage = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/login")).andReturn().request.getSession(false) as org.springframework.mock.web.MockHttpSession
            val result = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/login")
                .session(loginPage).param("username", email).param("password", "integration-test-only-014")
                .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf()))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl("/admin")).andReturn()
            session = result.request.getSession(false) as org.springframework.mock.web.MockHttpSession
        }
        reset.reset()
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/admin").session(session!!))
            .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isUnauthorized)
        assertTrue(session!!.isInvalid)
    }
    @Test fun `重置清除訂單狀態歷程與流水號 範例訂單從一號重新編`() {
        fun count(table: String) = jdbc.queryForObject("SELECT count(*) FROM $table", Int::class.java)!!
        // 每天的編號都必須是 1 到當日筆數；不比對日期，避免測試跨日失敗。
        fun assertNumbering() {
            assertEquals(DEMO_ORDERS, count("guest_orders"))
            assertEquals(DEMO_ORDERS, count("order_status_events"))
            assertEquals(DEMO_ORDERS, jdbc.queryForObject("SELECT sum(last) FROM order_number_counters", Int::class.java))
            jdbc.queryForList("SELECT order_no FROM guest_orders", String::class.java).map { it!! }.groupBy { it.substringBeforeLast('-') }.forEach { (day, numbers) ->
                assertEquals((1..numbers.size).toList(), numbers.map { it.substringAfterLast('-').toInt() }.sorted(), day)
            }
        }
        reset.reset()
        repeat(2) {
            val order = orders.create(UUID.randomUUID(), CartRequest(listOf(CartLine(demoCatalog().first().id, 1))))
            jdbc.update("UPDATE guest_orders SET status='PREPARING' WHERE id=?", order.id)
            assertEquals(DEMO_ORDERS + 2, count("order_status_events"))
            assertEquals(DEMO_ORDERS + 1, jdbc.queryForObject("SELECT sum(last) FROM order_number_counters", Int::class.java))
            reset.reset()
            assertNumbering()
        }
    }
    @Test fun `所有業務資料表都納入重置 新增資料表時必須一併檢查`() {
        reset.reset()
        fun counts() = jdbc.queryForList("SELECT table_name FROM information_schema.tables WHERE table_schema='public' AND table_type='BASE TABLE'", String::class.java)
            .map { it!! }.filter { it !in setOf("flyway_schema_history", "demo_generation") }.sorted()
            .associateWith { jdbc.queryForObject("SELECT count(*) FROM $it", Int::class.java)!! }
        val expected = counts()
        assertEquals(setOf("guest_order_lines", "guest_orders", "order_number_counters", "order_status_events", "product_variants", "products", "store_accounts"),
            expected.keys, "資料表有增減，請確認 DemoReset 與本測試都已涵蓋")
        // 每張表都多放一筆，含不在範例目錄內的商品與規格分組。
        val extra = jdbc.queryForObject("INSERT INTO products(name,unit_price,stock) VALUES ('重置測試商品',10,5) RETURNING id", Long::class.java)!!
        jdbc.update("INSERT INTO product_variants(product_id,sku_id,label) VALUES (?,?,'測試規格')", extra, demoCatalog().first().id)
        val order = orders.create(UUID.randomUUID(), CartRequest(listOf(CartLine(extra, 1))))
        jdbc.update("UPDATE guest_orders SET created_at=created_at - interval '30 days' WHERE id=?", order.id)
        jdbc.update("INSERT INTO order_number_counters(day,last) VALUES ('2000-01-01',1)")
        accounts.create("temporary-all", "STAFF", "temporary-test-014".toCharArray(), "temporary-test-014".toCharArray())
        counts().forEach { (table, count) -> assertTrue(count > expected.getValue(table), "$table 應多出測試資料") }
        reset.reset()
        assertEquals(expected - "order_number_counters", counts() - "order_number_counters")
        assertEquals(DEMO_ORDERS, jdbc.queryForObject("SELECT sum(last) FROM order_number_counters", Int::class.java))
    }
    @Test fun `進行中的下單交易先提交 重置等待後清除訂單且庫存一致`() {
        val first = demoCatalog().first()
        reset.reset()
        val holding = java.util.concurrent.CountDownLatch(1)
        val release = java.util.concurrent.CountDownLatch(1)
        val resetting = java.util.concurrent.CountDownLatch(1)
        val executor = java.util.concurrent.Executors.newFixedThreadPool(2)
        try {
            val order = executor.submit {
                org.springframework.transaction.support.TransactionTemplate(transactionManager).executeWithoutResult {
                    orders.create(UUID.randomUUID(), CartRequest(listOf(CartLine(first.id, 1))))
                    holding.countDown()
                    check(release.await(10, java.util.concurrent.TimeUnit.SECONDS))
                }
            }
            assertTrue(holding.await(10, java.util.concurrent.TimeUnit.SECONDS))
            val clearing = executor.submit { resetting.countDown(); reset.reset() }
            assertTrue(resetting.await(5, java.util.concurrent.TimeUnit.SECONDS))
            assertFailsWith<java.util.concurrent.TimeoutException> { clearing.get(250, java.util.concurrent.TimeUnit.MILLISECONDS) }
            release.countDown()
            order.get(10, java.util.concurrent.TimeUnit.SECONDS)
            clearing.get(10, java.util.concurrent.TimeUnit.SECONDS)
            assertEquals(DEMO_ORDERS, jdbc.queryForObject("SELECT count(*) FROM guest_orders", Int::class.java))
            assertEquals(first.stock, jdbc.queryForObject("SELECT stock FROM products WHERE id=?", Int::class.java, first.id))
        } finally {
            release.countDown()
            executor.shutdownNow()
        }
    }

    private fun managerSession(): org.springframework.mock.web.MockHttpSession {
        val loginPage = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/login")).andReturn().request.getSession(false) as org.springframework.mock.web.MockHttpSession
        val result = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/login")
            .session(loginPage).param("username", "manager@test.com").param("password", "integration-test-only-014")
            .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf())).andReturn()
        return result.request.getSession(false) as org.springframework.mock.web.MockHttpSession
    }

    /** 已登入的示範請求讀到 table 時先被鎖住，等 change 提交後才繼續，固定重現兩次查詢之間的資料變更。 */
    private fun readWhileChanging(path: String, table: String, change: () -> Unit): org.springframework.mock.web.MockHttpServletResponse {
        val session = managerSession()
        val executor = java.util.concurrent.Executors.newSingleThreadExecutor()
        try {
            val reading = org.springframework.transaction.support.TransactionTemplate(transactionManager).execute {
                jdbc.execute("LOCK TABLE $table IN ACCESS EXCLUSIVE MODE")
                val request = executor.submit<org.springframework.mock.web.MockHttpServletResponse> {
                    mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(path).session(session)).andReturn().response
                }
                val deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(10)
                while (jdbc.queryForObject("SELECT count(*) FROM pg_locks WHERE NOT granted AND relation=?::regclass", Int::class.java, table) == 0) {
                    check(System.nanoTime() < deadline) { "請求沒有等待 $table 的鎖" }
                    Thread.sleep(20)
                }
                change()
                request
            }!!
            return reading.get(10, java.util.concurrent.TimeUnit.SECONDS)
        } finally {
            executor.shutdownNow()
        }
    }

    private fun addVariant(owner: Long): Long {
        val sku = jdbc.queryForObject("INSERT INTO products(name,category,unit_price,stock) VALUES ('S033 並行規格','茶葉',120,3) RETURNING id", Long::class.java)!!
        jdbc.update("INSERT INTO product_variants(product_id,sku_id,label,position) VALUES (?,?,'並行規格',99)", owner, sku)
        return sku
    }

    @Test fun `示範模式讀取後台商品列表時新增規格 SKU 不會回 500`() {
        reset.reset()
        val owner = demoCatalog().first().id
        try {
            var sku = 0L
            val response = readWhileChanging("/api/admin/products", "product_variants") { sku = addVariant(owner) }
            assertEquals(200, response.status)
            val products = tools.jackson.databind.json.JsonMapper.builder().build().readTree(response.contentAsString)
            fun find(id: Long) = (0 until products.size()).map { products.get(it) }.singleOrNull { it.path("product").path("id").asLong() == id }
            // 規格與可售 SKU 來自同一次查詢：兩邊都看得到，或都看不到。
            val listed = find(owner)!!.path("variants").let { all -> (0 until all.size()).any { all.get(it).path("product").path("id").asLong() == sku } }
            assertEquals(listed, find(sku) != null)
            if (listed) assertEquals(owner, find(sku)!!.path("variantOf").asLong())
        } finally {
            jdbc.update("DELETE FROM products WHERE name='S033 並行規格'")
        }
    }

    @Test fun `示範模式讀取單一後台商品時規格 SKU 被移除不會回 500`() {
        reset.reset()
        val owner = demoCatalog().first().id
        try {
            val sku = addVariant(owner)
            val response = readWhileChanging("/api/admin/products/$owner", "products") { jdbc.update("DELETE FROM products WHERE id=?", sku) }
            assertEquals(200, response.status)
            assertFalse(response.contentAsString.contains("並行規格"))
        } finally {
            jdbc.update("DELETE FROM products WHERE name='S033 並行規格'")
        }
    }
    @Test fun `示範模式重複推進訂單回 409 不會變成 500`() {
        reset.reset()
        val id = jdbc.queryForObject("SELECT id FROM guest_orders WHERE status='NEW' LIMIT 1", UUID::class.java)!!
        val session = org.springframework.mock.web.MockHttpSession()
        fun advance() = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/admin/orders/$id/status")
            .session(session).contentType("application/json").content("""{"status":"PREPARING"}""")
            .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user("manager@test.com").roles("MANAGER"))
            .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf())).andReturn().response.status
        assertEquals(200, advance())
        assertEquals(409, advance())
        assertEquals("PREPARING", jdbc.queryForObject("SELECT status FROM guest_orders WHERE id=?", String::class.java, id))
    }
}
