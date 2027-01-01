package tw.agentcraft.minimarket.orders

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import tw.agentcraft.minimarket.cart.domain.*
import tw.agentcraft.minimarket.catalog.domain.CatalogFilter
import tw.agentcraft.minimarket.catalog.domain.CatalogSort
import java.util.UUID
import java.math.BigDecimal

open class OrderConflict(message: String) : RuntimeException(message)
class OrderMissing : RuntimeException("訂單不存在")
class ProductMissing : RuntimeException("商品不存在")
/** MINI-S041：送單當下（已鎖定商品列）庫存不足的品項；available 為鎖定時的實際庫存。 */
data class StockShortage(val productId: Long, val name: String, val requested: Int, val available: Int)
class StockShortageConflict(val shortages: List<StockShortage>) : OrderConflict("有 ${shortages.size} 樣商品庫存不足，請調整數量後再送出")
data class ProductVariant(val label: String, val product: CatalogProduct)
data class ProductDetail(val product: CatalogProduct, val variants: List<ProductVariant>)
data class CategorySummary(val name: String, val count: Int)
data class CartRequest(val lines: List<CartLine>)
/** 下單請求；手機只收末三碼（查單用），完整號碼不進系統。刻意不實作 toString，避免進入日誌。 */
class OrderRequest(val lines: List<CartLine>, val phoneLast3: String? = null)
/** orderNumber 為給人看的訂單編號（guest_orders.order_no），名稱與查單 API 一致；id 仍是查詢憑證。 */
data class GuestOrder(val id: UUID, val lines: List<QuotedLine>, val total: BigDecimal, val status: String, val createdAt: java.time.Instant, val orderNumber: String)

