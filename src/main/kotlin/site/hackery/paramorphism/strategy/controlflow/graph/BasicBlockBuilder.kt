package site.hackery.paramorphism.strategy.controlflow.graph

import org.objectweb.asm.tree.AbstractInsnNode

internal class BasicBlockBuilder {
    var firstIndex: Int? = null
    var lastIndex: Int? = null
    val successorInstructions: MutableList<AbstractInsnNode> = ArrayList()
}
