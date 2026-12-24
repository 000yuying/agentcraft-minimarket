package tw.agentcraft.minimarket.admin

import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.MediaType
import org.springframework.http.HttpStatus
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.web.csrf.CsrfToken
import org.springframework.stereotype.Controller
import org.springframework.web.bind.annotation.*
import org.springframework.web.server.ResponseStatusException
import tw.agentcraft.minimarket.orders.OrderMissing
import tw.agentcraft.minimarket.orders.OrderService
import java.math.BigDecimal
import java.text.NumberFormat
import java.net.URLEncoder
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

@Controller
class AdminController(private val jdbc: JdbcTemplate, private val orders: OrderService) {
    private val zone = ZoneId.of("Asia/Taipei")
    private fun escape(value: Any) = value.toString().replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;")
    private fun csrf(request: HttpServletRequest): String {
        val token = request.getAttribute(CsrfToken::class.java.name) as CsrfToken
        return "<input type=hidden name='${escape(token.parameterName)}' value='${escape(token.token)}'>"
    }
    private fun money(value: Number) = "$ " + NumberFormat.getNumberInstance(Locale.TAIWAN).format(value)
    private fun page(title: String, body: String) = "<!doctype html><html lang=\"zh-Hant-TW\"><head><meta charset=utf-8><meta name=viewport content='width=device-width,initial-scale=1'><title>${escape(title)}－MiniMarket 店家後台</title><link rel=icon href=/favicon.svg type=image/svg+xml><script src=/theme.js></script><link rel=stylesheet href=/tokens.css><link rel=stylesheet href=/admin.css><link rel=stylesheet href=/states.css><script type=module src=/admin-states.js></script><link rel=stylesheet href=/demo.css><script type=module src=/demo.js></script></head><body>$body<p id=theme-feedback class=sr-only aria-live=polite></p></body></html>"
    private fun status(value: String) = when(value) { "NEW" -> "info" to "新訂單"; "PREPARING" -> "warning" to "備貨中"; else -> "success" to "已完成" }
    private fun badge(value: String): String { val (kind, text) = status(value); return "<span class='tag tag-$kind'>$text</span>" }
    // Lucide 圖示：名稱固定來自程式內常數，路徑指向本機 sprite，裝飾性一律 aria-hidden。
    private fun ic(name: String, size: Int = 18) = "<svg class='ui-icon' width='$size' height='$size' viewBox='0 0 24 24' fill=none stroke=currentColor stroke-width=1.8 stroke-linecap=round stroke-linejoin=round aria-hidden=true focusable=false><use href='/icons/icons.svg#$name'></use></svg>"

    private val logo = "<svg width='24' height='24' viewBox='0 0 48 48' aria-hidden='true'><rect class='mark-ink' x='4' y='5' width='40' height='7' rx='3'/><path class='mark-brand' d='M6 12h36v9H6z'/><rect class='mark-line' x='10' y='27' width='28' height='16' rx='2' stroke-width='4'/></svg>"
    private val fullLogo = "<svg width='48' height='48' viewBox='0 0 48 48' aria-hidden='true'><rect x='4' y='5' width='40' height='5' rx='2.5' class='mark-ink'/><path d='M6 10h9v9H6zM24 10h9v9h-9z' class='mark-brand'/><path d='M15 10h9v9h-9zM33 10h9v9h-9z' class='mark-blush'/><path d='M6 19a4.5 4.5 0 0 0 9 0zM24 19a4.5 4.5 0 0 0 9 0z' class='mark-brand'/><path d='M15 19a4.5 4.5 0 0 0 9 0zM33 19a4.5 4.5 0 0 0 9 0z' class='mark-blush'/><rect x='10' y='28' width='28' height='15' rx='2' class='mark-line' stroke-width='2.5'/><path d='M24 28v15' class='mark-line' stroke-width='2.5'/></svg>"
    private val themeToggle = "<button type=button class=theme-toggle data-theme-toggle aria-label='切換顯示模式，目前：淺色'>${ic("sun")}</button>"
    private val icons = mapOf(
        "orders" to ic("clipboard-list", 20),
        "products" to ic("package", 20),
        "store" to ic("store", 20),
        "logout" to ic("log-out", 20),
    )

