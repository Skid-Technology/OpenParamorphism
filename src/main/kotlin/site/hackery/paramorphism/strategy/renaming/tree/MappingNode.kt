package site.hackery.paramorphism.strategy.renaming.tree

class MappingNode(
    val name: String,
    val kind: MappingElementKind,
    val parent: MappingNode?
) {
    var index: Int? = null
    val children: MutableMap<String, MappingNode> = LinkedHashMap()

    val generation: Int by lazy {
        var depth = 0
        var current: MappingNode? = this
        while (current != null) {
            depth++
            current = current.parent
        }
        depth
    }

    fun addChild(name: String, kind: MappingElementKind): MappingNode {
        val child = MappingNode(name, kind, this)
        children[name] = child
        return child
    }

    fun getPath(): String {
        val builder = StringBuilder()
        var current: MappingNode? = this
        while (current != null) {
            builder.insert(0, current.name)
            if (current.parent?.parent != null) {
                builder.insert(0, '/')
            }
            current = current.parent
        }
        return builder.toString()
    }
}
