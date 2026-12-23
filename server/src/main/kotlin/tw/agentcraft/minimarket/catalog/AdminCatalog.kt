package tw.agentcraft.minimarket.catalog

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.RowMapper
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Isolation
import org.springframework.transaction.annotation.Transactional
import tw.agentcraft.minimarket.cart.domain.CatalogProduct
import tw.agentcraft.minimarket.orders.ProductMissing
import java.math.BigDecimal

/** 規格分組違反單一歸屬或不可巢狀的規則；回 409。 */
class CatalogConflict(message: String) : RuntimeException(message)

// 請求欄位一律可為 null，缺欄位時回明確的中文錯誤，而不是框架預設訊息。
data class NewProduct(val name: String?, val category: String?, val unitPrice: BigDecimal?, val stock: Int?, val illustration: String? = null)
data class ProductChange(val name: String?, val category: String?, val unitPrice: BigDecimal?, val illustration: String? = null)
data class StockChange(val stock: Int?)
data class VariantInput(val skuId: Long?, val label: String?)
data class VariantsChange(val variants: List<VariantInput>?)

data class AdminVariant(val label: String, val position: Int, val product: CatalogProduct)
/** variants 為實際設定的規格（未設定時為空陣列，不補「單一規格」）；variantOf 為此 SKU 所屬的其他商品。 */
data class AdminProduct(val product: CatalogProduct, val variants: List<AdminVariant>, val variantOf: Long?)

/**
 * MINI-S033 店長商品維護。沿用 MINI-S021 的資料模型：每個規格就是一列 products（可售 SKU），
 * product_variants 只記分組、標籤與排序；價格與庫存仍只有 products 一份權威資料。
 */
@Service
class AdminCatalogService(private val jdbc: JdbcTemplate) {
    companion object {
        const val MAX_VARIANTS = 50
        const val MAX_PHOTO_LENGTH = 64 // 與 V4 products.illustration VARCHAR(64) 一致
        private val PHOTO = Regex("/products/[a-z0-9-]+\\.webp")
        private val PRICE_LIMIT = BigDecimal("100000000000000000") // NUMERIC(19,2) 整數部分最多 17 位
    }

    private val rows = RowMapper { rs, _ ->
        CatalogProduct(rs.getLong("id"), rs.getString("name"), rs.getBigDecimal("unit_price"), rs.getInt("stock"), rs.getString("category"), rs.getString("illustration"))
    }
    private data class Link(val productId: Long, val skuId: Long, val label: String, val position: Int)
    private val links = RowMapper { rs, _ -> Link(rs.getLong("product_id"), rs.getLong("sku_id"), rs.getString("label"), rs.getInt("position")) }

