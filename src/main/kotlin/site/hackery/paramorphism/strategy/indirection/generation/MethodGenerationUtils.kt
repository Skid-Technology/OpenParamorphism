@file:JvmName("MethodGenerationUtils")

package site.hackery.paramorphism.strategy.indirection.generation

import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type
import org.objectweb.asm.tree.AbstractInsnNode
import org.objectweb.asm.tree.InsnList
import org.objectweb.asm.tree.InsnNode
import org.objectweb.asm.tree.MethodNode
import org.objectweb.asm.tree.VarInsnNode
import site.hackery.paramorphism.strategy.renaming.tree.MappingElementKind
import site.hackery.paramorphism.util.context.ObfuscationContext
import java.util.Random

private val loadOpcodes = mapOf(
    'B' to Opcodes.ILOAD,
    'C' to Opcodes.ILOAD,
    'D' to Opcodes.DLOAD,
    'F' to Opcodes.FLOAD,
    'I' to Opcodes.ILOAD,
    'J' to Opcodes.LLOAD,
    ';' to Opcodes.ALOAD,
    'S' to Opcodes.ILOAD,
    'Z' to Opcodes.ILOAD
)

private val returnOpcodes = mapOf(
    'B' to Opcodes.IRETURN,
    'C' to Opcodes.IRETURN,
    'D' to Opcodes.DRETURN,
    'F' to Opcodes.FRETURN,
    'I' to Opcodes.IRETURN,
    'J' to Opcodes.LRETURN,
    ';' to Opcodes.ARETURN,
    'S' to Opcodes.IRETURN,
    'V' to Opcodes.RETURN,
    'Z' to Opcodes.IRETURN
)

fun wrapperDescriptor(opcode: Int, owner: String, descriptor: String): String {
    if (opcode == Opcodes.INVOKESTATIC) {
        return descriptor
    }
    return Type.getMethodDescriptor(
        Type.getReturnType(descriptor),
        Type.getObjectType(owner),
        *Type.getArgumentTypes(descriptor)
    )
}

fun loadArguments(methodNode: MethodNode): InsnList =
    loadArguments(methodNode.desc, if ((methodNode.access and Opcodes.ACC_STATIC) != 0) 0 else 1)

fun loadArguments(descriptor: String, initialIndex: Int = 0): InsnList {
    val insns = InsnList()
    var slotOffset = 0
    for (argType in Type.getArgumentTypes(descriptor)) {
        val typeDesc = argType.descriptor
        val opcode = if (typeDesc.first() == '[') {
            Opcodes.ALOAD
        } else {
            loadOpcodes.getOrDefault(typeDesc.last(), Opcodes.ALOAD)
        }
        insns.add(VarInsnNode(opcode, slotOffset + initialIndex))
        slotOffset += if (opcode == Opcodes.DLOAD || opcode == Opcodes.LLOAD) 2 else 1
    }
    return insns
}

fun returnInstruction(methodNode: MethodNode): AbstractInsnNode =
    returnInstruction(methodNode.desc)

fun returnInstruction(descriptor: String): AbstractInsnNode {
    val returnDesc = Type.getReturnType(descriptor).descriptor
    val opcode = if (returnDesc.first() == '[') {
        Opcodes.ARETURN
    } else {
        returnOpcodes.getOrDefault(descriptor.last(), Opcodes.ARETURN)
    }
    return InsnNode(opcode)
}

internal fun buildIndirectionPackagePrefix(
    context: ObfuscationContext,
    random: Random,
    rootPackageIndex: Int
): String {
    val nameGenerator = context.nameGenerator
    val prefixBuilder = StringBuilder()
    prefixBuilder.append(nameGenerator.generateName(0, rootPackageIndex, MappingElementKind.PACKAGE))
    prefixBuilder.append('/')

    var slashCount = 0
    var classCount = 0
    for (className in context.classes.names()) {
        slashCount += className.count { it == '/' }
        classCount++
    }

    val avgDepth = if (classCount > 0) slashCount / classCount else 0
    for (generation in 1..avgDepth) {
        prefixBuilder.append(nameGenerator.generateName(generation, random.nextInt(avgDepth * 10), MappingElementKind.PACKAGE))
        prefixBuilder.append('/')
    }
    return prefixBuilder.toString()
}
