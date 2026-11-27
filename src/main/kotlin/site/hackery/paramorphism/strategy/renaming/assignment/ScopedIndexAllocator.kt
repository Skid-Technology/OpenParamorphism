package site.hackery.paramorphism.strategy.renaming.assignment

import java.util.Stack

class ScopedIndexAllocator {
    private val nextIndices = LinkedHashMap<String, Int>()
    private val reusableIndices = LinkedHashMap<String, Stack<Int>>()
    private val reservedIndices = LinkedHashMap<String, MutableSet<Int>>()

    fun allocate(scope: String): Int {
        var next = nextIndices.getOrPut(scope) { 0 }
        val reusable = reusableIndices.getOrPut(scope) { Stack() }
        val reserved = reservedIndices.getOrPut(scope) { LinkedHashSet() }

        var candidate: Int
        do {
            candidate = if (reusable.isNotEmpty() && reusable.peek() <= next) {
                reusable.pop()
            } else {
                next++
            }
            nextIndices[scope] = next
        } while (reserved.contains(candidate))

        return candidate
    }

    fun release(scope: String, index: Int) {
        reusableIndices.getOrPut(scope) { Stack() }.push(index)
    }

    fun reserve(scope: String, index: Int) {
        reservedIndices.getOrPut(scope) { LinkedHashSet() }.add(index)
    }
}