    private fun assemble(products: List<CatalogProduct>, all: List<Link>): List<AdminProduct> {
        val byId = products.associateBy { it.id }
        val groups = all.groupBy { it.productId }
        val owner = all.filter { it.productId != it.skuId }.associate { it.skuId to it.productId }
        return products.map { product ->
            val variants = groups[product.id].orEmpty().sortedWith(compareBy({ it.position }, { it.skuId }))
                .map { AdminVariant(it.label, it.position, byId.getValue(it.skuId)) }
            AdminProduct(product, variants, owner[product.id])
        }
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun list(): List<AdminProduct> = assemble(
        jdbc.query("SELECT id,name,unit_price,stock,category,illustration FROM products ORDER BY id", rows),
        jdbc.query("SELECT product_id,sku_id,label,position FROM product_variants", links)
    )

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    fun get(id: Long): AdminProduct {
        require(id > 0) { "商品識別必須大於零" }
        val group = jdbc.query("SELECT product_id,sku_id,label,position FROM product_variants WHERE product_id=? OR sku_id=?", links, id, id)
        val ids = (group.flatMap { listOf(it.productId, it.skuId) } + id).distinct()
        val products = jdbc.query("SELECT id,name,unit_price,stock,category,illustration FROM products WHERE id IN (${ids.joinToString(",") { "?" }})", rows, *ids.toTypedArray())
        if (products.none { it.id == id }) throw ProductMissing()
        return assemble(products, group).single { it.product.id == id }
    }

    private fun text(value: String?, field: String, max: Int): String {
        val trimmed = requireNotNull(value) { "${field}為必填" }.trim()
        require(trimmed.isNotEmpty() && trimmed.length <= max) { "${field}須為 1 至 $max 個字" }
        return trimmed
    }
    private fun price(value: BigDecimal?): BigDecimal {
        requireNotNull(value) { "售價為必填" }
        require(value.signum() >= 0 && value < PRICE_LIMIT) { "售價須為 0 以上的合理金額" }
        require(value.stripTrailingZeros().scale() <= 2) { "售價最多到小數點後兩位" }
        return value
    }
    private fun stock(value: Int?): Int {
        requireNotNull(value) { "庫存為必填" }
        require(value >= 0) { "庫存不得為負數" }
        return value
    }
    // 照片上傳尚未決定；目前只接受站內既有的商品照片路徑，與後台列表顯示規則一致。
    private fun photo(value: String?): String? {
        require(value == null || PHOTO.matches(value)) { "商品照片須為站內路徑 /products/<英數連字號>.webp" }
        require(value == null || value.length <= MAX_PHOTO_LENGTH) { "商品照片路徑最多 $MAX_PHOTO_LENGTH 個字元" }
        return value
    }
    private fun lock(id: Long) {
        require(id > 0) { "商品識別必須大於零" }
        if (jdbc.queryForList("SELECT id FROM products WHERE id=? FOR UPDATE", Long::class.java, id).isEmpty()) throw ProductMissing()
    }

    @Transactional
    fun create(input: NewProduct): AdminProduct {
        val id = jdbc.queryForObject(
            "INSERT INTO products(name,category,unit_price,stock,illustration) VALUES (?,?,?,?,?) RETURNING id", Long::class.java,
            text(input.name, "商品名稱", 160), text(input.category, "分類", 40), price(input.unitPrice), stock(input.stock), photo(input.illustration)
        )!!
        return get(id)
    }

    /** 整筆取代基本資料；不含庫存，避免覆蓋同時間下單扣掉的數量。省略 illustration 視為移除照片。 */
    @Transactional
    fun update(id: Long, input: ProductChange): AdminProduct {
        val name = text(input.name, "商品名稱", 160)
        val category = text(input.category, "分類", 40)
        val unitPrice = price(input.unitPrice)
        val illustration = photo(input.illustration)
        lock(id)
        jdbc.update("UPDATE products SET name=?,category=?,unit_price=?,illustration=? WHERE id=?", name, category, unitPrice, illustration, id)
        return get(id)
    }

    /** 與既有後台 /admin/stock 相同，設定為絕對數量。 */
    @Transactional
    fun stock(id: Long, input: StockChange): AdminProduct {
        val value = stock(input.stock)
        lock(id)
        jdbc.update("UPDATE products SET stock=? WHERE id=?", value, id)
        return get(id)
    }

    /**
     * 整組取代規格：陣列順序即顯示順序，空陣列代表取消分組（前台回到單一規格）。
     * 只連結既有 SKU，不自動建立商品或決定包裝與價格。
     */
    @Transactional
    fun variants(id: Long, input: VariantsChange): AdminProduct {
        require(id > 0) { "商品識別必須大於零" }
        val items = requireNotNull(input.variants) { "variants 為必填，取消分組請傳空陣列" }
        require(items.size <= MAX_VARIANTS) { "規格最多 $MAX_VARIANTS 個" }
        val parsed = items.map { item ->
            val sku = requireNotNull(item.skuId) { "規格 skuId 為必填" }
            require(sku > 0) { "規格 skuId 必須大於零" }
            sku to text(item.label, "規格名稱", 160)
        }
        require(parsed.map { it.first }.toSet().size == parsed.size) { "同一商品的規格 SKU 不得重複" }
        require(parsed.map { it.second }.toSet().size == parsed.size) { "同一商品的規格名稱不得重複" }
        // 依 id 排序鎖住商品與所有 SKU，讓同時編輯不同分組時也能看到彼此的結果，且不會互相死結。
        val ids = (parsed.map { it.first } + id).distinct().sorted()
        val found = jdbc.queryForList("SELECT id FROM products WHERE id IN (${ids.joinToString(",") { "?" }}) ORDER BY id FOR UPDATE", Long::class.java, *ids.toTypedArray())
        if (id !in found) throw ProductMissing()
        val missing = ids - found.toSet()
        require(missing.isEmpty()) { "規格 SKU 不存在：${missing.joinToString("、")}" }
        if (parsed.isNotEmpty()) {
            val owner = jdbc.queryForList("SELECT product_id FROM product_variants WHERE sku_id=? AND product_id<>?", Long::class.java, id, id)
            if (owner.isNotEmpty()) throw CatalogConflict("此商品已是商品 ${owner.first()} 的規格，不可再設定自己的規格")
        }
        for ((sku, _) in parsed.filter { it.first != id }) {
            val taken = jdbc.queryForList("SELECT product_id FROM product_variants WHERE sku_id=? AND product_id NOT IN (?,?)", Long::class.java, sku, id, sku)
            if (taken.isNotEmpty()) throw CatalogConflict("SKU $sku 已是商品 ${taken.first()} 的規格")
            val nested = jdbc.queryForObject("SELECT count(*) FROM product_variants WHERE product_id=?", Int::class.java, sku)!!
            if (nested > 0) throw CatalogConflict("SKU $sku 自己已有規格，不可巢狀")
        }
        jdbc.update("DELETE FROM product_variants WHERE product_id=?", id)
        parsed.forEachIndexed { position, (sku, label) ->
            jdbc.update("INSERT INTO product_variants(product_id,sku_id,label,position) VALUES (?,?,?,?)", id, sku, label, position)
        }
        return get(id)
    }
}
