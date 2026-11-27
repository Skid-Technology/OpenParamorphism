package site.hackery.paramorphism.util.hierarchy

class ClassHierarchyNode(
    val name: String,
    val methodSignatures: Array<String>,
    val fieldSignatures: Array<String>,
    val superClass: ClassHierarchyNode?,
    val interfaces: Array<ClassHierarchyNode>
)
