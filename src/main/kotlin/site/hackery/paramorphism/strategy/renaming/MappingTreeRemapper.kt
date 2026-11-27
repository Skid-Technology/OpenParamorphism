package site.hackery.paramorphism.strategy.renaming

import org.objectweb.asm.commons.Remapper
import site.hackery.paramorphism.config.ElementMask
import site.hackery.paramorphism.strategy.renaming.tree.MappingElementKind
import site.hackery.paramorphism.strategy.renaming.tree.MappingNode
import site.hackery.paramorphism.strategy.renaming.tree.MappingNodeUtils
import site.hackery.paramorphism.strategy.renaming.tree.MappingTree
import site.hackery.paramorphism.util.context.ObfuscationContext
import site.hackery.paramorphism.util.hierarchy.ClassHierarchyNode
import site.hackery.paramorphism.util.naming.NameGenerator

class MappingTreeRemapper(
    val context: ObfuscationContext,
    val mappingTree: MappingTree,
    val nameGenerator: NameGenerator,
    val globalMask: ElementMask,
    val localMask: ElementMask?,
    val hierarchy: Map<String, ClassHierarchyNode>,
    val lambdaMappings: Map<String, MappingNode>,
    val mainClass: String? = null
) : Remapper() {
    private val methodSignaturesByClass: Map<String, List<String>> =
        context.classes.entries().associate { (name, classNode) ->
            name to classNode.methods.map { "${it.name}${it.desc}" }
        }

    fun shouldRename(internalName: String): Boolean =
        globalMask.matches(internalName) && (localMask?.matches(internalName) ?: true)

    override fun map(internalName: String): String {
        val node = MappingNodeUtils.findNode(mappingTree.root, internalName)
        if (node == null || !shouldRename(internalName)) {
            return super.map(internalName)
        }

        val mappedBuilder = StringBuilder()
        var current: MappingNode? = node
        while (current != null) {
            val parent = current.parent
            val segment = StringBuilder()
            if (parent != null && parent.kind == MappingElementKind.CLASS) {
                segment.append('$')
            }
            val generatedName = current.index?.let { idx ->
                nameGenerator.generateName(current.generation, idx, current.kind)
            } ?: current.name
            segment.append(generatedName)
            if (parent != null && current.kind == MappingElementKind.PACKAGE) {
                segment.append('/')
            }
            mappedBuilder.insert(0, segment.toString())
            current = parent
        }

        val mapped = mappedBuilder.toString()
        val inMainPackage = mainClass != null && packageName(internalName) == packageName(mainClass)
        return if (inMainPackage) mapped.replace("\u0000", "") else mapped
    }

    override fun mapMethodName(owner: String, name: String, descriptor: String): String {
        fun resolve(currentOwner: String): String? {
            val hierarchyNode = hierarchy[currentOwner]
            if (shouldRename(currentOwner)) {
                val methodMapping = MappingNodeUtils.findNode(mappingTree.root, currentOwner)
                    ?.children
                    ?.get("$name $descriptor")
                val index = methodMapping?.index
                if (index != null) {
                    val generated = nameGenerator.generateName(-1, index, MappingElementKind.METHOD)
                    if (generated != null) {
                        var candidate = generated
                        val existingSignatures = methodSignaturesByClass[currentOwner]
                        if (existingSignatures != null) {
                            while (existingSignatures.contains("$candidate$descriptor")) {
                                candidate = "_$candidate"
                            }
                        }
                        return candidate
                    }
                }
            }
            if (hierarchyNode != null) {
                hierarchyNode.superClass?.let { superClass ->
                    resolve(superClass.name)?.let { return it }
                }
                for (iface in hierarchyNode.interfaces) {
                    resolve(iface.name)?.let { return it }
                }
            }
            return null
        }

        return resolve(owner) ?: super.mapMethodName(owner, name, descriptor)
    }

    override fun mapFieldName(owner: String, name: String, descriptor: String): String {
        fun resolve(currentOwner: String): String? {
            val hierarchyNode = hierarchy[currentOwner]
            if (shouldRename(currentOwner)) {
                val fieldMapping = MappingNodeUtils.findNode(mappingTree.root, currentOwner)
                    ?.children
                    ?.get("$name $descriptor")
                val index = fieldMapping?.index
                if (index != null) {
                    val generated = nameGenerator.generateName(-1, index, MappingElementKind.FIELD)
                    if (generated != null) {
                        return generated
                    }
                }
            }
            if (hierarchyNode != null) {
                hierarchyNode.superClass?.let { superClass ->
                    resolve(superClass.name)?.let { return it }
                }
                for (iface in hierarchyNode.interfaces) {
                    resolve(iface.name)?.let { return it }
                }
            }
            return null
        }

        return resolve(owner) ?: super.mapFieldName(owner, name, descriptor)
    }

    override fun mapInvokeDynamicMethodName(name: String, descriptor: String): String {
        val mappedNode = lambdaMappings["$name $descriptor"] ?: return name
        val ownerPath = mappedNode.parent!!.getPath()
        val (samName, samDesc) = mappedNode.name.split(" ")
        return mapMethodName(ownerPath, samName, samDesc)
    }

    private fun packageName(internalName: String): String {
        val lastSlash = internalName.lastIndexOf('/')
        return if (lastSlash == -1) "" else internalName.substring(0, lastSlash)
    }
}
