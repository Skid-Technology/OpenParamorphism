package site.hackery.paramorphism.strategy.kotlin

import org.objectweb.asm.Type
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.LdcInsnNode
import org.objectweb.asm.tree.MethodInsnNode
import site.hackery.paramorphism.strategy.Strategy
import site.hackery.paramorphism.util.context.ObfuscationContext
import site.hackery.paramorphism.util.logging.LogLevel
import site.hackery.paramorphism.util.logging.Logger

class KotlinIntrinsicsConcealmentStrategy : Strategy {
    override val name: String = "Kotlin Intrinsics Concealment"

    override fun transform(classNode: ClassNode, context: ObfuscationContext): ClassNode {
        for (method in classNode.methods) {
            for ((index, insn) in method.instructions.iterator().withIndex()) {
                if (insn is MethodInsnNode &&
                    insn.owner == "kotlin/jvm/internal/Intrinsics" &&
                    insn.desc.contains("Ljava/lang/String;")
                ) {
                    val argTypes = Type.getArgumentTypes(insn.desc)
                    val lastStringArgIndex = argTypes.indices.reversed()
                        .firstOrNull { argTypes[it].internalName == "java/lang/String" }
                        ?: -1
                    val offsetFromEnd = argTypes.size - lastStringArgIndex
                    val targetIndex = index - offsetFromEnd
                    val targetInsn = if (targetIndex >= 0) method.instructions[targetIndex] else null
                    if (targetInsn is LdcInsnNode) {
                        targetInsn.cst = "[REDACTED]"
                    } else {
                        Logger.log(
                            LogLevel.WARNING,
                            "Kotlin Intrinsics Concealment: Estimated string constant load instruction was not 'LDC' - Is the Kotlin compiler being weird?"
                        )
                    }
                }
            }
        }
        return super.transform(classNode, context)
    }
}
