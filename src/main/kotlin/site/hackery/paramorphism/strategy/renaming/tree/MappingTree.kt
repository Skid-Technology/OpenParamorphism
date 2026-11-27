package site.hackery.paramorphism.strategy.renaming.tree

class MappingTree(
    val root: MappingNode,
    val classes: List<MappingNode>,
    val methods: List<MappingNode>,
    val fields: List<MappingNode>
)
