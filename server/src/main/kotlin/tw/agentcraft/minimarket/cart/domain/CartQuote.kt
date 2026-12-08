package tw.agentcraft.minimarket.cart.domain

import java.math.BigDecimal
import tw.agentcraft.minimarket.catalog.domain.lineTotal

/** 純領域資料；尚未公開為 HTTP 契約，價格與庫存由後端目錄提供。 */
data class CartLine(val productId: Long, val quantity: Int)
data class CatalogProduct(val id: Long, val name: String, val unitPrice: BigDecimal, val stock: Int, val category: String = "其他", val illustration: String? = null)
data class QuotedLine(val productId: Long, val name: String, val unitPrice: BigDecimal, val quantity: Int, val subtotal: BigDecimal)
data class CartQuote(val lines: List<QuotedLine>, val total: BigDecimal)

/** 報價不扣庫存；提交訂單時仍須於交易內重新驗證價格與庫存。 */
fun quoteCart(lines: List<CartLine>, catalog: List<CatalogProduct>): CartQuote {
    require(lines.isNotEmpty()) { "購物車不得為空" }
    require(lines.size <= 100) { "單次最多報價 100 種商品" }
    require(lines.map { it.productId }.toSet().size == lines.size) { "商品識別不得重複" }
    require(catalog.map { it.id }.toSet().size == catalog.size) { "目錄商品識別不得重複" }
    val products = catalog.associateBy { it.id }
    val quoted = lines.map { line ->
        require(line.productId > 0) { "商品識別必須大於零" }
        require(line.quantity > 0) { "數量必須大於零" }
        val product = requireNotNull(products[line.productId]) { "商品不存在" }
        require(product.name.isNotBlank()) { "商品名稱不得空白" }
        require(product.stock >= 0) { "目錄庫存不得為負數" }
        require(line.quantity <= product.stock) { "商品庫存不足" }
        QuotedLine(product.id, product.name, product.unitPrice, line.quantity, lineTotal(product.unitPrice, line.quantity))
    }
    return CartQuote(quoted.toList(), quoted.fold(BigDecimal.ZERO) { sum, line -> sum.add(line.subtotal) })
}
