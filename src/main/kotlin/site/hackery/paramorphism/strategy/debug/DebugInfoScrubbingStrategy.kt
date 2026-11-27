package site.hackery.paramorphism.strategy.debug

import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.LineNumberNode
import site.hackery.paramorphism.strategy.Strategy
import site.hackery.paramorphism.strategy.configurationKey
import site.hackery.paramorphism.util.context.ObfuscationContext
import java.util.Random

class DebugInfoScrubbingStrategy(val random: Random) : Strategy {
    override val name: String = "Debug Info Scrubbing"
    lateinit var localVariableName: String

    override fun initialize(context: ObfuscationContext) {
        localVariableName = context.config.getValue("${configurationKey()}.local_variable_name", String::class.java)
            ?: "v"
    }

    override fun transform(classNode: ClassNode, context: ObfuscationContext): ClassNode {
        classNode.sourceFile = ""
        classNode.sourceDebug = ""

        for (method in classNode.methods) {
            method.localVariables?.forEach { localVar ->
                localVar.name = localVariableName
            }
            for (insn in method.instructions) {
                if (insn is LineNumberNode) {
                    insn.line = random.nextInt(65335)
                }
            }
        }

        return super.transform(classNode, context)
    }
}