@Service
class OrderService(private val jdbc: JdbcTemplate) {
    @Transactional(readOnly = true, isolation = org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    fun product(id: Long): ProductDetail {
        require(id > 0) { "商品識別必須大於零" }
        val product = jdbc.query("SELECT id,name,unit_price,stock,category,illustration FROM products WHERE id=?", { rs, _ ->
            CatalogProduct(rs.getLong("id"), rs.getString("name"), rs.getBigDecimal("unit_price"), rs.getInt("stock"), rs.getString("category"), rs.getString("illustration"))
        }, id).firstOrNull() ?: throw ProductMissing()
        val variants = jdbc.query("""
            SELECT v.label,p.id,p.name,p.unit_price,p.stock,p.category,p.illustration
            FROM product_variants v JOIN products p ON p.id=v.sku_id
            WHERE v.product_id=? ORDER BY v.position,p.id
        """.trimIndent(), { rs, _ ->
            ProductVariant(rs.getString("label"), CatalogProduct(rs.getLong("id"), rs.getString("name"), rs.getBigDecimal("unit_price"), rs.getInt("stock"), rs.getString("category"), rs.getString("illustration")))
        }, id)
        return ProductDetail(product, variants.ifEmpty { listOf(ProductVariant("單一規格", product)) })
    }
    fun products(): List<CatalogProduct> = jdbc.query("SELECT id,name,unit_price,stock,category,illustration FROM products ORDER BY id") { rs, _ ->
        CatalogProduct(rs.getLong("id"), rs.getString("name"), rs.getBigDecimal("unit_price"), rs.getInt("stock"), rs.getString("category"), rs.getString("illustration"))
    }
    fun search(filter: CatalogFilter): List<CatalogProduct> {
        val conditions = mutableListOf<String>()
        val arguments = mutableListOf<Any>()
        fun where(condition: String, vararg values: Any) { conditions.add(condition); arguments.addAll(values) }
        // 以 strpos 比對，使用者輸入的 % 與 _ 不會被當成萬用字元。
        filter.keyword?.let { where("strpos(lower(name), lower(?)) > 0", it) }
        if (filter.categories.isNotEmpty()) where("category IN (${filter.categories.joinToString(",") { "?" }})", *filter.categories.toTypedArray())
        filter.minPrice?.let { where("unit_price >= ?", it) }
        filter.maxPrice?.let { where("unit_price <= ?", it) }
        if (filter.inStock) where("stock > 0")
        val order = when (filter.sort) {
            CatalogSort.PRICE_ASC -> "unit_price ASC, id"
            CatalogSort.PRICE_DESC -> "unit_price DESC, id"
            null -> "id"
        }
        val clause = if (conditions.isEmpty()) "" else " WHERE ${conditions.joinToString(" AND ")}"
        return jdbc.query("SELECT id,name,unit_price,stock,category,illustration FROM products$clause ORDER BY $order", { rs, _ ->
            CatalogProduct(rs.getLong("id"), rs.getString("name"), rs.getBigDecimal("unit_price"), rs.getInt("stock"), rs.getString("category"), rs.getString("illustration"))
        }, *arguments.toTypedArray())
    }
    /** 分類依其最早建立的商品排列；數量包含售完商品，不受目前篩選條件影響。 */
    fun categories(): List<CategorySummary> = jdbc.query("SELECT category,count(*) AS total FROM products GROUP BY category ORDER BY min(id)") { rs, _ ->
        CategorySummary(rs.getString("category"), rs.getInt("total"))
    }
    fun quote(request: CartRequest): CartQuote = quoteCart(request.lines, products())

    @Transactional
    fun create(key: UUID, request: CartRequest, phoneLast3: String? = null): GuestOrder {
        jdbc.queryForList("SELECT pg_advisory_xact_lock_shared(?)", tw.agentcraft.minimarket.demo.DemoSettings.LOCK)
        require(request.lines.isNotEmpty() && request.lines.size <= 100) { "購物車須有 1 至 100 種商品" }
        require(request.lines.map { it.productId }.toSet().size == request.lines.size) { "商品識別不得重複" }
        require(request.lines.all { it.productId > 0 && it.quantity > 0 }) { "商品識別及數量必須大於零" }
        require(phoneLast3 == null || Regex("[0-9]{3}").matches(phoneLast3)) { "手機末三碼須為三位數字" }
        // 沒留末三碼時維持原本格式，舊訂單的重送仍可比對。
        val fingerprint = request.lines.sortedBy { it.productId }.joinToString(",") { "${it.productId}:${it.quantity}" } + (phoneLast3?.let { "|$it" } ?: "")
        // PostgreSQL transaction advisory lock serializes same-key retries, including before the row exists.
        jdbc.queryForList("SELECT pg_advisory_xact_lock(?)", key.mostSignificantBits xor key.leastSignificantBits)
        val previous = jdbc.queryForList("SELECT id,fingerprint FROM guest_orders WHERE request_key=?", key).firstOrNull()
        if (previous != null) {
            if (previous["fingerprint"] != fingerprint) throw OrderConflict("同一重送識別不可使用不同訂單內容")
            return get(previous["id"] as UUID)
        }
        val ids = request.lines.map { it.productId }.sorted()
        val catalog = jdbc.query("SELECT id,name,unit_price,stock FROM products WHERE id IN (${ids.joinToString(",") { "?" }}) ORDER BY id FOR UPDATE", { rs, _ ->
            CatalogProduct(rs.getLong("id"), rs.getString("name"), rs.getBigDecimal("unit_price"), rs.getInt("stock"))
        }, *ids.toTypedArray())
        val shortages = request.lines.sortedBy { it.productId }.mapNotNull { line ->
            catalog.firstOrNull { it.id == line.productId && it.stock < line.quantity }?.let { StockShortage(it.id, it.name, line.quantity, it.stock) }
        }
        if (shortages.isNotEmpty()) throw StockShortageConflict(shortages)
        val quote = quoteCart(request.lines, catalog)
        val id = UUID.randomUUID()
        jdbc.update("INSERT INTO guest_orders(id,request_key,fingerprint,total,phone_last3) VALUES (?,?,?,?,?)", id, key, fingerprint, quote.total, phoneLast3)
        quote.lines.forEach { line ->
            check(jdbc.update("UPDATE products SET stock=stock-? WHERE id=? AND stock>=?", line.quantity, line.productId, line.quantity) == 1)
            jdbc.update("INSERT INTO guest_order_lines(order_id,product_id,name,unit_price,quantity,subtotal) VALUES (?,?,?,?,?,?)", id, line.productId, line.name, line.unitPrice, line.quantity, line.subtotal)
        }
        return get(id)
    }

    fun get(id: UUID): GuestOrder {
        val lines = jdbc.query("SELECT product_id,name,unit_price,quantity,subtotal FROM guest_order_lines WHERE order_id=? ORDER BY product_id", { rs, _ ->
            QuotedLine(rs.getLong("product_id"), rs.getString("name"), rs.getBigDecimal("unit_price"), rs.getInt("quantity"), rs.getBigDecimal("subtotal"))
        }, id)
        return jdbc.query("SELECT total,status,created_at,order_no FROM guest_orders WHERE id=?", { rs, _ ->
            GuestOrder(id, lines, rs.getBigDecimal("total"), rs.getString("status"), rs.getTimestamp("created_at").toInstant(), rs.getString("order_no"))
        }, id).firstOrNull() ?: throw OrderMissing()
    }
}
