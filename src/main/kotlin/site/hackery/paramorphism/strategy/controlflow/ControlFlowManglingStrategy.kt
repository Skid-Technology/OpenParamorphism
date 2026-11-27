package site.hackery.paramorphism.strategy.controlflow

import org.objectweb.asm.tree.ClassNode
import site.hackery.paramorphism.strategy.Strategy
import site.hackery.paramorphism.util.context.ObfuscationContext

class ControlFlowManglingStrategy : Strategy {
    override val name: String = "Control Flow Mangling"

    override fun transform(classNode: ClassNode, context: ObfuscationContext): ClassNode {
        TODO("Control flow mangling is not implemented in this version")
    }
}
