package tw.agentcraft.minimarket.admin

import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.MediaType
import org.springframework.http.HttpStatus
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.web.csrf.CsrfToken
import org.springframework.stereotype.Controller
import org.springframework.web.bind.annotation.*
import org.springframework.web.server.ResponseStatusException
import tw.agentcraft.minimarket.orders.OrderService

@Controller
class AdminController(private val jdbc: JdbcTemplate, private val orders: OrderService) {
    private fun escape(value: Any) = value.toString().replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;")
    private fun csrf(request: HttpServletRequest): String {
        val token = request.getAttribute(CsrfToken::class.java.name) as CsrfToken
        return "<input type=hidden name='${escape(token.parameterName)}' value='${escape(token.token)}'>"
    }
    private fun page(body: String) = "<!doctype html><html lang=zh-Hant><meta charset=utf-8><meta name=viewport content='width=device-width,initial-scale=1'><title>MiniMarket 店家後台</title><body><main>$body</main></body></html>"

    @GetMapping("/login", produces=[MediaType.TEXT_HTML_VALUE]) @ResponseBody
    fun login(request: HttpServletRequest): String = page("""
        <h1>店家後台登入</h1>
        ${if (request.parameterMap.containsKey("error")) "<p role=alert>登入失敗，請檢查帳密或稍後再試。</p>" else ""}
        ${if (request.parameterMap.containsKey("logout")) "<p>已登出</p>" else ""}
        <form method=post action=/login>${csrf(request)}
        <label>帳號 <input name=username autocomplete=username required maxlength=160></label>
        <label>密碼 <input type=password name=password autocomplete=current-password required></label>
        <button>登入</button></form><a href=/>訪客購物</a>
    """)

    @GetMapping("/admin", produces=[MediaType.TEXT_HTML_VALUE]) @ResponseBody
    fun admin(request: HttpServletRequest): String {
        val manager = request.isUserInRole("MANAGER")
        val products = orders.products().joinToString("") {
            "<tr><td>${it.id}</td><td>${escape(it.name)}</td><td>${it.stock}</td><td>" +
                (if (manager) "<form method=post action=/admin/stock>${csrf(request)}<input type=hidden name=productId value='${it.id}'><label>新庫存 <input type=number name=stock min=0 max=2147483647 required></label><button>調整庫存</button></form>" else "唯讀") + "</td></tr>"
        }
        val recent = jdbc.query("SELECT id,total,created_at FROM guest_orders ORDER BY created_at DESC") { rs, _ ->
            "<tr><td>${rs.getObject(1)}</td><td>${rs.getBigDecimal(2)}</td><td>${escape(rs.getObject(3))}</td></tr>"
        }.joinToString("")
        return page("<h1>店家後台</h1><p>${escape(request.userPrincipal.name)} · ${if (manager) "店長" else "店員（唯讀）"}</p><form method=post action=/logout>${csrf(request)}<button>登出</button></form><h2>商品庫存</h2><table><tr><th>編號</th><th>商品</th><th>庫存</th><th>操作</th></tr>$products</table><h2>訂單清單</h2><table><tr><th>訂單</th><th>總額</th><th>建立時間</th></tr>$recent</table>")
    }

    @PostMapping("/admin/stock")
    fun stock(@RequestParam productId: Long, @RequestParam stock: Int): String {
        if (productId <= 0 || stock < 0) throw ResponseStatusException(HttpStatus.BAD_REQUEST)
        if (jdbc.update("UPDATE products SET stock=? WHERE id=?", stock, productId) != 1) throw ResponseStatusException(HttpStatus.NOT_FOUND)
        return "redirect:/admin"
    }
}
