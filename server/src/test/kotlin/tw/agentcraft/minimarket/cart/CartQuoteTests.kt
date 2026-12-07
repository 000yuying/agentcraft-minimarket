package tw.agentcraft.minimarket.cart

import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import tw.agentcraft.minimarket.cart.domain.CatalogProduct
import tw.agentcraft.minimarket.cart.domain.CartLine
import tw.agentcraft.minimarket.cart.domain.quoteCart

class CartQuoteTests {
    private val tea = CatalogProduct(1, "示範紅茶", BigDecimal("19.90"), 10)
    private val bread = CatalogProduct(2, "示範麵包", BigDecimal("35.50"), 5)

    @Test fun `以後端商品目錄報價且不改變庫存`() {
        val catalog = listOf(tea, bread)
        val result = quoteCart(listOf(CartLine(1, 3), CartLine(2, 2)), catalog)
        assertEquals(BigDecimal("130.70"), result.total)
        assertEquals(BigDecimal("59.70"), result.lines[0].subtotal)
        assertEquals(BigDecimal("19.90"), result.lines[0].unitPrice)
        assertEquals(10, catalog[0].stock)
        assertEquals(5, catalog[1].stock)
    }
    @Test fun `拒絕空購物車未知商品及零識別`() {
        assertFailsWith<IllegalArgumentException> { quoteCart(emptyList(), listOf(tea)) }
        assertFailsWith<IllegalArgumentException> { quoteCart(listOf(CartLine(3, 1)), listOf(tea)) }
        assertFailsWith<IllegalArgumentException> { quoteCart(listOf(CartLine(0, 1)), listOf(tea)) }
    }
    @Test fun `拒絕重複購物車商品及重複目錄`() {
        assertFailsWith<IllegalArgumentException> { quoteCart(listOf(CartLine(1, 1), CartLine(1, 2)), listOf(tea)) }
        assertFailsWith<IllegalArgumentException> { quoteCart(listOf(CartLine(1, 1)), listOf(tea, tea)) }
    }
    @Test fun `拒絕非正數量與超過庫存`() {
        for (quantity in listOf(0, -1, 11, Int.MAX_VALUE)) {
            assertFailsWith<IllegalArgumentException> { quoteCart(listOf(CartLine(1, quantity)), listOf(tea)) }
        }
    }
    @Test fun `允許剛好足額庫存與零元商品`() {
        val free = tea.copy(unitPrice = BigDecimal.ZERO, stock = 1)
        assertEquals(BigDecimal.ZERO, quoteCart(listOf(CartLine(1, 1)), listOf(free)).total)
        assertEquals(BigDecimal("199.00"), quoteCart(listOf(CartLine(1, 10)), listOf(tea)).total)
    }
    @Test fun `拒絕損壞的商品價格庫存與名稱`() {
        for (product in listOf(tea.copy(unitPrice = BigDecimal("-0.01")), tea.copy(stock = -1), tea.copy(name = " "))) {
            assertFailsWith<IllegalArgumentException> { quoteCart(listOf(CartLine(1, 1)), listOf(product)) }
        }
    }
    @Test fun `報價使用當次目錄價格且不沿用舊報價`() {
        val lines = listOf(CartLine(1, 1))
        val original = quoteCart(lines, listOf(tea))
        val changed = quoteCart(lines, listOf(tea.copy(unitPrice = BigDecimal("20.00"))))
        assertEquals(BigDecimal("19.90"), original.total)
        assertEquals(BigDecimal("20.00"), changed.total)
    }
    @Test fun `超過報價品項上限即拒絕`() {
        assertFailsWith<IllegalArgumentException> { quoteCart((1L..101L).map { CartLine(it, 1) }, emptyList()) }
    }
}
