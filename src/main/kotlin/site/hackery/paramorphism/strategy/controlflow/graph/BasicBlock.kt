package site.hackery.paramorphism.strategy.controlflow.graph

import org.objectweb.asm.tree.AbstractInsnNode

class BasicBlock(
    val firstInstruction: AbstractInsnNode,
    val lastInstruction: AbstractInsnNode
) {
    val successors: MutableList<BasicBlock> = ArrayList()
}
