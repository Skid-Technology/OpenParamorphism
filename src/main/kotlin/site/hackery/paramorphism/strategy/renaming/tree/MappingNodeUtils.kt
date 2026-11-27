package site.hackery.paramorphism.strategy.renaming.tree

object MappingNodeUtils {
    fun findNode(root: MappingNode, internalName: String): MappingNode? {
        var current: MappingNode? = root
        for (segment in internalName.split('/', '$')) {
            current = current?.children?.get(segment) ?: return null
        }
        return current
    }

    fun internalName(node: MappingNode): String {
        val builder = StringBuilder()
        var current: MappingNode? = node
        while (current != null) {
            val parent = current.parent
            val part = StringBuilder()
            if (parent != null && parent.kind == MappingElementKind.CLASS) {
                part.append('$')
            }
            part.append(current.name)
            if (parent != null && current.kind == MappingElementKind.PACKAGE) {
                part.append('/')
            }
            builder.insert(0, part.toString())
            current = parent
        }
        return builder.toString()
    }
}
