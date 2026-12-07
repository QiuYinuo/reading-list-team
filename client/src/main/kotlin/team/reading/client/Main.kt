package team.reading.client

import kotlinx.coroutines.runBlocking
import kotlin.system.exitProcess

fun main(args: Array<String>) {
    val result = runBlocking { runCli(args.toList()) }
    if (result.output.isNotEmpty()) println(result.output)
    if (result.error.isNotEmpty()) System.err.println(result.error)
    exitProcess(result.exitCode)
}
