package tw.agentcraft.minimarket.orders

import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.transaction.support.TransactionTemplate
import tw.agentcraft.minimarket.TestcontainersConfiguration
import tw.agentcraft.minimarket.cart.domain.CartLine
import java.math.BigDecimal
import java.util.UUID
import kotlin.test.*

@Tag("integration")
@Import(TestcontainersConfiguration::class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ProductVariantIntegrationTests {
    @org.springframework.boot.test.web.server.LocalServerPort private var port: Int = 0
    @Autowired private lateinit var jdbc: JdbcTemplate
    @Autowired private lateinit var orders: OrderService
    @Autowired private lateinit var transactions: TransactionTemplate

    @Test fun `多規格排序 售完 價格與庫存及失敗下單回滾`() {
        transactions.executeWithoutResult { transaction ->
            val ids = (1..3).map { i ->
                jdbc.queryForObject("INSERT INTO products(name,unit_price,stock) VALUES (?,?,?) RETURNING id", Long::class.java,
                    "測試規格 $i", BigDecimal(i * 100), if (i == 3) 0 else 3)!!
            }
            jdbc.update("INSERT INTO product_variants(product_id,sku_id,label,position) VALUES (?,?,?,?),(?,?,?,?)",
                ids[0], ids[1], "測試大包裝", 1, ids[0], ids[2], "測試售完包裝", 0)
            val detail = orders.product(ids[0])
            assertEquals(listOf(ids[2], ids[1]), detail.variants.map { it.product.id })
            assertEquals(listOf(0, 3), detail.variants.map { it.product.stock })
            assertEquals(BigDecimal("200.00"), detail.variants[1].product.unitPrice)
            val request = CartRequest(listOf(CartLine(ids[1], 2)))
            assertEquals(BigDecimal("400.00"), orders.quote(request).total)
            val key = UUID.randomUUID()
            val created = orders.create(key, request)
            assertEquals(created.id, orders.create(key, request).id)
            assertEquals(1, orders.product(ids[0]).variants[1].product.stock)
            assertEquals(3, orders.product(ids[0]).product.stock)
            assertEquals(ids[1], orders.get(created.id).lines.single().productId)
            assertFailsWith<OrderConflict> { orders.create(UUID.randomUUID(), request) }
            assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM guest_order_lines WHERE product_id=?", Int::class.java, ids[1]))
            assertEquals(1, jdbc.queryForObject("SELECT stock FROM products WHERE id=?", Int::class.java, ids[1]))
            transaction.setRollbackOnly()
        }
    }

    @Test fun `既有商品單一規格及不存在商品`() {
        transactions.executeWithoutResult { transaction ->
            val id = jdbc.queryForObject("INSERT INTO products(name,unit_price,stock) VALUES ('測試單一商品',19.90,2) RETURNING id", Long::class.java)!!
            val detail = orders.product(id)
            assertEquals(listOf(ProductVariant("單一規格", detail.product)), detail.variants)
            assertFailsWith<IllegalArgumentException> { orders.product(0) }
            assertFailsWith<ProductMissing> { orders.product(Long.MAX_VALUE) }
            transaction.setRollbackOnly()
        }
    }
    @Test fun `匿名讀取詳情允許但未知與非法識別回應正確`() {
        val client = java.net.http.HttpClient.newHttpClient()
        fun get(id: String) = client.send(java.net.http.HttpRequest.newBuilder(java.net.URI("http://127.0.0.1:$port/api/products/$id"))
            .timeout(java.time.Duration.ofSeconds(10)).GET().build(), java.net.http.HttpResponse.BodyHandlers.ofString())
        assertEquals(404, get(Long.MAX_VALUE.toString()).statusCode())
        for (id in listOf("0", "-1", "abc", "9223372036854775808")) assertEquals(400, get(id).statusCode())
    }

    @Test fun `同規格多人搶最後一件只成功一次且其他規格不扣庫存`() {
        val id = jdbc.queryForObject("INSERT INTO products(name,unit_price,stock) VALUES ('測試搶購商品',100,5) RETURNING id", Long::class.java)!!
        val sku = jdbc.queryForObject("INSERT INTO products(name,unit_price,stock) VALUES ('測試搶購規格',200,1) RETURNING id", Long::class.java)!!
        val keys = listOf(UUID.randomUUID(), UUID.randomUUID())
        val pool = java.util.concurrent.Executors.newFixedThreadPool(2)
        try {
            jdbc.update("INSERT INTO product_variants(product_id,sku_id,label) VALUES (?,?,'測試限量規格')", id, sku)
            val ready = java.util.concurrent.CountDownLatch(2)
            val start = java.util.concurrent.CountDownLatch(1)
            val futures = keys.map { key -> pool.submit(java.util.concurrent.Callable {
                ready.countDown()
                check(start.await(10, java.util.concurrent.TimeUnit.SECONDS))
                try { orders.create(key, CartRequest(listOf(CartLine(sku, 1)))); true } catch (_: OrderConflict) { false }
            }) }
            check(ready.await(10, java.util.concurrent.TimeUnit.SECONDS))
            start.countDown()
            assertEquals(1, futures.count { it.get(20, java.util.concurrent.TimeUnit.SECONDS) })
            assertEquals(0, orders.product(id).variants.single().product.stock)
            assertEquals(5, orders.product(id).product.stock)
            assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM guest_order_lines WHERE product_id=?", Int::class.java, sku))
        } finally {
            pool.shutdownNow()
            pool.awaitTermination(10, java.util.concurrent.TimeUnit.SECONDS)
            jdbc.update("DELETE FROM guest_order_lines WHERE product_id=?", sku)
            keys.forEach { jdbc.update("DELETE FROM guest_orders WHERE request_key=?", it) }
            jdbc.update("DELETE FROM products WHERE id IN (?,?)", id, sku)
        }
    }

}