    private fun shell(request: HttpServletRequest, active: String, title: String, actions: String, body: String): String {
        fun item(key: String, href: String, label: String) = "<a class=rail-link href=$href aria-label=$label title=$label ${if(active == key) "aria-current=page" else ""}>${icons[key]}</a>"
        val role = if(request.isUserInRole("MANAGER")) "店長" else "店員（唯讀）"
        return page(title, """
        <div class=admin-layout><nav class=rail aria-label=後台導覽>
        <a class=rail-logo href=/admin aria-label='MiniMarket 後台首頁'>$logo</a>
        ${item("orders", "/admin", "訂單")}${item("products", "/admin/products", "商品庫存")}
        <span class=rail-gap></span>${item("store", "/", "回到購物頁")}
        <form method=post action=/logout>${csrf(request)}<button class=rail-link aria-label=登出 title=登出>${icons["logout"]}</button></form></nav>
        <main class=admin-main><header class=page-head><h1>$title</h1><div class=head-actions>$actions$themeToggle<span class=who><span class=who-name>${escape(request.userPrincipal.name)}</span><span class='tag tag-neutral'>$role</span></span></div></header>$body
        <footer class=admin-footer><details><summary>關於此示範</summary><p>本機示範後台，不提供付款與配送；金額與庫存以伺服器為準。訂單數字依資料庫即時計算。</p></details></footer></main></div>
        """)
    }

    @GetMapping("/login", produces=[MediaType.TEXT_HTML_VALUE]) @ResponseBody
    fun login(request: HttpServletRequest): String {
        val failed = request.parameterMap.containsKey("error")
        val invalid = if(failed) "aria-invalid=true aria-describedby=login-error" else ""
        return page("登入", """
        <main class=login-page><section class=login-card aria-labelledby=login-title>
        <div class=login-theme>$themeToggle</div><div class=login-brand><span class=login-mark>$fullLogo</span><h1 id=login-title aria-label="MiniMarket 店家後台"><span class="wordmark" role="img" aria-label="MiniMarket"><span class="wordmark-text">MiniMarket</span></span><span class=login-caption>店家後台</span></h1></div>
        <p class=login-hint>請用店家帳號登入，查看訂單與商品庫存。</p>
        ${if (request.parameterMap.containsKey("logout")) "<p class='notice notice-success' role=status>${ic("check")}已登出，可以關閉這個頁面。</p>" else ""}
        <form id=login-form class=login-form method=post action=/login>${csrf(request)}
        <div class=form-field><label for=username>帳號</label><input class='input${if(failed) " input-error" else ""}' id=username name=username autocomplete=username autocapitalize=none spellcheck=false required maxlength=160 $invalid></div>
        <div class=form-field><label for=password>密碼</label><input class='input${if(failed) " input-error" else ""}' id=password type=password name=password autocomplete=current-password required $invalid></div>
        ${if (failed) "<p id=login-error class=field-error role=alert>${ic("triangle-alert")}<span>登入失敗，請檢查帳密或稍後再試。連續輸錯多次會暫停登入幾分鐘。</span></p>" else ""}
        <button id=login-submit class='btn btn-primary login-submit'>登入</button></form>
        <a class=login-back href=/>回到購物頁</a></section></main><script src=/login.js defer></script>
        """)
    }

    private data class Summary(val id: UUID, val number: String, val total: BigDecimal, val time: Instant, val status: String, val count: Int)
    private fun summaries() = jdbc.query("SELECT o.id,o.order_no,o.total,o.created_at,o.status,(SELECT count(*) FROM guest_order_lines l WHERE l.order_id=o.id) AS items FROM guest_orders o ORDER BY o.created_at DESC,o.id") { rs, _ ->
        Summary(rs.getObject("id", UUID::class.java), rs.getString("order_no"), rs.getBigDecimal("total"), rs.getTimestamp("created_at").toInstant(), rs.getString("status"), rs.getInt("items"))
    }

