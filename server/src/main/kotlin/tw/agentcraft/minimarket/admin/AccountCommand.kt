package tw.agentcraft.minimarket.admin

import org.springframework.boot.WebApplicationType
import org.springframework.boot.builder.SpringApplicationBuilder
import tw.agentcraft.minimarket.MiniMarketApplication

/** 建帳參數；旗標可放在任意位置，值可用「--key value」或「--key=value」。 */
data class AccountArgs(val options: Map<String, String>, val passwordStdin: Boolean) {
    companion object {
        private val valued = setOf("--username", "--role")
        fun parse(args: Array<String>): AccountArgs {
            val options = mutableMapOf<String, String>()
            var stdin = false
            var index = 0
            while (index < args.size) {
                val arg = args[index++]
                val name = arg.substringBefore('=')
                when {
                    arg == "--password-stdin" -> stdin = true
                    name in valued -> {
                        require(name !in options) { "參數重複：$name" }
                        val value = if (arg.contains('=')) arg.substringAfter('=')
                            else args.getOrNull(index++) ?: throw IllegalArgumentException("$name 缺少值")
                        require(value.isNotBlank() && !value.startsWith("--")) { "$name 缺少值" }
                        options[name] = value
                    }
                    else -> throw IllegalArgumentException("僅支援 --username、--role、--password-stdin；不接受命令列密碼")
                }
            }
            return AccountArgs(options, stdin)
        }
    }
}

/** 獨立入口，避免 CLI 啟動 HTTP 服務。 */
object AccountCommand {
    @JvmStatic fun main(args: Array<String>) {
        try {
            val parsed = AccountArgs.parse(args)
            val options = parsed.options
            val stdin = parsed.passwordStdin
            val console = System.console()
            require(stdin || console != null) { "互動模式需終端機，或使用 --password-stdin" }
            val reader = if (stdin) System.`in`.bufferedReader() else null
            // stdin 模式絕不改走終端提問（JDK 22+ 的 System.console() 在重新導向時仍可能非 null）。
            val username = options["--username"] ?: if (stdin) throw IllegalArgumentException("stdin 模式需 --username")
                else console!!.readLine("帳號：")
            val role = options["--role"] ?: if (stdin) throw IllegalArgumentException("stdin 模式需 --role")
                else console!!.readLine("角色（MANAGER 店長／STAFF 店員）：")
            val password = if (stdin) requireNotNull(reader!!.readLine()) { "標準輸入沒有密碼" }.toCharArray() else console!!.readPassword("密碼：")
            val confirmation = if (stdin) password.copyOf() else console!!.readPassword("再次輸入密碼：")
            try {
                SpringApplicationBuilder(MiniMarketApplication::class.java).web(WebApplicationType.NONE)
                    .profiles("account-cli").logStartupInfo(false).run().use {
                        it.getBean(Accounts::class.java).create(username, role, password, confirmation)
                    }
            } finally { password.fill('\u0000'); confirmation.fill('\u0000') }
            println("帳號建立成功")
        } catch (error: IllegalArgumentException) {
            System.err.println(error.message)
            kotlin.system.exitProcess(1)
        }
    }
}
