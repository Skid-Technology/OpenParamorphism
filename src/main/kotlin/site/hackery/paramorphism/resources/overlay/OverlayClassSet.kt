package site.hackery.paramorphism.resources.overlay

import org.objectweb.asm.tree.ClassNode
import site.hackery.paramorphism.resources.ClassSet

class OverlayClassSet(val parent: ClassSet?) : ClassSet {
    val overrides: MutableMap<String, ClassNode> = LinkedHashMap()

    override fun get(name: String): ClassNode? =
        if (overrides.containsKey(name)) overrides[name] else parent?.get(name)

    override fun put(name: String, classNode: ClassNode) {
        overrides[name] = classNode
    }

    override fun contains(name: String): Boolean =
        overrides.containsKey(name) || (parent?.contains(name) == true)

    override fun entries(): Sequence<Pair<String, ClassNode>> {
        val localEntries = overrides.entries.asSequence().map { it.key to it.value }
        val parentEntries = parent?.entries()?.filter { (name, _) -> !overrides.containsKey(name) } ?: emptySequence()
        return localEntries + parentEntries
    }

    override fun names(): Sequence<String> {
        val localNames = overrides.keys.asSequence()
        val parentNames = parent?.names()?.filter { !overrides.containsKey(it) } ?: emptySequence()
        return localNames + parentNames
    }

    override fun close() {
        parent?.close()
    }
}
