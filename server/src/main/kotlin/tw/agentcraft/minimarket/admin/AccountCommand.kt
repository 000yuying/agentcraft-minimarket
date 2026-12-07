package tw.agentcraft.minimarket.admin

import org.springframework.boot.WebApplicationType
import org.springframework.boot.builder.SpringApplicationBuilder
import tw.agentcraft.minimarket.MiniMarketApplication

/** 獨立入口，避免 CLI 啟動 HTTP 服務。 */
object AccountCommand {
    @JvmStatic fun main(args: Array<String>) {
        try {
            val options = mutableMapOf<String, String>()
            var index = 0
            var stdin = false
            while (index < args.size) {
                when (val option = args[index++]) {
                    "--password-stdin" -> stdin = true
                    "--username", "--role" -> {
                        require(index < args.size && option !in options) { "參數無效" }
                        options[option] = args[index++]
                    }
                    else -> throw IllegalArgumentException("僅支援 --username、--role、--password-stdin；不接受命令列密碼")
                }
            }
            val console = System.console()
            require(stdin || console != null) { "互動模式需終端機，或使用 --password-stdin" }
            val reader = if (stdin) System.`in`.bufferedReader() else null
            val username = options["--username"] ?: console?.readLine("帳號：")
                ?: throw IllegalArgumentException("stdin 模式需 --username")
            val role = options["--role"] ?: console?.readLine("角色（MANAGER 店長／STAFF 店員）：")
                ?: throw IllegalArgumentException("stdin 模式需 --role")
            val password = if (stdin) requireNotNull(reader!!.readLine()).toCharArray() else console!!.readPassword("密碼：")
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
