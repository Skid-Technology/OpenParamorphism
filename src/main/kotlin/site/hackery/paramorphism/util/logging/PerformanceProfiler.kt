package site.hackery.paramorphism.util.logging

import java.util.Stack

object PerformanceProfiler {
    val phaseStartTimes = Stack<Long>()
    val phaseNames = Stack<String>()
    val sectionTimings = Stack<MutableMap<String, Long>>()
    val activeSections = Stack<String?>()
    val sectionStartTimes = Stack<Long>()

    fun beginPhase(phaseName: String) {
        phaseStartTimes.push(System.nanoTime())
        phaseNames.push(phaseName)
        if (Logger.verbosity >= LogLevel.PERFORMANCE.ordinal) {
            Logger.log(LogLevel.PERFORMANCE, "${" ".repeat(phaseNames.size)}$phaseName...")
        } else {
            val depth = phaseNames.size
            if (depth < 3) {
                Logger.log(LogLevel.INFO, "${"=".repeat(depth)}> $phaseName")
            }
        }
    }

    fun endPhase(): Double {
        val elapsedMillis = (System.nanoTime() - phaseStartTimes.pop()) * 1.0E-6
        Logger.log(
            LogLevel.PERFORMANCE,
            "${" ".repeat(phaseNames.size)}Took ${"%.1f".format(elapsedMillis)}ms"
        )
        phaseNames.pop()
        return elapsedMillis
    }

    inline fun <R> measurePhase(phaseName: String, block: () -> R): R {
        beginPhase(phaseName)
        val result = block()
        endPhase()
        return result
    }

    inline fun <R> measureSections(block: () -> R): R {
        sectionTimings.push(LinkedHashMap())
        activeSections.push(null)
        val result = block()
        val timings = sectionTimings.pop()
        val lastSection = activeSections.pop()
        if (lastSection != null) {
            val sectionStart = sectionStartTimes.pop()
            timings.compute(lastSection) { _, existing ->
                (existing ?: 0L) + System.nanoTime() - sectionStart
            }
        }
        Logger.log(LogLevel.PERFORMANCE, "${" ".repeat(phaseNames.size + 1)}Summary:")
        for ((section, durationNanos) in timings) {
            val durationMillis = durationNanos * 1.0E-6
            Logger.log(
                LogLevel.PERFORMANCE,
                "${" ".repeat(phaseNames.size + 2)}$section took ${"%.3f".format(durationMillis)}ms"
            )
        }
        return result
    }

    fun switchSection(sectionName: String) {
        val previous = activeSections.pop()
        activeSections.push(sectionName)
        if (previous != sectionName) {
            if (previous != null) {
                val sectionStart = sectionStartTimes.pop()
                sectionTimings.peek().compute(previous) { _, existing ->
                    (existing ?: 0L) + System.nanoTime() - sectionStart
                }
            }
            sectionStartTimes.push(System.nanoTime())
        }
    }
}
