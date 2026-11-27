package site.hackery.paramorphism.strategy.indirection

import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.MethodInsnNode
import site.hackery.paramorphism.strategy.Strategy
import site.hackery.paramorphism.strategy.indirection.generation.GeneratedMethod
import site.hackery.paramorphism.strategy.indirection.generation.GeneratedMethodFactory
import site.hackery.paramorphism.strategy.indirection.generation.buildIndirectionPackagePrefix
import site.hackery.paramorphism.strategy.indirection.generation.impl.PackedMethodGenerator
import site.hackery.paramorphism.strategy.indirection.generation.loadArguments
import site.hackery.paramorphism.strategy.indirection.generation.returnInstruction
import site.hackery.paramorphism.strategy.indirection.generation.wrapperDescriptor
import site.hackery.paramorphism.util.context.ObfuscationContext
import java.util.Random

class MethodCallIndirectionStrategy(private val random: Random) : Strategy {
    override val name: String = "Method Call Indirection"

    private lateinit var packagePrefix: String
    private lateinit var methodFactory: GeneratedMethodFactory
    private val methodWrappers = LinkedHashMap<String, GeneratedMethod>()

    override fun initialize(context: ObfuscationContext) {
        packagePrefix = buildIndirectionPackagePrefix(context, random, rootPackageIndex = 0)
        methodFactory = PackedMethodGenerator(packagePrefix, context.nameGenerator, random)
        methodFactory.initialize(context.classes, context.resources)
    }

    override fun transform(classNode: ClassNode, context: ObfuscationContext): ClassNode {
        val lookupClass: (String) -> ClassNode? = { name ->
            if (context.classes.contains(name)) context.classes.get(name) else context.libraries.get(name)
        }

        for (method in classNode.methods) {
            for (insn in method.instructions.toArray()) {
                if (insn !is MethodInsnNode) {
                    continue
                }
                if (insn.name.first() == '<' || insn.opcode == Opcodes.INVOKESPECIAL) {
                    continue
                }
                if (context.classes.get(insn.owner) != null) {
                    continue
                }
                val ownerClass = context.libraries.get(insn.owner) ?: continue
                val methodAccess = findMethod(lookupClass, ownerClass, insn.name, insn.desc)?.access
                if ((ownerClass.access and Opcodes.ACC_PUBLIC) == 0) {
                    continue
                }
                if (methodAccess != null && (methodAccess and Opcodes.ACC_PUBLIC) == 0) {
                    continue
                }

                val cacheKey = "${insn.owner}#${insn.name}${insn.desc}"
                val wrapper = methodWrappers.getOrPut(cacheKey) {
                    val descriptor = wrapperDescriptor(insn.opcode, insn.owner, insn.desc)
                    methodFactory.createMethod(descriptor).also { generated ->
                        generated.methodNode.instructions.apply {
                            add(loadArguments(generated.methodNode))
                            add(MethodInsnNode(insn.opcode, insn.owner, insn.name, insn.desc, insn.itf))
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
