package tw.agentcraft.minimarket.catalog.domain

import java.math.BigDecimal

enum class CatalogSort(val value: String) { PRICE_ASC("price_asc"), PRICE_DESC("price_desc") }

/** 商品列表的搜尋、篩選與排序條件；各條件之間取交集，多個分類之間取聯集。 */
data class CatalogFilter(
    val keyword: String? = null,
    val categories: List<String> = emptyList(),
    val minPrice: BigDecimal? = null,
    val maxPrice: BigDecimal? = null,
    val inStock: Boolean = false,
    val sort: CatalogSort? = null
) {
    companion object {
        /** 與 products.name 欄位長度一致。 */
        const val MAX_KEYWORD = 160
        /** 與 NUMERIC(19,2) 欄位上限一致。 */
        private val MAX_PRICE = BigDecimal("99999999999999999.99")

        /** 正規化並驗證外部輸入；空白的關鍵字、分類與排序視為未指定。 */
        fun of(keyword: String?, categories: List<String>?, minPrice: BigDecimal?, maxPrice: BigDecimal?, inStock: Boolean, sort: String?): CatalogFilter {
            val text = keyword?.trim()?.takeIf { it.isNotEmpty() }
            val names = categories.orEmpty().map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            require(text == null || text.length <= MAX_KEYWORD) { "搜尋關鍵字最多 $MAX_KEYWORD 字" }
            require((names + listOfNotNull(text)).none { value -> value.any { it.isISOControl() } }) { "搜尋條件不得包含控制字元" }
            listOfNotNull(minPrice, maxPrice).forEach {
                require(it.signum() >= 0 && it <= MAX_PRICE && it.stripTrailingZeros().scale() <= 2) { "價格須為 0 以上且最多兩位小數" }
            }
            require(minPrice == null || maxPrice == null || minPrice <= maxPrice) { "最低價格不得高於最高價格" }
            val order = sort?.takeIf { it.isNotBlank() }?.let { value ->
                requireNotNull(CatalogSort.entries.firstOrNull { it.value == value }) { "不支援的排序方式" }
            }
            return CatalogFilter(text, names, minPrice, maxPrice, inStock, order)
        }
    }
}
