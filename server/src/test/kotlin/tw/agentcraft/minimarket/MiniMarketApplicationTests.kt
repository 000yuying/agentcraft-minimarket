package tw.agentcraft.minimarket

import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Tag
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.context.annotation.Import
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.jdbc.core.JdbcTemplate
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@Tag("integration")
@Import(TestcontainersConfiguration::class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class MiniMarketApplicationTests {
    @LocalServerPort private var port: Int = 0
    @Autowired private lateinit var jdbc: JdbcTemplate

    @Test fun `PostgreSQL Migration 與交易回復`() {
        val migrations = java.io.File("src/main/resources/db/migration").list { _, name -> name.endsWith(".sql") }!!.size
        assertEquals(migrations, jdbc.queryForObject("SELECT count(*) FROM flyway_schema_history WHERE success = true", Int::class.java))
        jdbc.dataSource!!.connection.use { connection ->
            connection.autoCommit = false
            val id = connection.prepareStatement("INSERT INTO products (name, unit_price) VALUES (?, ?) RETURNING id").use {
                it.setString(1, "合成商品")
                it.setBigDecimal(2, java.math.BigDecimal("19.90"))
                it.executeQuery().use { result -> result.next(); result.getLong(1) }
            }
            connection.rollback()
            assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM products WHERE id = ?", Int::class.java, id))
        }
    }
    @Test fun `HTTP 健康檢查可讀且其他路徑不開放匿名存取`() {
        val client = HttpClient.newBuilder().connectTimeout(java.time.Duration.ofSeconds(3)).build()
        fun get(path: String) = client.send(HttpRequest.newBuilder(URI("http://127.0.0.1:$port$path")).header("Accept", "application/json").timeout(java.time.Duration.ofSeconds(10)).GET().build(), HttpResponse.BodyHandlers.ofString())
        val health = get("/actuator/health")
        assertEquals(200, health.statusCode())
        assertTrue(health.body().contains("UP"))
        assertEquals(403, get("/api/private-probe").statusCode())
    }
}