    private fun ago(from: Instant, now: Instant): String {
        val minutes = Duration.between(from, now).toMinutes().coerceAtLeast(0)
        return when { minutes < 60 -> "$minutes 分鐘前"; minutes < 48 * 60 -> "${minutes / 60} 小時前"; else -> "${minutes / 60 / 24} 天前" }
    }

    private fun cards(all: List<Summary>, now: Instant): String {
        val fresh = all.count { it.status == "NEW" }
        val preparing = all.filter { it.status == "PREPARING" }
        val done = all.filter { it.status == "COMPLETED" }
        val doneTotal = done.fold(BigDecimal.ZERO) { sum, order -> sum + order.total }
        val restock = orders.products().filter { it.stock <= 5 }.sortedWith(compareBy({ it.stock }, { it.id }))
        fun stat(label: String, value: Int, kind: String, note: String) = "<section class='card stat'><h2>$label</h2><p class='stat-value num'>$value</p><p class='stat-note $kind'>$note</p></section>"
        val restockRows = if(restock.isEmpty()) "<p class=muted>目前庫存都充足。</p>" else "<ul class=restock>" + restock.take(3).joinToString("") {
            "<li><span>${escape(it.name)}</span>${if(it.stock == 0) "<span class='tag tag-danger'>售完</span>" else "<span class='tag tag-warning'>剩 ${it.stock}</span>"}</li>"
        } + "</ul>" + (if(restock.size > 3) "<p class='muted small'>另有 ${restock.size - 3} 項庫存偏低</p>" else "")
        return "<div class=stats>" +
            stat("新訂單", fresh, "info", "等待店長處理") +
            stat("備貨中", preparing.size, "warning", if(preparing.isEmpty()) "目前沒有備貨中訂單" else "最久一筆 ${ago(preparing.minOf { it.time }, now)}建立") +
            stat("已完成", done.size, "success", "已完成金額 <span class=num>${money(doneTotal)}</span>") +
            "<section class='card stat restock-card'><div class=stat-head><h2>需要補貨</h2><a href=/admin/products>看全部</a></div>$restockRows</section></div>"
    }

    private fun chart(all: List<Summary>, today: LocalDate): String {
        val days = (13 downTo 0).map { today.minusDays(it.toLong()) }
        val byDay = all.groupBy { it.time.atZone(zone).toLocalDate() }
        val rows = days.map { day -> val list = byDay[day].orEmpty(); Triple(day, list.size, list.count { it.status == "COMPLETED" }) }
        val max = maxOf(1, rows.maxOf { it.second })
        val label = DateTimeFormatter.ofPattern("MM/dd")
        val base = 150.0; val height = 120.0; val slot = 1100.0 / 14; val width = 40.0
        val bars = rows.mapIndexed { index, (day, total, done) ->
            val x = index * slot + (slot - width) / 2
            val totalH = total / max.toDouble() * height
            val doneH = done / max.toDouble() * height
            "<g><title>${label.format(day)}：共 $total 筆，已完成 $done 筆</title>" +
                (if(total > 0) "<rect class=bar-rest x='%.1f' y='%.1f' width='%.0f' height='%.1f' rx=3 />".format(Locale.ROOT, x, base - totalH, width, totalH) else "") +
                (if(done > 0) "<rect class=bar-done x='%.1f' y='%.1f' width='%.0f' height='%.1f' rx=3 />".format(Locale.ROOT, x, base - doneH, width, doneH) else "") +
                "<text class=bar-value x='%.1f' y='%.1f' text-anchor=middle>$total</text>".format(Locale.ROOT, x + width / 2, base - totalH - 6) +
                (if(index % 2 == 0 || index == 13) "<text class=axis x='%.1f' y=172 text-anchor=middle>${label.format(day)}</text>".format(Locale.ROOT, x + width / 2) else "") + "</g>"
        }.joinToString("")
        val summary = rows.joinToString("；") { "${label.format(it.first)} 共 ${it.second} 筆、已完成 ${it.third} 筆" }
        return "<section class='card chart-card' aria-labelledby=chart-title><div class=chart-head><h2 id=chart-title>近 14 天訂單</h2><div class=legend><span><span class='swatch swatch-done' aria-hidden=true></span>已完成</span><span><span class='swatch swatch-rest' aria-hidden=true></span>未完成</span></div></div>" +
            "<div class=chart-scroll><svg class=chart viewBox='0 0 1100 180' role=img aria-label='近 14 天每日訂單數長條圖'><line class=baseline x1=0 y1=150 x2=1100 y2=150 />$bars</svg></div><p class=sr-only>$summary</p></section>"
    }

