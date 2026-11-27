package site.hackery.paramorphism.strategy.renaming.assignment

import site.hackery.paramorphism.strategy.renaming.tree.MappingTree
import site.hackery.paramorphism.util.context.ObfuscationContext
import site.hackery.paramorphism.util.hierarchy.ClassHierarchyNode

object MappingIndexAssignment {
    fun assignIndices(
        mappingTree: MappingTree,
        hierarchy: Map<String, ClassHierarchyNode>,
        context: ObfuscationContext
    ) {
        ClassIndexAssignment.assignClassIndices(mappingTree.root, context)
        MethodIndexAssignment.assignMethodIndices(mappingTree, hierarchy, context)
        FieldIndexAssignment.assignFieldIndices(mappingTree, context)
    }
}
