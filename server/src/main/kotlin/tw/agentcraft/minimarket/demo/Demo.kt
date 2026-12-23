package tw.agentcraft.minimarket.demo

import org.springframework.core.env.Environment
import org.springframework.stereotype.Component
import org.springframework.stereotype.Service
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController
import org.springframework.http.ResponseEntity
import tw.agentcraft.minimarket.admin.Accounts

@Component
class DemoSettings(private val env: Environment) {
    val enabled get() = env.getProperty("MINIMARKET_DEMO_MODE", "false").toBooleanStrict()
    val password get() = env.getProperty("MINIMARKET_DEMO_PASSWORD")?.takeIf(::validPassword)
    val minutes get() = env.getProperty("MINIMARKET_DEMO_RESET_MINUTES", "60").toInt().also { require(it > 0) }
    fun checkReset(database: String) {
        require(enabled) { "未開啟示範模式，拒絕重置" }
        require(database.split('_', '-').any { it == "demo" }) { "資料庫名稱必須包含獨立 demo 段落" }
        require(password != null) { "示範密碼至少 12 字元且 UTF-8 不超過 72 位元組" }
    }
    companion object {
        fun validPassword(value: String) = value.isNotBlank() && value.length >= 12 && value.toByteArray().size <= 72
        const val LOCK = 140014L
    }
}

data class DemoAccountInfo(val email: String, val role: String, val label: String)
data class DemoInfo(val reset_minutes: Int, val accounts: List<DemoAccountInfo>, val password: String?)

@RestController
class DemoController(private val settings: DemoSettings) {
    @GetMapping("/api/demo")
    fun demo(): ResponseEntity<DemoInfo> {
        if (!settings.enabled) return ResponseEntity.notFound().header("Cache-Control", "no-store").build()
        return ResponseEntity.ok().header("Cache-Control", "no-store").body(DemoInfo(settings.minutes, listOf(
            DemoAccountInfo("manager@test.com", "MANAGER", "店長"),
            DemoAccountInfo("staff@test.com", "STAFF", "店員")
        ), settings.password))
    }
}

@Service
class DemoReset(private val jdbc: JdbcTemplate, private val accounts: Accounts, private val settings: DemoSettings) {
    @Transactional
    fun reset(): String {
        val started = System.nanoTime()
        settings.checkReset(jdbc.queryForObject("SELECT current_database()", String::class.java)!!)
        jdbc.queryForList("SELECT pg_advisory_xact_lock(?)", DemoSettings.LOCK)
        jdbc.execute("DELETE FROM guest_order_lines")
        jdbc.execute("DELETE FROM order_status_events")
        jdbc.execute("DELETE FROM guest_orders")
        // 訂單全部清空後流水號才可歸零，否則每次重置後範例訂單的編號都會往後跳。
        jdbc.execute("DELETE FROM order_number_counters")
        jdbc.execute("DELETE FROM products")
        jdbc.execute("DELETE FROM store_accounts")
        jdbc.update("UPDATE demo_generation SET generation=generation+1 WHERE id=1")
        val catalog = demoCatalog()
        catalog.forEach { p ->
            jdbc.update("INSERT INTO products(id,name,unit_price,stock,category,illustration) VALUES (?,?,?,?,?,?)", p.id, p.name, p.price, p.stock, p.category, p.illustration)
        }
        // 範例訂單讓後台有資料可看；歷史訂單不扣庫存，與本機 seed:demo 相同
        repeat(DEMO_ORDERS) { n ->
            val lines = (0 until 1 + n % 4).map { j -> catalog[(n * 3 + j * 5) % catalog.size] to 1 + (n + j) % 3 }
            val id = java.util.UUID.nameUUIDFromBytes("minimarket-demo-order-${n + 1}".toByteArray())
            val total = lines.sumOf { (p, q) -> p.price * q }
            val fingerprint = lines.map { (p, q) -> "${p.id}:$q" }.sorted().joinToString(",")
            jdbc.update("INSERT INTO guest_orders(id,request_key,fingerprint,total,status,created_at) VALUES (?,?,?,?,?, now() - make_interval(hours => ?))",
                id, id, fingerprint, total, listOf("NEW", "PREPARING", "COMPLETED")[n % 3], n * 5)
            lines.forEach { (p, q) ->
                jdbc.update("INSERT INTO guest_order_lines(order_id,product_id,name,unit_price,quantity,subtotal) VALUES (?,?,?,?,?,?)", id, p.id, p.name, p.price, q, p.price * q)
            }
        }
        accounts.create("manager@test.com", "MANAGER", settings.password!!.toCharArray(), settings.password!!.toCharArray())
        accounts.create("staff@test.com", "STAFF", settings.password!!.toCharArray(), settings.password!!.toCharArray())
        return "重置完成：商品 ${catalog.size}、庫存 ${catalog.sumOf { it.stock }}、範例訂單 $DEMO_ORDERS、帳號 2；既有 Session／CSRF token 已失效；耗時 ${(System.nanoTime()-started)/1_000_000} ms"
    }
}

const val DEMO_ORDERS = 40

data class CatalogItem(val id: Long, val name: String, val price: Int, val stock: Int, val category: String, val illustration: String)

/** 示範商品與本機 scripts/seed-demo.mjs 共用 demo/catalog.json。 */
fun demoCatalog(): List<CatalogItem> =
    CatalogItem::class.java.getResourceAsStream("/demo/catalog.json")!!.use {
        tools.jackson.module.kotlin.jacksonObjectMapper().readValue(it, object : tools.jackson.core.type.TypeReference<List<CatalogItem>>() {})
    }
