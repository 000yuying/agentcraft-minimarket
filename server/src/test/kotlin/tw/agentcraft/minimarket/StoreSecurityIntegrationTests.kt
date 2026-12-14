package tw.agentcraft.minimarket

import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.context.annotation.Import
import java.net.CookieManager
import java.net.CookiePolicy
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@Tag("integration")
@Import(TestcontainersConfiguration::class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class StoreSecurityIntegrationTests {
    @LocalServerPort private var port: Int = 0
    private val client = HttpClient.newBuilder()
        .cookieHandler(CookieManager(null, CookiePolicy.ACCEPT_ALL))
        .followRedirects(HttpClient.Redirect.NEVER)
        .connectTimeout(Duration.ofSeconds(3))
        .build()

    private fun call(path: String, form: String? = null): HttpResponse<String> {
        val request = HttpRequest.newBuilder(URI("http://127.0.0.1:$port$path"))
            .header("Accept", "text/html")
            .timeout(Duration.ofSeconds(10))
        if (form == null) request.GET() else request
            .header("Content-Type", "application/x-www-form-urlencoded")
            .POST(HttpRequest.BodyPublishers.ofString(form))
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString())
    }

    private fun assertLoginRedirect(response: HttpResponse<String>) {
        assertEquals(302, response.statusCode())
        assertEquals("/login", URI(response.headers().firstValue("Location").orElseThrow()).path)
    }

    @Test fun `未登入後台及不存在的後台子路徑仍導向登入`() {
        for (path in listOf("/admin", "/admin/orders", "/admin/products", "/admin/no-such-page")) {
            assertLoginRedirect(call(path))
        }
    }

    @Test fun `未登入不能寫入後台且有效 CSRF 也不能繞過登入`() {
        val login = call("/login").body()
        val token = Regex("name='_csrf' value='([^']+)'").find(login)!!.groupValues[1]
        val encodedToken = URLEncoder.encode(token, Charsets.UTF_8)
        for ((path, form) in listOf(
            "/admin/stock" to "productId=1&stock=8",
            "/admin/orders/00000000-0000-0000-0000-000000000001/status" to "status=PREPARING"
        )) {
            assertEquals(403, call(path, form).statusCode())
            assertLoginRedirect(call(path, "$form&_csrf=$encodedToken"))
        }
    }

    @Test fun `私人 API 仍禁止匿名且不存在的訪客頁回傳含首頁連結的 404`() {
        assertEquals(403, call("/api/private-probe").statusCode())
        // /administrator 不屬於 /admin 或 /admin/ 的後台範圍。
        for (path in listOf("/no-such-page", "/administrator")) {
            val missing = call(path)
            assertEquals(404, missing.statusCode())
            assertFalse(missing.headers().firstValue("Location").isPresent)
            assertTrue(missing.headers().firstValue("Content-Type").orElse("").startsWith("text/html"))
            assertTrue(Regex("<a\\b[^>]*href=\"/\"[^>]*>回首頁</a>").containsMatchIn(missing.body()))
        }
        assertEquals(200, call("/").statusCode())
    }
}