    private val pageSize = 10
    private fun table(request: HttpServletRequest, filtered: List<Summary>, all: List<Summary>, current: String?, requestedPage: Int, search: String): String {
        val pages = maxOf(1, (filtered.size + pageSize - 1) / pageSize)
        val pageNo = requestedPage.coerceIn(1, pages)
        val rows = filtered.drop((pageNo - 1) * pageSize).take(pageSize)
        fun href(status: String?, target: Int?) = "/admin" + listOfNotNull(status?.let { "status=$it" }, search.takeIf { it.isNotEmpty() }?.let { "q=" + URLEncoder.encode(it, Charsets.UTF_8) }, target?.let { "page=$it" })
            .joinToString("&").let { if(it.isEmpty()) "" else "?$it" }
        val manager = request.isUserInRole("MANAGER")
        val formatter = DateTimeFormatter.ofPattern("MM/dd HH:mm").withZone(zone)
        val tabs = listOf(null to "全部", "NEW" to "新訂單", "PREPARING" to "備貨中", "COMPLETED" to "已完成").joinToString("") { (key, name) ->
            "<a class=tab href='${escape(href(key, null))}' ${if(key == current) "aria-current=page" else ""}>$name <span class=num>${all.count { key == null || it.status == key }}</span></a>"
        }
        val body = rows.joinToString("") {
            val next = when(it.status) { "NEW" -> "PREPARING"; "PREPARING" -> "COMPLETED"; else -> null }
            val action = if(next == null) "<span class=muted>—</span>" else if(next == "COMPLETED") "<a class='btn btn-sm' href='/admin/orders/${it.id}'>去揀貨</a>" else "<form method=post action='/admin/orders/${it.id}/status'>${csrf(request)}<input type=hidden name=status value='$next'>" +
                "<button class='btn btn-primary btn-sm'>開始備貨</button></form>"
            "<tr><td class=c-id><a class='mono order-link' href='/admin/orders/${it.id}' title='${it.id}'>${escape(it.number)}</a></td><td class='num c-time'>${formatter.format(it.time)}</td><td class='num right c-items'>${it.count}<span class=unit> 個品項</span></td><td class='num right c-amount'>${money(it.total)}</td><td class=c-status>${badge(it.status)}</td>" +
                (if(manager) "<td class=c-action>$action</td>" else "") + "</tr>"
        }
        val empty = if(rows.isNotEmpty()) "" else if(search.isNotEmpty()) "<p class=empty>找不到符合「${escape(search)}」的訂單。可輸入完整編號，或只輸入最後的流水號。</p>" else "<p class=empty>這個分類目前沒有訂單。顧客在購物頁下單後會出現在這裡。</p>"
        val finder = "<form class=order-search method=get action=/admin role=search>${current?.let { "<input type=hidden name=status value='$it'>" } ?: ""}<input class=input type=search name=q value='${escape(search)}' maxlength=40 aria-label=搜尋訂單編號 placeholder=訂單編號，例如　018><button class='btn btn-sm'>${ic("search")}搜尋</button>${if(search.isEmpty()) "" else "<a class='btn btn-sm' href='${escape("/admin" + (current?.let { "?status=$it" } ?: ""))}'>清除</a>"}</form>"
        val from = if(filtered.isEmpty()) 0 else (pageNo - 1) * pageSize + 1
        val pager = "<nav class=pager aria-label=訂單分頁><span class='pager-info muted'>第 <span class=num>$pageNo</span> / <span class=num>$pages</span> 頁・顯示 <span class=num>$from–${(pageNo - 1) * pageSize + rows.size}</span> 筆，共 <span class=num>${filtered.size}</span> 筆</span><span class=pager-buttons>" +
            (if(pageNo > 1) "<a class=btn href='${escape(href(current, pageNo - 1))}'>上一頁</a>" else "<span class='btn is-disabled' aria-disabled=true>上一頁</span>") +
            (if(pageNo < pages) "<a class=btn href='${escape(href(current, pageNo + 1))}'>下一頁</a>" else "<span class='btn is-disabled' aria-disabled=true>下一頁</span>") + "</span></nav>"
        return "<section class='card table-card' aria-label=訂單列表><div class=table-head><nav class=tabs aria-label=訂單狀態>$tabs</nav>$finder</div>" +
            "<div class=table-scroll><table class=orders-table><thead><tr><th>訂單</th><th>建立時間</th><th class=right>品項數</th><th class=right>金額</th><th>狀態</th>${if(manager) "<th>店長操作</th>" else ""}</tr></thead><tbody>$body</tbody></table>$empty</div>$pager</section>"
    }

