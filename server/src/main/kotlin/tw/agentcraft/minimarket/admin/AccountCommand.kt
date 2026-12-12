package tw.agentcraft.minimarket.admin

import org.springframework.boot.WebApplicationType
import org.springframework.boot.builder.SpringApplicationBuilder
import tw.agentcraft.minimarket.MiniMarketApplication

/** 建帳參數；旗標可放在任意位置，值可用「--key value」或「--key=value」。 */
data class AccountArgs(val options: Map<String, String>, val passwordStdin: Boolean, val seedDemo: Boolean = false) {
    companion object {
        private val valued = setOf("--username", "--role")
        fun parse(args: Array<String>): AccountArgs {
            val options = mutableMapOf<String, String>()
            var stdin = false
            var seed = false
            var index = 0
            while (index < args.size) {
                val arg = args[index++]
                val name = arg.substringBefore('=')
                when {
                    arg == "--password-stdin" -> stdin = true
                    arg == "--seed-demo" -> seed = true
                    name in valued -> {
                        require(name !in options) { "參數重複：$name" }
                        val value = if (arg.contains('=')) arg.substringAfter('=')
                            else args.getOrNull(index++) ?: throw IllegalArgumentException("$name 缺少值")
                        require(value.isNotBlank() && !value.startsWith("--")) { "$name 缺少值" }
                        options[name] = value
                    }
                    else -> throw IllegalArgumentException("僅支援 --seed-demo、--username、--role、--password-stdin；不接受命令列密碼")
                }
            }
            require(!seed || (!stdin && options.isEmpty())) { "--seed-demo 不可搭配其他參數" }
            return AccountArgs(options, stdin, seed)
        }
    }
}

/** 獨立入口，避免 CLI 啟動 HTTP 服務。 */
object AccountCommand {
    @JvmStatic fun main(args: Array<String>) {
        try {
            val parsed = AccountArgs.parse(args)
            if (parsed.seedDemo) {
                val password = DemoAccount.password(System.getenv() + System.getProperties().stringPropertyNames().filter { it != "MINI_DEMO_PASSWORD" }.associateWith { System.getProperty(it) })
                try {
                    SpringApplicationBuilder(MiniMarketApplication::class.java).web(WebApplicationType.NONE)
                        .profiles("account-cli").logStartupInfo(false)
                        .initializers(org.springframework.context.ApplicationContextInitializer<org.springframework.context.ConfigurableApplicationContext> { context ->
                            val environment = context.environment
                            DemoAccount.password(mapOf(
                                "APP_ENV" to environment.getProperty("APP_ENV", ""),
                                "app.env" to environment.getProperty("app.env", ""),
                                "SPRING_PROFILES_ACTIVE" to environment.activeProfiles.joinToString(","),
                                "spring.datasource.url" to environment.getProperty("spring.datasource.url", ""),
                                "MINI_DEMO_PASSWORD" to System.getenv("MINI_DEMO_PASSWORD").orEmpty()
                            )).fill('\u0000')
                        }).run().use {
                            it.getBean(Accounts::class.java).seedDemo(password)
                        }
                } finally { password.fill('\u0000') }
                println("示範店長帳號 manager@test.com 已建立或更新")
                return
            }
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

/** 在啟動 Spring／Migration 前檢查，直接啟動 JAR 亦適用。 */
object DemoAccount {
    fun password(env: Map<String, String>): CharArray {
        val production = listOf("APP_ENV", "app.env", "SPRING_PROFILES_ACTIVE", "spring.profiles.active",
            "SPRING_PROFILES_INCLUDE", "spring.profiles.include").any { key ->
            env[key].orEmpty().split(',', ' ').any { it.lowercase() in setOf("production", "prod") }
        }
        require(!production) { "正式環境禁止建立示範帳號" }
        val url = env["spring.datasource.url"] ?: env["DATABASE_URL"].orEmpty()
        require(url.matches(Regex("jdbc:postgresql://(localhost|127\\.0\\.0\\.1)(:[0-9]+)?/(agentcraft_mini_s004_preview|agentcraft_mini_s006_preview|agentcraft_mini_s004_test)"))) { "僅允許 MiniMarket 本機專用預覽或測試資料庫" }
        val password = env["MINI_DEMO_PASSWORD"]
        require(!password.isNullOrBlank()) { "請先設定 MINI_DEMO_PASSWORD 環境變數" }
        return password.toCharArray()
    }
}
