@file:JvmName("ParamorphismMain")

package site.hackery.paramorphism

import com.fasterxml.jackson.core.JsonParseException
import site.hackery.paramorphism.config.ParamorphismConfig
import site.hackery.paramorphism.update.UpdateCheckThread
import site.hackery.paramorphism.util.logging.LogLevel
import site.hackery.paramorphism.util.logging.Logger
import java.io.File
import java.io.InputStreamReader

const val VERSION: String = "1.3-beta-hotfix"

fun main(args: Array<String>) {
    val updateThread = UpdateCheckThread()
    updateThread.start()
    runCommandLine(args)
    updateThread.join()

    val updateInfo = updateThread.updateInformation ?: return
    val latestVersion = updateInfo.last()
    val currentIndex = updateInfo.indexOf(VERSION)
    if (currentIndex != -1 && currentIndex < updateInfo.lastIndex) {
        println()
        Logger.log(LogLevel.WARNING, "Your current version is outdated!")
        Logger.log(LogLevel.WARNING, "Your version: $VERSION, new version: $latestVersion")
        Logger.log(LogLevel.WARNING, "Download the new version at: https://paramorphism.serenity.enterprises/")
        if (System.getProperty("os.name").contains("Windows")) {
            print("\nPress return to exit...")
            InputStreamReader(System.`in`, Charsets.UTF_8).read()
        }
    }
}

private fun runCommandLine(args: Array<String>) {
    if (args.isEmpty()) {
        println("Usage:")
        println("\tparamorphism.jar [config]")
        return
    }
    val configFile = File(args.joinToString(" "))
    if (!configFile.exists()) {
        println("Config file was not found: ${configFile.absolutePath}")
        return
    }
    try {
        val config = ParamorphismConfig(configFile)
        ObfuscationPipeline.run(config)
    } catch (ex: JsonParseException) {
        System.err.println("There was an error parsing the configuration file:")
        System.err.println(ex.message)
    }
}
