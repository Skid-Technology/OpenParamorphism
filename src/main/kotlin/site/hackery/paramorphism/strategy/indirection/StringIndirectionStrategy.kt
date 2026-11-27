package site.hackery.paramorphism.strategy.indirection

import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.InsnNode
import org.objectweb.asm.tree.LdcInsnNode
import org.objectweb.asm.tree.MethodInsnNode
import site.hackery.paramorphism.strategy.Strategy
import site.hackery.paramorphism.strategy.indirection.generation.GeneratedMethod
import site.hackery.paramorphism.strategy.indirection.generation.GeneratedMethodFactory
import site.hackery.paramorphism.strategy.indirection.generation.buildIndirectionPackagePrefix
import site.hackery.paramorphism.strategy.indirection.generation.impl.PackedMethodGenerator
import site.hackery.paramorphism.util.context.ObfuscationContext
import java.util.Random

class StringIndirectionStrategy(private val random: Random) : Strategy {
    override val name: String = "String Indirection"

    private lateinit var packagePrefix: String
    private lateinit var methodFactory: GeneratedMethodFactory
    private val stringMethods = LinkedHashMap<String, GeneratedMethod>()

    override fun initialize(context: ObfuscationContext) {
        packagePrefix = buildIndirectionPackagePrefix(context, random, rootPackageIndex = 1)
        methodFactory = PackedMethodGenerator(packagePrefix, context.nameGenerator, random)
        methodFactory.initialize(context.classes, context.resources)
    }

    override fun transform(classNode: ClassNode, context: ObfuscationContext): ClassNode {
        for (method in classNode.methods) {
            for (insn in method.instructions.toArray()) {
                if (insn is LdcInsnNode && insn.cst is String) {
                    val value = insn.cst as String
                    val wrapper = stringMethods.getOrPut(value) {
                        methodFactory.createMethod("()Ljava/lang/String;").also { generated ->
                            generated.methodNode.instructions.apply {
                                add(LdcInsnNode(value))
                                add(InsnNode(Opcodes.ARETURN))
                            }
                        }
                    }
                    method.instructions.insert(
                        insn,
                        MethodInsnNode(Opcodes.INVOKESTATIC, wrapper.callOwner, wrapper.name, wrapper.descriptor, false)
                    )
                    method.instructions.remove(insn)
                }
            }
        }

        return super.transform(classNode, context)
    }

    override fun finish(context: ObfuscationContext) {
        methodFactory.finish()
    }
}
