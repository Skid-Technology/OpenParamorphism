package site.hackery.paramorphism.strategy

import org.objectweb.asm.tree.ClassNode
import site.hackery.paramorphism.util.context.ObfuscationContext

interface Strategy {
    val name: String

    fun runsOnExcludedClasses(): Boolean = false

    fun initialize(context: ObfuscationContext) {
    }

    fun transform(classNode: ClassNode, context: ObfuscationContext): ClassNode = classNode

    fun finish(context: ObfuscationContext) {
    }
}
