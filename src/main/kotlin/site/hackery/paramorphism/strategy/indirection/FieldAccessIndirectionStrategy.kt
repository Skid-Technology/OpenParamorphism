package site.hackery.paramorphism.strategy.indirection

import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.FieldInsnNode
import org.objectweb.asm.tree.MethodInsnNode
import site.hackery.paramorphism.strategy.Strategy
import site.hackery.paramorphism.strategy.indirection.generation.GeneratedMethod
import site.hackery.paramorphism.strategy.indirection.generation.GeneratedMethodFactory
import site.hackery.paramorphism.strategy.indirection.generation.buildIndirectionPackagePrefix
import site.hackery.paramorphism.strategy.indirection.generation.impl.PackedMethodGenerator
import site.hackery.paramorphism.strategy.indirection.generation.loadArguments
import site.hackery.paramorphism.strategy.indirection.generation.returnInstruction
import site.hackery.paramorphism.util.context.ObfuscationContext
import java.util.Random

class FieldAccessIndirectionStrategy(private val random: Random) : Strategy {
    override val name: String = "Field Access Indirection"

    private lateinit var packagePrefix: String
    private lateinit var methodFactory: GeneratedMethodFactory
    private val fieldWrappers = LinkedHashMap<String, GeneratedMethod>()

    override fun initialize(context: ObfuscationContext) {
        packagePrefix = buildIndirectionPackagePrefix(context, random, rootPackageIndex = 2)
        methodFactory = PackedMethodGenerator(packagePrefix, context.nameGenerator, random)
        methodFactory.initialize(context.classes, context.resources)
    }

    override fun transform(classNode: ClassNode, context: ObfuscationContext): ClassNode {
        val lookupClass: (String) -> ClassNode? = { name ->
            if (context.classes.contains(name)) context.classes.get(name) else context.libraries.get(name)
        }

        for (method in classNode.methods) {
            for (insn in method.instructions.toArray()) {
                if (insn !is FieldInsnNode) {
                    continue
                }
                if (context.classes.get(insn.owner) != null) {
                    continue
                }
                val ownerClass = context.libraries.get(insn.owner) ?: continue
                val fieldAccess = findField(lookupClass, ownerClass, insn.name, insn.desc)?.access
                if ((ownerClass.access and Opcodes.ACC_PUBLIC) == 0) {
                    continue
                }
                if (fieldAccess != null && (fieldAccess and Opcodes.ACC_PUBLIC) == 0) {
                    continue
                }

                val isInstance = insn.opcode != Opcodes.GETSTATIC && insn.opcode != Opcodes.PUTSTATIC
                val isGet = insn.opcode == Opcodes.GETSTATIC || insn.opcode == Opcodes.GETFIELD
                val cacheKey = "${if (isGet) "get" else "set"} ${insn.owner} ${insn.name} ${insn.desc}"

                val wrapper = fieldWrappers.getOrPut(cacheKey) {
                    val descriptor = when {
                        isInstance && isGet -> "(L${insn.owner};)${insn.desc}"
                        !isInstance && isGet -> "()${insn.desc}"
                        isInstance && !isGet -> "(L${insn.owner};${insn.desc})V"
                        else -> "(${insn.desc})V"
                    }
                    methodFactory.createMethod(descriptor).also { generated ->
                        generated.methodNode.instructions.apply {
                            add(loadArguments(generated.methodNode))
                            add(FieldInsnNode(insn.opcode, insn.owner, insn.name, insn.desc))
                            add(returnInstruction(generated.methodNode))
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

        return super.transform(classNode, context)
    }

    override fun finish(context: ObfuscationContext) {
        methodFactory.finish()
    }
}