    /** 只輸入數字時比對流水號結尾，不比對編號裡的日期；識別碼至少要 8 碼，避免短數字誤中。 */
    private fun matches(order: Summary, search: String) = when {
        search.all { it.isDigit() } && search.length < 8 -> order.number.substringAfterLast('-').endsWith(search)
        search.startsWith("MM", ignoreCase = true) -> order.number.startsWith(search, ignoreCase = true)
        else -> order.number.removePrefix("MM-").startsWith(search) || (search.length >= 8 && order.id.toString().startsWith(search, ignoreCase = true))
    }

    private fun dashboard(request: HttpServletRequest, status: String?, page: Int, query: String?): String {
        if(status != null && status !in listOf("NEW", "PREPARING", "COMPLETED")) throw ResponseStatusException(HttpStatus.BAD_REQUEST)
        val search = query.orEmpty().trim().removePrefix("#").take(40)
        val everything = summaries()
        val all = if(search.isEmpty()) everything else everything.filter { matches(it, search) }
        val now = Instant.now()
        val stamp = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm").withZone(zone).format(now)
        val here = "/admin" + listOfNotNull(status?.let { "status=$it" }, search.takeIf { it.isNotEmpty() }?.let { "q=" + URLEncoder.encode(it, Charsets.UTF_8) }, if(page > 1) "page=$page" else null).joinToString("&").let { if(it.isEmpty()) "" else "?$it" }
        val refresh = "<a class='btn refresh' href='${escape(here)}' aria-label='重新整理，最後更新 $stamp'><span class=muted>最後更新</span> <span class=num>$stamp</span></a>"
        return shell(request, "orders", "訂單", refresh, (if(search.isEmpty()) cards(all, now) + chart(all, now.atZone(zone).toLocalDate()) else "") +
            table(request, all.filter { status == null || it.status == status }, all, status, page, search))
    }

    @GetMapping("/admin", produces=[MediaType.TEXT_HTML_VALUE]) @ResponseBody
    fun admin(request: HttpServletRequest, @RequestParam(required=false) status: String?, @RequestParam(defaultValue="1") page: Int, @RequestParam(required=false) q: String?): String = dashboard(request, status, page, q)

