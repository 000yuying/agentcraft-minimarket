package tw.agentcraft.minimarket

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication

@SpringBootApplication
class MiniMarketApplication

fun main(args: Array<String>) {
	if (args.contentEquals(arrayOf("--reset-demo"))) {
        org.springframework.boot.builder.SpringApplicationBuilder(MiniMarketApplication::class.java)
            .web(org.springframework.boot.WebApplicationType.NONE).profiles("account-cli")
            .run().use { println(it.getBean(tw.agentcraft.minimarket.demo.DemoReset::class.java).reset()) }
    } else {
        require("--reset-demo" !in args) { "--reset-demo 不可搭配其他參數" }
        runApplication<MiniMarketApplication>(*args)
    }
}
