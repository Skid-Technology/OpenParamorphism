package site.hackery.paramorphism.resources.views

import org.objectweb.asm.ClassReader
import org.objectweb.asm.tree.ClassNode
import site.hackery.paramorphism.resources.ClassSet
import site.hackery.paramorphism.resources.ResourceSet

class ResourceBackedClassSet(
    private val resources: ResourceSet,
    private val classReaderFlags: Int = ClassReader.EXPAND_FRAMES
) : ClassSet {
    override fun get(name: String): ClassNode? =
        resources.get("$name.class")?.let { readClass(it.getBytes()) }

    override fun put(name: String, classNode: ClassNode) {
        throw UnsupportedOperationException()
    }

    override fun contains(name: String): Boolean = resources.contains("$name.class")

    override fun entries(): Sequence<Pair<String, ClassNode>> =
        resources.entries()
            .filter { (name, _) -> name.endsWith(".class") }
            .map { (name, resource) -> name.dropLast(".class".length) to readClass(resource.getBytes()) }

    override fun names(): Sequence<String> =
        resources.entries()
            .filter { (name, _) -> name.endsWith(".class") }
            .map { (name, _) -> name.dropLast(".class".length) }

    override fun close() {
        resources.close()
    }

    private fun readClass(bytes: ByteArray): ClassNode =
        ClassNode().also { ClassReader(bytes).accept(it, classReaderFlags) }
}
