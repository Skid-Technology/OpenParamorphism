package site.hackery.paramorphism.strategy.renaming.assignment

import org.objectweb.asm.Opcodes
import site.hackery.paramorphism.config.ConfigFlags
import site.hackery.paramorphism.strategy.renaming.tree.MappingNodeUtils
import site.hackery.paramorphism.strategy.renaming.tree.MappingTree
import site.hackery.paramorphism.util.ReservedMembers
import site.hackery.paramorphism.util.context.ObfuscationContext

object FieldIndexAssignment {
    fun assignFieldIndices(mappingTree: MappingTree, context: ObfuscationContext) {
        val allocator = ScopedIndexAllocator()
        val flags = context.getService(ConfigFlags::class.java)
        val retainEnumFieldNames = flags["retain_enum_field_names"] ?: false

        for (fieldMapping in mappingTree.fields) {
            val ownerName = MappingNodeUtils.internalName(fieldMapping.parent!!)
            val ownerClass = context.classes.get(ownerName)!!
            val (fieldName, fieldDesc) = fieldMapping.name.split(" ")

            val keepOriginal = (retainEnumFieldNames && (ownerClass.access and Opcodes.ACC_ENUM) != 0) ||
                ReservedMembers.isReservedField(ownerClass, fieldName, fieldDesc)

            fieldMapping.index = if (keepOriginal) -1 else allocator.allocate("")
        }
    }
}
