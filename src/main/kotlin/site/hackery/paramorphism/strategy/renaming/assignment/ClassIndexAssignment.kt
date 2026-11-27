package site.hackery.paramorphism.strategy.renaming.assignment

import org.objectweb.asm.Opcodes
import site.hackery.paramorphism.config.ConfigFlags
import site.hackery.paramorphism.strategy.renaming.tree.MappingElementKind
import site.hackery.paramorphism.strategy.renaming.tree.MappingNode
import site.hackery.paramorphism.strategy.renaming.tree.MappingNodeUtils
import site.hackery.paramorphism.util.context.ObfuscationContext

object ClassIndexAssignment {
    fun assignClassIndices(node: MappingNode, context: ObfuscationContext) {
        val flags = context.getService(ConfigFlags::class.java)
        val retainEnumNames = flags["retain_enum_simple_name"] ?: false
        var nextIndex = 0

        for (child in node.children.values) {
            if (child.kind != MappingElementKind.PACKAGE && child.kind != MappingElementKind.CLASS) {
                continue
            }
            if (retainEnumNames && child.kind == MappingElementKind.CLASS) {
                val classNode = context.classes.get(MappingNodeUtils.internalName(child))
                if (classNode != null && (classNode.access and Opcodes.ACC_ENUM) != 0) {
                    child.index = -1
                    continue
                }
            }
            child.index = nextIndex++
            assignClassIndices(child, context)
        }
    }
}
