package tw.agentcraft.minimarket

import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Qualifier
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.web.bind.annotation.ResponseBody
import org.springframework.web.method.HandlerMethod
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping
import tools.jackson.databind.json.JsonMapper
import tw.agentcraft.minimarket.orders.OrderService
import java.nio.file.Path
import java.util.Locale
import kotlin.test.assertTrue

// 不指定控制器清單，讓 MVC 切片自動掃描所有控制器；不載入資料庫或啟動 HTTP。
@org.springframework.context.annotation.Import(tw.agentcraft.minimarket.demo.DemoSettings::class)
@WebMvcTest
class OpenApiContractTests {
    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private lateinit var mappings: RequestMappingHandlerMapping

    @Autowired private lateinit var mvc: org.springframework.test.web.servlet.MockMvc

    @MockitoBean private lateinit var orders: OrderService
    @MockitoBean private lateinit var lookups: tw.agentcraft.minimarket.orders.OrderLookupService
    @MockitoBean private lateinit var jdbc: JdbcTemplate
    @MockitoBean private lateinit var adminOrders: tw.agentcraft.minimarket.admin.orders.AdminOrderService
    @MockitoBean private lateinit var adminCatalog: tw.agentcraft.minimarket.catalog.AdminCatalogService

    private val operations = setOf("get", "put", "post", "delete", "patch", "head", "options", "trace")

    // 統一路徑變數名稱，包含 MVC 的正規表示式限制；名稱不同不代表不同路由。
    private fun normalize(path: String) = path.replace(Regex("\\{[^{}]*(?:\\{[^{}]*}[^{}]*)*}"), "{parameter}")
    private fun route(path: String, method: String) = "${method.uppercase(Locale.ROOT)} ${normalize(path)}"
    private fun responseBody(handler: HandlerMethod) =
        handler.hasMethodAnnotation(ResponseBody::class.java) ||
            org.springframework.core.annotation.AnnotatedElementUtils.hasAnnotation(handler.beanType, ResponseBody::class.java)

    @Test
    fun `OpenAPI 與 MVC JSON API 路由雙向一致`() {
        // 合併時 Git 可能留下兩份同名定義且不報衝突；一般解析只取最後一份，因此明確拒絕重複鍵。
        val strict = JsonMapper.builder(tools.jackson.core.json.JsonFactory.builder().enable(tools.jackson.core.StreamReadFeature.STRICT_DUPLICATE_DETECTION).build()).build()
        val spec = strict.readTree(Path.of("../postman/specs/minimarket.json").toFile())
        assertTrue(spec.path("openapi").asString().startsWith("3.1."), "規格必須使用 OpenAPI 3.1")
        val paths = spec.path("paths")
        assertTrue(paths.isObject, "paths 必須為物件")
        val documented = paths.properties().flatMap { (path, item) ->
            item.properties().filter { it.key in operations }.map { route(path, it.key) }
        }.toSet()

        // @RestController 具有組合式 @ResponseBody；一般控制器也檢查方法或類別的 @ResponseBody。
        // 排除明確產生 text/html 的網頁與沒有 @ResponseBody 的表單重新導向，
        // 因此 AdminController 的 /login、/admin、/admin/stock 不列入 JSON API。
        // /error 為 Spring 內建錯誤路由；Actuator 使用獨立 mapping，不屬於此 MVC mapping。
        // 不以路徑前綴或手寫 API 清單篩選，避免漏掉其他模組新增的 JSON API。
        val implemented = mappings.handlerMethods.flatMap { (mapping, handler) ->
            val mediaTypes = mapping.producesCondition.producibleMediaTypes
            // 同時宣告 HTML 與 JSON 的路由仍須納入，僅排除純 HTML。
            val html = mediaTypes.isNotEmpty() && mediaTypes.all {
                it.type == MediaType.TEXT_HTML.type && it.subtype == MediaType.TEXT_HTML.subtype
            }
            if (!responseBody(handler) || html) emptyList() else {
                val methods = mapping.methodsCondition.methods.map { it.name }.ifEmpty { operations.map { it.uppercase(Locale.ROOT) } }
                mapping.patternValues.filter { it != "/error" }.flatMap { path -> methods.map { route(path, it) } }
            }
        }.toSet()
        assertTrue(implemented.isNotEmpty(), "MVC 必須註冊 JSON API")
        val missingSpec = implemented - documented
        val missingImplementation = documented - implemented
        assertTrue(missingSpec.isEmpty() && missingImplementation.isEmpty(),
            "實作有、規格無：${missingSpec.sorted()}\n規格有、實作無：${missingImplementation.sorted()}")
    }

