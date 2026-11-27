package site.hackery.paramorphism.strategy.renaming.lambda

import org.objectweb.asm.Type
import org.objectweb.asm.tree.InvokeDynamicInsnNode
import site.hackery.paramorphism.resources.ClassSet
import site.hackery.paramorphism.strategy.renaming.tree.MappingNode
import site.hackery.paramorphism.strategy.renaming.tree.MappingNodeUtils
import site.hackery.paramorphism.strategy.renaming.tree.MappingTree
import site.hackery.paramorphism.util.hierarchy.ClassHierarchyNode

object LambdaMappingUtils {
    fun collectLambdaMappings(
        mappingTree: MappingTree,
        classes: ClassSet,
        hierarchy: Map<String, ClassHierarchyNode>
    ): Map<String, MappingNode> {
        val mappings = LinkedHashMap<String, MappingNode>()
        for (indy in invokeDynamicInstructions(classes)) {
            if (indy.bsm.owner == "java/lang/invoke/LambdaMetafactory" && indy.bsm.name == "metafactory") {
                val samMethodName = indy.name
                val samMethodDesc = indy.bsmArgs[0].toString()
                val functionalInterface = Type.getReturnType(indy.desc).internalName
                val hierarchyNode = hierarchy[functionalInterface] ?: continue
                val classMapping = MappingNodeUtils.findNode(mappingTree.root, hierarchyNode.name) ?: continue
                val methodMapping = classMapping.children["$samMethodName $samMethodDesc"] ?: continue
                mappings["${indy.name} ${indy.desc}"] = methodMapping
            }
        }
        return mappings
    }

    private fun invokeDynamicInstructions(classes: ClassSet): Sequence<InvokeDynamicInsnNode> =
        classes.entries()
            .map { (_, classNode) -> classNode }
            .flatMap { it.methods.asSequence() }
            .flatMap { it.instructions.iterator().asSequence() }
            .filterIsInstance<InvokeDynamicInsnNode>()
}