    @GetMapping("/admin/orders", produces=[MediaType.TEXT_HTML_VALUE]) @ResponseBody
    fun orderList(request: HttpServletRequest, @RequestParam(required=false) status: String?, @RequestParam(defaultValue="1") page: Int, @RequestParam(required=false) q: String?): String = dashboard(request, status, page, q)

    /** 訂單明細與揀貨清單。備貨中的訂單要逐項勾選，全部勾完才能標記完成。 */
    @GetMapping("/admin/orders/{id}", produces=[MediaType.TEXT_HTML_VALUE]) @ResponseBody
    fun orderDetail(request: HttpServletRequest, @PathVariable id: UUID, @RequestParam(required=false) notice: String?): String {
        val order = try { orders.get(id) } catch(_: OrderMissing) { throw ResponseStatusException(HttpStatus.NOT_FOUND) }
        val phone = jdbc.queryForObject("SELECT phone_last3 FROM guest_orders WHERE id=?", String::class.java, id)
        val events = jdbc.query("SELECT status,occurred_at FROM order_status_events WHERE order_id=? ORDER BY occurred_at,id", { rs, _ -> rs.getString(1) to rs.getTimestamp(2).toInstant() }, id)
        val images = orders.products().associate { it.id to it.illustration }
        val formatter = DateTimeFormatter.ofPattern("MM/dd HH:mm").withZone(zone)
        val manager = request.isUserInRole("MANAGER")
        val picking = manager && order.status == "PREPARING"
        val lines = order.lines.joinToString("") {
            val image = images[it.productId]?.takeIf { path -> path.matches(Regex("/products/[a-z0-9-]+\\.webp")) }?.let { path -> "<span class=thumbnail><img src='$path' alt='' width=600 height=600></span>" } ?: "<span class=thumbnail aria-hidden=true>${ic("image-off", 20)}</span>"
            val text = "$image<span class=pick-name>${escape(it.name)} <strong class=num>× ${it.quantity}</strong></span><span class='num pick-amount'>${money(it.subtotal)}</span>"
            if(picking) "<li><label class=pick-row><input type=checkbox required form=pick-form data-pick='${it.productId}'>$text</label></li>" else "<li><div class=pick-row>$text</div></li>"
        }
        fun action(next: String, button: String, extra: String = "") = "<form method=post action='/admin/orders/$id/status' $extra>${csrf(request)}<input type=hidden name=status value='$next'><input type=hidden name=from value=detail>$button</form>"
        val step = when {
            !manager -> "<p class='muted small'>店員只能查看，由店長更新狀態。</p>"
            order.status == "NEW" -> action("PREPARING", "<button class='btn btn-primary'>開始備貨</button>")
            picking -> action("COMPLETED", "<button class='btn btn-primary' data-pick-submit>標記完成</button>", "id=pick-form") + "<p class='muted small'>逐項勾選後才能標記完成。勾選只記在這台裝置的瀏覽器。</p>"
            else -> "<p class='muted small'>這筆訂單已完成。</p>"
        }
        val message = if(notice == "stale") "<p class='notice notice-danger' role=alert>訂單狀態剛才已被更新，這裡是最新內容。</p>" else ""
        val history = events.joinToString("") { (value, time) -> "<li>${badge(value)}<span class='num muted'>${formatter.format(time)}</span></li>" }
        return shell(request, "orders", "訂單 ${escape(order.orderNumber)}", "<a class=btn href=/admin>回訂單列表</a>", """$message
        <div class=order-detail data-pick-order='$id'><section class='card pick-card' aria-labelledby=pick-title><div class=pick-head><h2 id=pick-title>${if(order.status == "COMPLETED") "商品明細" else "揀貨清單"}</h2><span class='num muted' data-pick-count>共 ${order.lines.size} 項</span></div><ul class=pick-list>$lines</ul><p class=pick-total><span>合計</span><strong class=num>${money(order.total)}</strong></p></section>
        <section class='card order-info' aria-label=訂單資料><dl><dt>狀態</dt><dd>${badge(order.status)}</dd><dt>成立時間</dt><dd class=num>${formatter.format(order.createdAt)}</dd><dt>商品件數</dt><dd class=num>${order.lines.sumOf { it.quantity }} 件</dd><dt>手機末三碼</dt><dd class=num>${phone?.let { escape(it) } ?: "未提供"}</dd></dl>
        <h2>處理紀錄</h2><ol class=order-history>$history</ol><div class=order-step>$step</div></section></div>${if(manager && order.status != "NEW") "<script type=module src=/admin-picking.js></script>" else ""}""")
    }