    @Test
    @org.springframework.security.test.context.support.WithMockUser
    fun `商品及建立查詢訂單 JSON 包含新增契約欄位`() {
        val mapper = JsonMapper.builder().build()
        val product = tw.agentcraft.minimarket.cart.domain.CatalogProduct(60001, "烏龍茶包", java.math.BigDecimal("120"), 10, "茶葉", "/products/oolong.webp")
        org.mockito.Mockito.`when`(orders.products()).thenReturn(listOf(product))
        val catalog = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/products")).andReturn().response
        kotlin.test.assertEquals(200, catalog.status)
        val item = mapper.readTree(catalog.contentAsString).get(0)
        kotlin.test.assertEquals("茶葉", item.path("category").asString())
        kotlin.test.assertEquals("/products/oolong.webp", item.path("illustration").asString())

        val id = java.util.UUID.randomUUID()
        val key = java.util.UUID.randomUUID()
        val time = java.time.Instant.parse("2026-12-07T01:02:03Z")
        val request = tw.agentcraft.minimarket.orders.CartRequest(listOf(tw.agentcraft.minimarket.cart.domain.CartLine(60001, 1)))
        val order = tw.agentcraft.minimarket.orders.GuestOrder(id, listOf(tw.agentcraft.minimarket.cart.domain.QuotedLine(60001, "烏龍茶包", java.math.BigDecimal("120"), 1, java.math.BigDecimal("120"))), java.math.BigDecimal("120"), "NEW", time, "MM-20261207-001")
        org.mockito.Mockito.`when`(orders.create(key, request)).thenReturn(order)
        org.mockito.Mockito.`when`(orders.get(id)).thenReturn(order)
        val created = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post("/api/orders")
            .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf())
            .header("Idempotency-Key", key).contentType(MediaType.APPLICATION_JSON)
            .content("""{"lines":[{"productId":60001,"quantity":1}]}""")).andReturn().response
        kotlin.test.assertEquals(201, created.status)
        val found = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/orders/$id")).andReturn().response
        kotlin.test.assertEquals(200, found.status)
        for (body in listOf(created.contentAsString, found.contentAsString)) {
            val json = mapper.readTree(body)
            kotlin.test.assertEquals("NEW", json.path("status").asString())
            kotlin.test.assertEquals("MM-20261207-001", json.path("orderNumber").asString())
            kotlin.test.assertEquals(time, java.time.Instant.parse(json.path("createdAt").asString()))
        }
    }

    @Test
    @org.springframework.security.test.context.support.WithMockUser
    fun `商品詳情正常 缺貨 未知及非法識別碼`() {
        val product = tw.agentcraft.minimarket.cart.domain.CatalogProduct(60001, "合成測試商品", java.math.BigDecimal("120.00"), 0)
        val detail = tw.agentcraft.minimarket.orders.ProductDetail(product, listOf(tw.agentcraft.minimarket.orders.ProductVariant("測試規格", product)))
        org.mockito.Mockito.`when`(orders.product(60001)).thenReturn(detail)
        org.mockito.Mockito.`when`(orders.product(60002)).thenThrow(tw.agentcraft.minimarket.orders.ProductMissing())
        org.mockito.Mockito.`when`(orders.product(0)).thenThrow(IllegalArgumentException("商品識別必須大於零"))
        val response = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/products/60001")).andReturn().response
        kotlin.test.assertEquals(200, response.status)
        val json = JsonMapper.builder().build().readTree(response.contentAsString)
        kotlin.test.assertEquals(60001L, json.path("product").path("id").asLong())
        kotlin.test.assertEquals("測試規格", json.path("variants").get(0).path("label").asString())
        kotlin.test.assertEquals(0, json.path("variants").get(0).path("product").path("stock").asInt())
        kotlin.test.assertEquals(404, mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/products/60002")).andReturn().response.status)
        for (id in listOf("0", "abc", "9223372036854775808")) {
            kotlin.test.assertEquals(400, mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/products/$id")).andReturn().response.status)
        }
    }

    @Test
    @org.springframework.security.test.context.support.WithMockUser
    fun `商品搜尋參數綁定與分類摘要`() {
        val mapper = JsonMapper.builder().build()
        val product = tw.agentcraft.minimarket.cart.domain.CatalogProduct(60001, "合成測試商品", java.math.BigDecimal("120"), 1, "茶葉")
        val filter = tw.agentcraft.minimarket.catalog.domain.CatalogFilter("烏龍", listOf("茶葉", "咖啡"),
            java.math.BigDecimal("100"), java.math.BigDecimal("500"), true, tw.agentcraft.minimarket.catalog.domain.CatalogSort.PRICE_DESC)
        org.mockito.Mockito.`when`(orders.search(filter)).thenReturn(listOf(product))
        org.mockito.Mockito.`when`(orders.categories()).thenReturn(listOf(tw.agentcraft.minimarket.orders.CategorySummary("茶葉", 4)))
        val found = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/products")
            .param("q", " 烏龍 ").param("category", "茶葉", "咖啡").param("minPrice", "100").param("maxPrice", "500")
            .param("inStock", "true").param("sort", "price_desc")).andReturn().response
        kotlin.test.assertEquals(200, found.status)
        kotlin.test.assertEquals(60001L, mapper.readTree(found.contentAsString).get(0).path("id").asLong())
        val categories = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/categories")).andReturn().response
        kotlin.test.assertEquals(200, categories.status)
        val category = mapper.readTree(categories.contentAsString).get(0)
        kotlin.test.assertEquals("茶葉", category.path("name").asString())
        kotlin.test.assertEquals(4, category.path("count").asInt())
    }

    @Test
    @org.springframework.security.test.context.support.WithMockUser
    fun `商品搜尋非法參數回 400`() {
        val invalid = listOf(
            "minPrice" to "abc", "minPrice" to "-1", "maxPrice" to "1.001", "maxPrice" to "1e30",
            "inStock" to "maybe", "sort" to "recommended", "sort" to "new",
            "q" to "茶".repeat(161), "q" to "茶\u0000葉", "category" to "茶\u0000葉"
        )
        for ((name, value) in invalid) {
            val status = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/products").param(name, value)).andReturn().response.status
            kotlin.test.assertEquals(400, status, "$name=$value")
        }
        kotlin.test.assertEquals(400, mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/products")
            .param("minPrice", "500").param("maxPrice", "200")).andReturn().response.status)
        org.mockito.Mockito.verify(orders, org.mockito.Mockito.never()).products()
    }
}
