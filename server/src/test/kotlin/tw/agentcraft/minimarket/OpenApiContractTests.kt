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
@WebMvcTest
class OpenApiContractTests {
    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private lateinit var mappings: RequestMappingHandlerMapping

    @MockitoBean private lateinit var orders: OrderService
    @MockitoBean private lateinit var jdbc: JdbcTemplate

    private val operations = setOf("get", "put", "post", "delete", "patch", "head", "options", "trace")

    // 統一路徑變數名稱，包含 MVC 的正規表示式限制；名稱不同不代表不同路由。
    private fun normalize(path: String) = path.replace(Regex("\\{[^{}]*(?:\\{[^{}]*}[^{}]*)*}"), "{parameter}")
    private fun route(path: String, method: String) = "${method.uppercase(Locale.ROOT)} ${normalize(path)}"
    private fun responseBody(handler: HandlerMethod) =
        handler.hasMethodAnnotation(ResponseBody::class.java) ||
            org.springframework.core.annotation.AnnotatedElementUtils.hasAnnotation(handler.beanType, ResponseBody::class.java)

    @Test
    fun `OpenAPI 與 MVC JSON API 路由雙向一致`() {
        val spec = JsonMapper.builder().build().readTree(Path.of("../postman/specs/minimarket.json").toFile())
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
}
