package site.hackery.paramorphism.strategy.renaming.assignment

import site.hackery.paramorphism.strategy.renaming.tree.MappingNode
import site.hackery.paramorphism.strategy.renaming.tree.MappingNodeUtils
import site.hackery.paramorphism.strategy.renaming.tree.MappingTree
import site.hackery.paramorphism.util.ReservedMembers
import site.hackery.paramorphism.util.context.ObfuscationContext
import site.hackery.paramorphism.util.hierarchy.ClassHierarchyNode

object MethodIndexAssignment {
    fun assignMethodIndices(
        mappingTree: MappingTree,
        hierarchy: Map<String, ClassHierarchyNode>,
        context: ObfuscationContext
    ) {
        val signatureIndices = LinkedHashMap<String, Int>()
        val allocator = ScopedIndexAllocator()

        for (methodMapping in mappingTree.methods) {
            val ownerName = MappingNodeUtils.internalName(methodMapping.parent!!)
            val ownerClass = context.classes.get(ownerName)!!
            val (methodName, methodDesc) = methodMapping.name.split(" ")

            if (ReservedMembers.isReservedMethod(ownerClass, methodName, methodDesc)) {
                continue
            }

            val ancestors = declaringAncestors(methodMapping, hierarchy)
            val allAncestorsRemappable = ancestors.all { MappingNodeUtils.findNode(mappingTree.root, it.name) != null }
            if (!allAncestorsRemappable) {
                methodMapping.index = -1
            } else if (!signatureIndices.containsKey(methodMapping.name)) {
                val closeParen = methodDesc.lastIndexOf(')')
                val parameterScope = if (closeParen >= 0) methodDesc.substring(0, closeParen + 1) else ""
                signatureIndices[methodMapping.name] = allocator.allocate(parameterScope)
            }
        }

        for (methodMapping in mappingTree.methods) {
            if (methodMapping.index == null) {
                methodMapping.index = signatureIndices[methodMapping.name] ?: -1
            }
        }
    }

    private fun declaringAncestors(
        methodMapping: MappingNode,
        hierarchy: Map<String, ClassHierarchyNode>
    ): List<ClassHierarchyNode> {
        val ownerName = MappingNodeUtils.internalName(methodMapping.parent!!)
        val ownerNode = hierarchy.getValue(ownerName)
        val ancestors = ArrayList<ClassHierarchyNode>()

        fun visit(node: ClassHierarchyNode) {
            for (iface in node.interfaces) {
                if (iface.methodSignatures.contains(methodMapping.name)) {
                    ancestors.add(iface)
                }
                visit(iface)
            }
            node.superClass?.let { superNode ->
                if (superNode.methodSignatures.contains(methodMapping.name)) {
                    ancestors.add(superNode)
                }
                visit(superNode)
            }
        }

        visit(ownerNode)
        return ancestors
    }
}