    @GetMapping("/admin/products", produces=[MediaType.TEXT_HTML_VALUE]) @ResponseBody
    fun products(request: HttpServletRequest): String {
        val manager = request.isUserInRole("MANAGER")
        val rows = orders.products().joinToString("") {
            val image = it.illustration?.takeIf { path -> path.matches(Regex("/products/[a-z0-9-]+\\.webp")) }?.let { path -> "<span class=thumbnail><img src='$path' alt='' loading=lazy width=600 height=600></span>" } ?: "<span class=thumbnail aria-hidden=true>${ic("image-off", 20)}</span>"
            val tag = when { it.stock == 0 -> "<span class='tag tag-danger'>售完</span>"; it.stock <= 5 -> "<span class='tag tag-warning'>剩 ${it.stock}</span>"; else -> "<span class='tag tag-success'>充足</span>" }
            "<tr><td>$image</td><td>${escape(it.name)}</td><td>${escape(it.category)}</td><td class='num right'>${money(it.unitPrice)}</td><td class='num right'>${it.stock}</td><td>$tag</td>" +
                (if(manager) "<td><form class=stock-form method=post action=/admin/stock>${csrf(request)}<input type=hidden name=productId value='${it.id}'><input class=input aria-label='${escape(it.name)}新庫存' type=number name=stock min=0 max=2147483647 required value='${it.stock}'><button class='btn btn-sm'>調整庫存</button></form></td>" else "") + "</tr>"
        }
        return shell(request, "products", "商品庫存", "", "<section class='card table-card'><div class=table-scroll><table><thead><tr><th><span class=sr-only>商品照片</span></th><th>品名</th><th>分類</th><th class=right>單價</th><th class=right>庫存</th><th>庫存狀態</th>${if(manager) "<th>店長操作</th>" else ""}</tr></thead><tbody>$rows</tbody></table></div></section>")
    }

    @PostMapping("/admin/orders/{id}/status")
    fun advance(@PathVariable id: UUID, @RequestParam status: String, @RequestParam(required=false) from: String?): String {
        val detail = from == "detail"
        val previous = when(status) { "PREPARING" -> "NEW"; "COMPLETED" -> "PREPARING"; else -> throw ResponseStatusException(HttpStatus.BAD_REQUEST) }
        // 比對目前狀態後原子更新，並行或重送表單亦無法跳級或倒退。
        if(jdbc.update("UPDATE guest_orders SET status=? WHERE id=? AND status=?", status, id, previous) != 1) {
            // 明細頁：另一位店長可能剛更新，帶回最新內容而不是錯誤頁。
            if(detail) return "redirect:/admin/orders/$id?notice=stale"
            throw ResponseStatusException(HttpStatus.BAD_REQUEST)
        }
        return if(detail) "redirect:/admin/orders/$id" else "redirect:/admin"
    }

    @PostMapping("/admin/stock")
    fun stock(@RequestParam productId: Long, @RequestParam stock: Int): String {
        if (productId <= 0 || stock < 0) throw ResponseStatusException(HttpStatus.BAD_REQUEST)
        if (jdbc.update("UPDATE products SET stock=? WHERE id=?", stock, productId) != 1) throw ResponseStatusException(HttpStatus.NOT_FOUND)
        return "redirect:/admin/products"
    }
}
