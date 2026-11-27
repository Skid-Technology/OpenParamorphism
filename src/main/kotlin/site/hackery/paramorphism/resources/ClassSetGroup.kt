package site.hackery.paramorphism.resources

import org.objectweb.asm.tree.ClassNode
import java.io.Closeable

class ClassSetGroup(val classSets: Array<ClassSet>) : Closeable {
    private val classSetIndices = LinkedHashMap<String, Int>()

    private fun findClassSet(name: String): ClassSet? {
        val cachedIndex = classSetIndices[name]
        if (cachedIndex != null) {
            return if (cachedIndex < 0) null else classSets[cachedIndex]
        }
        for (i in classSets.indices) {
            val classSet = classSets[i]
            if (classSet.contains(name)) {
                classSetIndices[name] = i
                return classSet
            }
        }
        classSetIndices[name] = -1
        return null
    }

    fun get(name: String): ClassNode? = findClassSet(name)?.get(name)

    fun contains(name: String): Boolean = findClassSet(name) != null

    fun entries(): Sequence<Pair<String, ClassNode>> =
        classSets.asSequence().flatMap { it.entries() }

    override fun close() {
        for (classSet in classSets) {
            runCatching { classSet.close() }
        }
    }
}
