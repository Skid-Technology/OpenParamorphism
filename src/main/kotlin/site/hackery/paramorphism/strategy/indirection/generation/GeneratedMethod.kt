package site.hackery.paramorphism.strategy.indirection.generation

import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.MethodNode

class GeneratedMethod(
    val callOwner: String,
    val name: String,
    val descriptor: String,
    val methodNode: MethodNode,
    val bodyOwner: ClassNode
)
