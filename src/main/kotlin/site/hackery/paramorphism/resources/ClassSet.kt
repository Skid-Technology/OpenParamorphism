package site.hackery.paramorphism.resources

import org.objectweb.asm.tree.ClassNode
import java.io.Closeable

interface ClassSet : Closeable {
    fun get(name: String): ClassNode?

    fun put(name: String, classNode: ClassNode)

    fun contains(name: String): Boolean

    fun entries(): Sequence<Pair<String, ClassNode>>

    fun names(): Sequence<String>
}
