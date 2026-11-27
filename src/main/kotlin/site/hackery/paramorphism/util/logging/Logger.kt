package site.hackery.paramorphism.util.logging

import java.io.BufferedWriter
import java.io.FileDescriptor
import java.io.FileOutputStream
import java.io.OutputStreamWriter
import java.io.PrintWriter
import kotlin.concurrent.thread

object Logger {
    val writer: PrintWriter = PrintWriter(
        BufferedWriter(OutputStreamWriter(FileOutputStream(FileDescriptor.out), Charsets.UTF_8), 256)
    ).also { printWriter ->
        Runtime.getRuntime().addShutdownHook(thread(start = false) {
            printWriter.flush()
        })
    }

    var verbosity: Int = LogLevel.DEBUG.ordinal

    fun log(level: LogLevel, message: String, newLine: Boolean = true) {
        if (level.ordinal <= verbosity) {
            val formatted = "[${level.label}] $message"
            if (newLine) {
                writer.println(formatted)
            } else {
                writer.print(formatted)
            }
            writer.flush()
        }
    }

    fun log(message: String, newLine: Boolean = true) {
        log(LogLevel.INFO, message, newLine)
    }
}
