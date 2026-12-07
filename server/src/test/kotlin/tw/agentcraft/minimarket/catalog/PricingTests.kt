package tw.agentcraft.minimarket.catalog

import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import tw.agentcraft.minimarket.catalog.domain.lineTotal

class PricingTests {
    @Test fun `價格計算保留十進位精度`() {
        assertEquals(BigDecimal("59.70"), lineTotal(BigDecimal("19.90"), 3))
    }
    @Test fun `允許零元商品`() {
        assertEquals(BigDecimal.ZERO, lineTotal(BigDecimal.ZERO, 1))
    }
    @Test fun `拒絕負價格與非正數量`() {
        assertFailsWith<IllegalArgumentException> { lineTotal(BigDecimal("-1"), 1) }
        assertFailsWith<IllegalArgumentException> { lineTotal(BigDecimal.ONE, 0) }
        assertFailsWith<IllegalArgumentException> { lineTotal(BigDecimal.ONE, -1) }
    }
}
