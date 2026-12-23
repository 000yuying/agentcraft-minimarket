package tw.agentcraft.minimarket.catalog

import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.mock.web.MockHttpServletResponse
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import tw.agentcraft.minimarket.TestcontainersConfiguration
import tw.agentcraft.minimarket.admin.Accounts
import tw.agentcraft.minimarket.orders.OrderService
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import kotlin.test.*

@Tag("integration")
@Import(TestcontainersConfiguration::class)
@AutoConfigureMockMvc
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AdminCatalogIntegrationTests {
    @LocalServerPort private var port: Int = 0
    @Autowired private lateinit var mvc: MockMvc
    @Autowired private lateinit var jdbc: JdbcTemplate
    @Autowired private lateinit var accounts: Accounts
    @Autowired private lateinit var orders: OrderService
    private val mapper = JsonMapper.builder().build()
    private val manager = user("s033-manager").roles("MANAGER")
    private val staff = user("s033-staff").roles("STAFF")
    private val prefix = "S033 測試"

    @AfterEach fun cleanup() {
        jdbc.update("DELETE FROM products WHERE name LIKE ?", "$prefix%")
        jdbc.update("DELETE FROM store_accounts WHERE username IN ('s033-manager','s033-staff')")
    }

    private fun send(request: MockHttpServletRequestBuilder, body: String? = null): MockHttpServletResponse {
        if (body != null) request.contentType(MediaType.APPLICATION_JSON).content(body)
        return mvc.perform(request).andReturn().response
    }
    private fun json(response: MockHttpServletResponse): JsonNode = mapper.readTree(response.contentAsString)
    private fun JsonNode.items(): List<JsonNode> = (0 until size()).map { get(it) }
    private fun create(name: String, price: String = "100", stock: Int = 5): Long {
        val response = send(post("/api/admin/products").with(manager).with(csrf()),
            """{"name":"$prefix$name","category":"茶葉","unitPrice":$price,"stock":$stock}""")
        assertEquals(201, response.status, response.contentAsString)
        return json(response).path("product").path("id").asLong()
    }

    @Test fun `未登入回 401 店員回 403 店長可讀寫 缺 CSRF 回 403`() {
        val anonymous = send(get("/api/admin/products"))
        assertEquals(401, anonymous.status)
        assertNull(anonymous.getHeader("Location"), "API 不應導向登入頁")
        assertEquals("請先登入店家後台", json(anonymous).path("error").asString())
        assertEquals(401, send(get("/api/admin/products/1")).status)
        assertEquals(401, send(post("/api/admin/products").with(csrf()), """{"name":"${prefix}匿名","category":"茶葉","unitPrice":1,"stock":1}""").status)

        assertEquals(403, send(get("/api/admin/products").with(staff)).status)
        val staffWrite = send(post("/api/admin/products").with(staff).with(csrf()), """{"name":"${prefix}店員","category":"茶葉","unitPrice":1,"stock":1}""")
        assertEquals(403, staffWrite.status)
        assertTrue(json(staffWrite).path("error").asString().isNotBlank())
        val id = create("權限")
        for (request in listOf(put("/api/admin/products/$id/stock").with(staff).with(csrf()), put("/api/admin/products/$id/variants").with(staff).with(csrf()))) {
            assertEquals(403, send(request, """{"stock":1}""").status)
        }
        assertEquals(403, send(post("/api/admin/products").with(manager), """{"name":"${prefix}無 CSRF","category":"茶葉","unitPrice":1,"stock":1}""").status)
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM products WHERE name IN (?,?,?)", Int::class.java, "${prefix}匿名", "${prefix}店員", "${prefix}無 CSRF"))
        assertEquals(200, send(get("/api/admin/products").with(manager)).status)
        // 既有商品列表行為不變（網頁後台導向登入在實際登入測試以真實 HTTP 驗證）
        assertEquals(200, send(get("/api/products")).status)
    }

    @Test fun `新增 更新 設定庫存 與欄位驗證`() {
        val created = send(post("/api/admin/products").with(manager).with(csrf()),
            """{"name":"  ${prefix}烏龍  ","category":" 茶葉 ","unitPrice":280.50,"stock":12,"illustration":"/products/oolong.webp"}""")
        assertEquals(201, created.status)
        val product = json(created).path("product")
        val id = product.path("id").asLong()
        assertEquals("${prefix}烏龍", product.path("name").asString())
        assertEquals("茶葉", product.path("category").asString())
        assertEquals(0, product.path("unitPrice").decimalValue().compareTo(java.math.BigDecimal("280.50")))
        assertEquals(12, product.path("stock").asInt())
        assertTrue(json(created).path("variants").isEmpty)
        assertTrue(json(created).path("variantOf").isNull)
        assertTrue(orders.products().any { it.id == id }, "新增後出現在既有商品列表")

        val updated = send(put("/api/admin/products/$id").with(manager).with(csrf()), """{"name":"${prefix}烏龍禮盒","category":"禮盒","unitPrice":300}""")
        assertEquals(200, updated.status)
        assertEquals("${prefix}烏龍禮盒", json(updated).path("product").path("name").asString())
        assertTrue(json(updated).path("product").path("illustration").isNull, "省略照片視為移除")
        assertEquals(12, json(updated).path("product").path("stock").asInt(), "基本資料更新不動庫存")

        val stocked = send(put("/api/admin/products/$id/stock").with(manager).with(csrf()), """{"stock":0}""")
        assertEquals(200, stocked.status)
        assertEquals(0, json(stocked).path("product").path("stock").asInt())
        assertEquals(id, json(send(get("/api/admin/products/$id").with(manager))).path("product").path("id").asLong())

        val invalid = listOf(
            """{"category":"茶葉","unitPrice":1,"stock":1}""",
            """{"name":"   ","category":"茶葉","unitPrice":1,"stock":1}""",
            """{"name":"${prefix}${"長".repeat(160)}","category":"茶葉","unitPrice":1,"stock":1}""",
            """{"name":"${prefix}負價","category":"茶葉","unitPrice":-1,"stock":1}""",
            """{"name":"${prefix}三位小數","category":"茶葉","unitPrice":1.005,"stock":1}""",
            """{"name":"${prefix}負庫存","category":"茶葉","unitPrice":1,"stock":-1}""",
            """{"name":"${prefix}小數庫存","category":"茶葉","unitPrice":1,"stock":1.5}""",
            """{"name":"${prefix}外部圖","category":"茶葉","unitPrice":1,"stock":1,"illustration":"https://example.com/a.webp"}""",
            """{"name":"${prefix}未知欄位","category":"茶葉","unitPrice":1,"stock":1,"draft":true}""",
            """不是 JSON"""
        )
        for (body in invalid) {
            val response = send(post("/api/admin/products").with(manager).with(csrf()), body)
            assertEquals(400, response.status, body)
            assertTrue(json(response).path("error").asString().isNotBlank(), body)
        }
        assertEquals(400, send(put("/api/admin/products/$id").with(manager).with(csrf()), """{"name":"${prefix}x","category":"茶葉","unitPrice":1,"stock":3}""").status, "更新基本資料不接受庫存")
        assertEquals(400, send(put("/api/admin/products/$id/stock").with(manager).with(csrf()), """{}""").status)
        assertEquals(404, send(get("/api/admin/products/${Long.MAX_VALUE}").with(manager)).status)
        assertEquals(404, send(put("/api/admin/products/${Long.MAX_VALUE}/stock").with(manager).with(csrf()), """{"stock":1}""").status)
        assertEquals(404, send(put("/api/admin/products/${Long.MAX_VALUE}").with(manager).with(csrf()), """{"name":"${prefix}x","category":"茶葉","unitPrice":1}""").status)
        for (bad in listOf("0", "-1", "abc", "9223372036854775808")) assertEquals(400, send(get("/api/admin/products/$bad").with(manager)).status, bad)
    }

    private fun photoPath(length: Int) = ("/products/" + "a".repeat(length - "/products/.webp".length) + ".webp").also { assertEquals(length, it.length) }

    @Test fun `新增商品的照片路徑 64 字元可存 65 字元回 400`() {
        val longest = photoPath(64)
        val tooLong = photoPath(65)
        fun createWith(name: String, photo: String) = send(post("/api/admin/products").with(manager).with(csrf()),
            """{"name":"$prefix$name","category":"茶葉","unitPrice":1,"stock":1,"illustration":"$photo"}""")
        val created = createWith("照片上限", longest)
        assertEquals(201, created.status, created.contentAsString)
        assertEquals(longest, json(created).path("product").path("illustration").asString())
        val rejected = createWith("照片過長", tooLong)
        assertEquals(400, rejected.status)
        assertTrue(json(rejected).path("error").asString().contains("64"), rejected.contentAsString)
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM products WHERE name=?", Int::class.java, "${prefix}照片過長"))
    }

    @Test fun `更新商品的照片路徑 64 字元可存 65 字元回 400 且不改資料`() {
        val longest = photoPath(64)
        val tooLong = photoPath(65)
        val id = create("照片更新")
        fun update(photo: String) = send(put("/api/admin/products/$id").with(manager).with(csrf()),
            """{"name":"${prefix}照片更新","category":"茶葉","unitPrice":1,"illustration":"$photo"}""")
        val updated = update(longest)
        assertEquals(200, updated.status, updated.contentAsString)
        val refused = update(tooLong)
        assertEquals(400, refused.status)
        assertTrue(json(refused).path("error").asString().contains("64"), refused.contentAsString)
        assertEquals(longest, jdbc.queryForObject("SELECT illustration FROM products WHERE id=?", String::class.java, id))
    }

    @Test fun `規格整組設定 排序 取消 與前台詳情一致`() {
        val parent = create("阿里山", "280", 12)
        val jar = create("阿里山 150g", "520", 3)
        val box = create("阿里山 300g", "980", 0)
        val body = """{"variants":[{"skuId":$parent,"label":"75g 隨手包"},{"skuId":$jar,"label":" 150g 罐裝 "},{"skuId":$box,"label":"300g 禮盒"}]}"""
        val response = send(put("/api/admin/products/$parent/variants").with(manager).with(csrf()), body)
        assertEquals(200, response.status, response.contentAsString)
        val variants = json(response).path("variants")
        assertEquals(listOf("75g 隨手包", "150g 罐裝", "300g 禮盒"), variants.items().map<JsonNode, String> { it.path("label").asString() })
        assertEquals(listOf(0, 1, 2), variants.items().map<JsonNode, Int> { it.path("position").asInt() })
        assertEquals(listOf(12, 3, 0), variants.items().map<JsonNode, Int> { it.path("product").path("stock").asInt() })

        // 前台詳情讀到同一份分組；SKU 的 variantOf 指向商品
        assertEquals(listOf(parent, jar, box), orders.product(parent).variants.map { it.product.id })
        assertEquals(parent, json(send(get("/api/admin/products/$jar").with(manager))).path("variantOf").asLong())
        val listed = json(send(get("/api/admin/products").with(manager))).items().first { it.path("product").path("id").asLong() == parent }
        assertEquals(3, listed.path("variants").size())

        // 重新排序並移除一個規格
        val reordered = send(put("/api/admin/products/$parent/variants").with(manager).with(csrf()), """{"variants":[{"skuId":$box,"label":"300g 禮盒"},{"skuId":$parent,"label":"75g 隨手包"}]}""")
        assertEquals(listOf(box, parent), json(reordered).path("variants").items().map<JsonNode, Long> { it.path("product").path("id").asLong() })
        assertTrue(json(send(get("/api/admin/products/$jar").with(manager))).path("variantOf").isNull)

        // 空陣列取消分組，前台回到單一規格
        val cleared = send(put("/api/admin/products/$parent/variants").with(manager).with(csrf()), """{"variants":[]}""")
        assertEquals(200, cleared.status)
        assertTrue(json(cleared).path("variants").isEmpty)
        assertEquals(listOf("單一規格"), orders.product(parent).variants.map { it.label })
    }

    @Test fun `規格驗證 單一歸屬 不可巢狀 失敗不改資料`() {
        val first = create("甲")
        val second = create("乙")
        val sku = create("甲 大包")
        val other = create("乙 大包")
        fun variants(id: Long, body: String) = send(put("/api/admin/products/$id/variants").with(manager).with(csrf()), body)
        assertEquals(200, variants(first, """{"variants":[{"skuId":$sku,"label":"大包"}]}""").status)

        for (body in listOf(
            """{}""",
            """{"variants":[{"label":"缺 SKU"}]}""",
            """{"variants":[{"skuId":$other,"label":"  "}]}""",
            """{"variants":[{"skuId":0,"label":"零"}]}""",
            """{"variants":[{"skuId":$other,"label":"同"},{"skuId":$other,"label":"異"}]}""",
            """{"variants":[{"skuId":$other,"label":"同"},{"skuId":$second,"label":"同"}]}""",
            """{"variants":[{"skuId":${Long.MAX_VALUE},"label":"不存在"}]}""",
            """{"variants":[${(1..51).joinToString(",") { """{"skuId":$it,"label":"規格$it"}""" }}]}"""
        )) assertEquals(400, variants(second, body).status, body)
        assertEquals(409, variants(second, """{"variants":[{"skuId":$sku,"label":"搶"}]}""").status, "SKU 已屬於其他商品")
        assertEquals(409, variants(second, """{"variants":[{"skuId":$first,"label":"巢狀"}]}""").status, "SKU 自己已有規格")
        assertEquals(409, variants(sku, """{"variants":[{"skuId":$other,"label":"巢狀"}]}""").status, "已是規格的 SKU 不可再設定規格")
        assertEquals(404, variants(Long.MAX_VALUE, """{"variants":[]}""").status)
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM product_variants WHERE product_id IN (?,?)", Int::class.java, second, sku))
        assertEquals(listOf(sku), orders.product(first).variants.map { it.product.id })
    }

    @Test fun `實際登入 Session 與 CSRF 可用於後台 API`() {
        val password = "local-test-pass-2026"
        accounts.create("s033-manager", "MANAGER", password.toCharArray(), password.toCharArray())
        accounts.create("s033-staff", "STAFF", password.toCharArray(), password.toCharArray())
        val client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).connectTimeout(Duration.ofSeconds(3)).build()
        // Session Cookie 設為 Secure，HTTP 測試自行保存與送出 Cookie。
        class Browser { var cookie: String? = null
            fun call(path: String, body: String? = null, type: String = "application/x-www-form-urlencoded", token: String? = null): HttpResponse<String> {
                val request = HttpRequest.newBuilder(URI("http://127.0.0.1:$port$path")).timeout(Duration.ofSeconds(10))
                cookie?.let { request.header("Cookie", it) }
                token?.let { request.header("X-CSRF-TOKEN", it) }
                if (body == null) request.GET() else request.header("Content-Type", type).POST(HttpRequest.BodyPublishers.ofString(body))
                val response = client.send(request.build(), HttpResponse.BodyHandlers.ofString())
                response.headers().allValues("Set-Cookie").firstOrNull { it.startsWith("JSESSIONID=") }?.let { cookie = it.substringBefore(';') }
                return response
            }
            fun token(path: String) = Regex("name='_csrf' value='([^']+)'").find(call(path).body())!!.groupValues[1]
            fun login(username: String) = call("/login", "username=$username&password=$password&_csrf=${URLEncoder.encode(token("/login"), Charsets.UTF_8)}")
        }
        val managerBrowser = Browser()
        assertEquals(401, managerBrowser.call("/api/admin/products").statusCode())
        assertEquals(302, managerBrowser.call("/admin/products").statusCode(), "網頁後台仍導向登入頁")
        assertEquals("/admin", managerBrowser.login("s033-manager").headers().firstValue("Location").orElse(""))
        assertEquals(200, managerBrowser.call("/api/admin/products").statusCode())
        val token = managerBrowser.token("/admin")
        val body = """{"name":"${prefix}登入建立","category":"茶葉","unitPrice":1,"stock":1}"""
        assertEquals(403, managerBrowser.call("/api/admin/products", body, "application/json").statusCode())
        assertEquals(201, managerBrowser.call("/api/admin/products", body, "application/json", token).statusCode())

        val staffBrowser = Browser()
        staffBrowser.login("s033-staff")
        assertEquals(200, staffBrowser.call("/admin/products").statusCode(), "店員仍可看網頁後台")
        assertEquals(403, staffBrowser.call("/api/admin/products").statusCode())
    }
}
