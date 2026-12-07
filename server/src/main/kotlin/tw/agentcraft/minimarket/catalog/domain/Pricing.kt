package tw.agentcraft.minimarket.catalog.domain

import java.math.BigDecimal

fun lineTotal(unitPrice: BigDecimal, quantity: Int): BigDecimal {
    require(unitPrice.signum() >= 0) { "單價不得為負數" }
    require(quantity > 0) { "數量必須大於零" }
    return unitPrice.multiply(BigDecimal.valueOf(quantity.toLong()))
}
