package site.hackery.paramorphism.resources.masking

import org.objectweb.asm.tree.ClassNode
import site.hackery.paramorphism.config.ElementMask
import site.hackery.paramorphism.resources.ClassSet

class IncludedClassSet(
    private val mask: ElementMask,
    private val delegate: ClassSet
) : ClassSet {
    override fun get(name: String): ClassNode? =
        if (!mask.matches(name)) null else delegate.get(name)

    override fun put(name: String, classNode: ClassNode) {
        throw UnsupportedOperationException()
    }

    override fun contains(name: String): Boolean =
        mask.matches(name) && delegate.contains(name)

    override fun entries(): Sequence<Pair<String, ClassNode>> =
        delegate.entries().filter { (name, _) -> mask.matches(name) }

    override fun names(): Sequence<String> =
        delegate.names().filter { mask.matches(it) }

    override fun close() {
        delegate.close()
    }
}
