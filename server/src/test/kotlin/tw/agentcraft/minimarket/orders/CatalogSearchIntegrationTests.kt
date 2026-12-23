package tw.agentcraft.minimarket.orders

import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.transaction.support.TransactionTemplate
import tw.agentcraft.minimarket.TestcontainersConfiguration
import tw.agentcraft.minimarket.catalog.domain.CatalogFilter
import tw.agentcraft.minimarket.catalog.domain.CatalogSort
import java.math.BigDecimal
import kotlin.test.*

@Tag("integration")
@Import(TestcontainersConfiguration::class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class CatalogSearchIntegrationTests {
    @org.springframework.boot.test.web.server.LocalServerPort private var port: Int = 0
    @Autowired private lateinit var jdbc: JdbcTemplate
    @Autowired private lateinit var orders: OrderService
    @Autowired private lateinit var transactions: TransactionTemplate

    private fun insert(name: String, price: String, stock: Int, category: String) =
        jdbc.queryForObject("INSERT INTO products(name,unit_price,stock,category) VALUES (?,?,?,?) RETURNING id",
            Long::class.java, name, BigDecimal(price), stock, category)!!

    @Test fun `關鍵字 分類 價格 現貨與排序可組合`() {
        transactions.executeWithoutResult { transaction ->
            val a = insert("檢索 Oolong 甲", "200", 3, "檢索茶")
            val b = insert("檢索 oolong 乙", "500", 0, "檢索茶")
            val c = insert("檢索丙 100%", "200", 1, "檢索咖啡")
            val both = listOf("檢索茶", "檢索咖啡")
            fun ids(filter: CatalogFilter) = orders.search(filter).map { it.id }
            assertEquals(listOf(a, b), ids(CatalogFilter(keyword = "OOLONG")))
            assertEquals(listOf(a, b, c), ids(CatalogFilter(categories = both)))
            assertEquals(listOf(c), ids(CatalogFilter(categories = listOf("檢索咖啡"))))
            assertEquals(listOf(a, b, c), ids(CatalogFilter(categories = both, minPrice = BigDecimal("200"), maxPrice = BigDecimal("500"))))
            assertEquals(listOf(b), ids(CatalogFilter(categories = both, minPrice = BigDecimal("200.01"))))
            assertEquals(listOf(a, c), ids(CatalogFilter(categories = both, inStock = true)))
            assertEquals(listOf(a, c, b), ids(CatalogFilter(categories = both, sort = CatalogSort.PRICE_ASC)))
            assertEquals(listOf(b, a, c), ids(CatalogFilter(categories = both, sort = CatalogSort.PRICE_DESC)))
            assertEquals(listOf(a), ids(CatalogFilter("oolong", both, maxPrice = BigDecimal("300"), inStock = true)))
            // 萬用字元與引號皆視為一般文字
            assertEquals(listOf(c), ids(CatalogFilter(keyword = "100%", categories = both)))
            assertEquals(emptyList(), ids(CatalogFilter(keyword = "_", categories = both)))
            assertEquals(emptyList(), ids(CatalogFilter(keyword = "' OR 1=1 --")))
            assertEquals(emptyList(), ids(CatalogFilter(categories = listOf("不存在的分類"))))
            val summary = orders.categories().filter { it.name in both }
            assertEquals(listOf(CategorySummary("檢索茶", 2), CategorySummary("檢索咖啡", 1)), summary)
            transaction.setRollbackOnly()
        }
    }

    @Test fun `匿名訪客可搜尋與讀取分類且非法參數回 400`() {
        val id = insert("匿名檢索商品", "99.50", 2, "匿名檢索分類")
        try {
            val client = java.net.http.HttpClient.newHttpClient()
            fun get(path: String) = client.send(java.net.http.HttpRequest.newBuilder(java.net.URI("http://127.0.0.1:$port$path"))
                .timeout(java.time.Duration.ofSeconds(10)).GET().build(), java.net.http.HttpResponse.BodyHandlers.ofString())
            fun encode(value: String) = java.net.URLEncoder.encode(value, Charsets.UTF_8)
            val found = get("/api/products?q=${encode("匿名檢索")}&category=${encode("匿名檢索分類")}&inStock=true&sort=price_asc")
            assertEquals(200, found.statusCode())
            assertContains(found.body(), "\"id\":$id")
            val categories = get("/api/categories")
            assertEquals(200, categories.statusCode())
            assertContains(categories.body(), "匿名檢索分類")
            for (query in listOf("sort=unknown", "minPrice=abc", "minPrice=2&maxPrice=1", "q=%00")) {
                assertEquals(400, get("/api/products?$query").statusCode(), query)
            }
        } finally {
            jdbc.update("DELETE FROM products WHERE id=?", id)
        }
    }
}
