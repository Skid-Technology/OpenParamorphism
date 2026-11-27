package site.hackery.paramorphism.util.hierarchy

import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.ClassNode
import site.hackery.paramorphism.resources.ClassSet
import site.hackery.paramorphism.resources.ClassSetGroup
import site.hackery.paramorphism.util.logging.LogLevel
import site.hackery.paramorphism.util.logging.Logger

object ClassHierarchyBuilder {
    private val missingDependencies = LinkedHashSet<String>()

    fun buildHierarchy(classes: ClassSet, libraries: ClassSetGroup): Map<String, ClassHierarchyNode> {
        val hierarchy = LinkedHashMap<String, ClassHierarchyNode>()
        for (className in classes.names()) {
            buildNode(className, classes, libraries, hierarchy)
        }
        return hierarchy
    }

    private fun findClass(internalName: String, classes: ClassSet, libraries: ClassSetGroup): ClassNode? =
        if (classes.contains(internalName)) classes.get(internalName) else libraries.get(internalName)

    private fun buildNode(
        internalName: String,
        classes: ClassSet,
        libraries: ClassSetGroup,
        hierarchy: MutableMap<String, ClassHierarchyNode>
    ): ClassHierarchyNode? {
        hierarchy[internalName]?.let { return it }

        val classNode = findClass(internalName, classes, libraries)
        if (classNode == null) {
            if (missingDependencies.add(internalName)) {
                Logger.log(
                    LogLevel.WARNING,
                    "Could not find dependency class '$internalName' - Is there an unspecified library?"
                )
            }
            return null
        }

        val overridableFlagMask = Opcodes.ACC_PRIVATE or Opcodes.ACC_FINAL
        val methodSignatures = classNode.methods
            .filter { !it.name.startsWith("<") && (it.access and overridableFlagMask) == 0 }
            .map { "${it.name} ${it.desc}" }
            .toTypedArray()

        val fieldSignatures = classNode.fields
            .filter { (it.access and overridableFlagMask) == 0 }
            .map { "${it.name} ${it.desc}" }
            .toTypedArray()

        val superNode = classNode.superName?.let { buildNode(it, classes, libraries, hierarchy) }
        val interfaceNodes = classNode.interfaces
            ?.mapNotNull { buildNode(it, classes, libraries, hierarchy) }
            ?.toTypedArray()
            ?: emptyArray()

        val node = ClassHierarchyNode(
            classNode.name,
            methodSignatures,
            fieldSignatures,
            superNode,
            interfaceNodes
        )
        hierarchy[internalName] = node
        return node
    }
}
