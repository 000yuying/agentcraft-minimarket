package tw.agentcraft.minimarket

import org.springframework.boot.fromApplication
import org.springframework.boot.with


fun main(args: Array<String>) {
	fromApplication<MiniMarketApplication>().with(TestcontainersConfiguration::class).run(*args)
}
