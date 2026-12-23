package tw.agentcraft.minimarket.admin.orders

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import tw.agentcraft.minimarket.cart.domain.QuotedLine
import tw.agentcraft.minimarket.orders.OrderMissing
import tw.agentcraft.minimarket.orders.OrderService
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

/**
 * 後台訂單管理（MINI-S031）。
 * 狀態流程沿用 V4 既有三段：NEW（新訂單）→ PREPARING（備貨中）→ COMPLETED（已完成），只能前進一步。
 * 付款、取貨方式、出貨期限、寄件代碼與通知顧客尚待本人決定，這裡不自行新增。
 */
val ORDER_STATUSES = listOf("NEW", "PREPARING", "COMPLETED")
fun nextStatus(status: String): String? = when (status) { "NEW" -> "PREPARING"; "PREPARING" -> "COMPLETED"; else -> null }

/** orderNumber 為顧客拿到的可讀編號（guest_orders.order_no，MINI-S028）；操作仍以 id 識別。 */
data class AdminOrderSummary(val id: UUID, val orderNumber: String, val status: String, val createdAt: Instant, val itemCount: Int, val lineCount: Int, val total: BigDecimal)
data class AdminOrderPage(
    val orders: List<AdminOrderSummary>,
    val counts: Map<String, Int>,
    val page: Int,
    val size: Int,
    val totalItems: Int,
    val totalPages: Int,
)
/** lines 即揀貨清單；架位尚無資料來源。 */
data class AdminOrderDetail(val id: UUID, val orderNumber: String, val status: String, val createdAt: Instant, val total: BigDecimal, val itemCount: Int, val nextStatus: String?, val lines: List<QuotedLine>)
data class StatusChange(val status: String?)

class StatusConflict(val current: String) : RuntimeException("訂單目前狀態不允許這個操作，請重新整理後再試")

@Service
class AdminOrderService(private val jdbc: JdbcTemplate, private val orders: OrderService) {
    private val idPrefix = Regex("[0-9a-f-]{1,36}")
    private val numberPrefix = Regex("mm[0-9-]{0,18}")

    @Transactional(readOnly = true, isolation = org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    fun list(status: String?, query: String?, page: Int, size: Int, sort: String): AdminOrderPage {
        require(status == null || status in ORDER_STATUSES) { "狀態必須是 NEW、PREPARING 或 COMPLETED" }
        require(page >= 1) { "頁碼必須從 1 開始" }
        require(size in 1..100) { "每頁筆數須介於 1 至 100" }
        require(sort in setOf("oldest", "newest")) { "排序只接受 oldest 或 newest" }
        val q = query?.trim()?.lowercase()?.removePrefix("#")?.takeIf { it.isNotEmpty() }
        // 識別碼是十六進位，不會有 m，因此開頭是 MM 就是可讀編號，兩種格式不會混淆。
        val byNumber = q != null && numberPrefix.matches(q)
        require(q == null || byNumber || idPrefix.matches(q)) { "搜尋只接受訂單編號（例如 MM-20261223-001）或訂單識別碼的開頭" }

        // 搜尋條件同時套用在分頁籤數量，讓前端的數字與列表一致。
        val searchSql = when { q == null -> ""; byNumber -> " AND o.order_no LIKE ?"; else -> " AND o.id::text LIKE ?" }
        val searchArgs: List<Any> = if (q == null) emptyList() else listOf(if (byNumber) "${q.uppercase()}%" else "$q%")
        val counts = ORDER_STATUSES.associateWith { 0 }.toMutableMap()
        jdbc.query("SELECT o.status, count(*) AS n FROM guest_orders o WHERE true$searchSql GROUP BY o.status", { rs ->
            counts[rs.getString("status")] = rs.getInt("n")
        }, *searchArgs.toTypedArray())
        val totalItems = if (status == null) counts.values.sum() else counts.getValue(status)
        val totalPages = maxOf(1, (totalItems + size - 1) / size)

        val statusSql = if (status == null) "" else " AND o.status=?"
        val args: List<Any> = searchArgs + listOfNotNull(status) + listOf<Any>(size, (page - 1).toLong() * size)
        val direction = if (sort == "oldest") "ASC" else "DESC"
        val rows = jdbc.query("""
            SELECT o.id, o.order_no, o.status, o.created_at, o.total,
                   COALESCE(sum(l.quantity), 0) AS items, count(l.product_id) AS lines
            FROM guest_orders o LEFT JOIN guest_order_lines l ON l.order_id = o.id
            WHERE true$searchSql$statusSql
            GROUP BY o.id ORDER BY o.created_at $direction, o.id $direction LIMIT ? OFFSET ?
        """.trimIndent(), { rs, _ ->
            AdminOrderSummary(rs.getObject("id", UUID::class.java), rs.getString("order_no"), rs.getString("status"), rs.getTimestamp("created_at").toInstant(),
                rs.getInt("items"), rs.getInt("lines"), rs.getBigDecimal("total"))
        }, *args.toTypedArray())
        return AdminOrderPage(rows, counts + ("ALL" to counts.values.sum()), page, size, totalItems, totalPages)
    }

    @Transactional(readOnly = true, isolation = org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    fun detail(id: UUID): AdminOrderDetail {
        val order = orders.get(id)
        val number = jdbc.queryForObject("SELECT order_no FROM guest_orders WHERE id=?", String::class.java, id)!!
        return AdminOrderDetail(order.id, number, order.status, order.createdAt, order.total, order.lines.sumOf { it.quantity }, nextStatus(order.status), order.lines)
    }

    /** 比對目前狀態後原子更新；重送、並行或跳級都不會改到資料。 */
    @Transactional
    fun advance(id: UUID, target: String?): AdminOrderDetail {
        require(target != null && target in ORDER_STATUSES) { "狀態必須是 NEW、PREPARING 或 COMPLETED" }
        val previous = ORDER_STATUSES.firstOrNull { nextStatus(it) == target }
        val current = jdbc.query("SELECT status FROM guest_orders WHERE id=? FOR UPDATE", { rs, _ -> rs.getString("status") }, id).firstOrNull()
            ?: throw OrderMissing()
        if (previous == null || current != previous) throw StatusConflict(current)
        check(jdbc.update("UPDATE guest_orders SET status=? WHERE id=? AND status=?", target, id, previous) == 1)
        return detail(id)
    }
}
