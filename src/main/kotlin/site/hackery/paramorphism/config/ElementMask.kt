package site.hackery.paramorphism.config

class ElementMask(
    private val includes: Array<String>,
    private val excludes: Array<String>
) {
    fun matches(target: String): Boolean {
        var matched = if (includes.isNotEmpty()) {
            includes.any { matchesPattern(it, target) }
        } else {
            true
        }
        if (excludes.any { matchesPattern(it, target) }) {
            matched = false
        }
        return matched
    }

    private fun matchesPattern(pattern: String, target: String): Boolean = when {
        pattern.last() == '/' -> target.startsWith(pattern)
        pattern.last() == '*' -> target.startsWith(pattern.substring(0, pattern.lastIndex))
        else -> pattern == target
    }
}
