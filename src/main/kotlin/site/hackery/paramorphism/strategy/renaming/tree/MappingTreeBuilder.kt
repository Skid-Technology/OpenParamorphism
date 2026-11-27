package site.hackery.paramorphism.strategy.renaming.tree

import site.hackery.paramorphism.resources.ClassSet
import site.hackery.paramorphism.util.context.ObfuscationContext

object MappingTreeBuilder {
    fun buildTree(classes: ClassSet, context: ObfuscationContext): MappingTree {
        val root = MappingNode("", MappingElementKind.PACKAGE, null)
        val classNodes = ArrayList<MappingNode>()
        val methodNodes = ArrayList<MappingNode>()
        val fieldNodes = ArrayList<MappingNode>()

        for ((name, classNode) in classes.entries()) {
            val matchesMasks = context.globalMask.matches(name) &&
                (context.localMask?.matches(name) ?: true)
            if (!matchesMasks) {
                continue
            }

            val classMapping = addClassPath(root, classNode.name)
            classNodes.add(classMapping)

            for (method in classNode.methods) {
                methodNodes.add(classMapping.addChild("${method.name} ${method.desc}", MappingElementKind.METHOD))
            }
            for (field in classNode.fields) {
                fieldNodes.add(classMapping.addChild("${field.name} ${field.desc}", MappingElementKind.FIELD))
            }
        }

        return MappingTree(root, classNodes, methodNodes, fieldNodes)
    }

    private fun addClassPath(root: MappingNode, internalName: String): MappingNode {
        val segments = internalName.split('/')
        var current = root
        for ((index, segment) in segments.withIndex()) {
            val innerParts = segment.split('$')
            if (innerParts.size > 1) {
                for (innerPart in innerParts) {
                    current = getOrCreateChild(current, innerPart, MappingElementKind.CLASS)
                }
            } else {
                val kind = if (index == segments.lastIndex) MappingElementKind.CLASS else MappingElementKind.PACKAGE
                current = getOrCreateChild(current, segment, kind)
            }
        }
        return current
    }

    private fun getOrCreateChild(parent: MappingNode, name: String, kind: MappingElementKind): MappingNode =
        parent.children[name] ?: parent.addChild(name, kind)
}
