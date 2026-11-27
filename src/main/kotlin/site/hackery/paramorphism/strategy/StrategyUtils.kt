@file:JvmName("StrategyUtils")

package site.hackery.paramorphism.strategy

fun Strategy.configurationKey(): String = buildString {
    for (ch in name) {
        if (ch == '-' || ch == ' ' || ch == '.') {
            append('_')
        } else {
            append(ch.lowercaseChar())
        }
    }
}
