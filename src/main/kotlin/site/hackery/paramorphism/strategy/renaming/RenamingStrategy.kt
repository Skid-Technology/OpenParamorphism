package site.hackery.paramorphism.strategy.renaming

import org.objectweb.asm.commons.ClassRemapper
import org.objectweb.asm.commons.Remapper
import org.objectweb.asm.tree.ClassNode
import site.hackery.paramorphism.strategy.Strategy
import site.hackery.paramorphism.strategy.renaming.assignment.MappingIndexAssignment
import site.hackery.paramorphism.strategy.renaming.lambda.LambdaMappingUtils
import site.hackery.paramorphism.strategy.renaming.tree.MappingTree
import site.hackery.paramorphism.strategy.renaming.tree.MappingTreeBuilder
import site.hackery.paramorphism.util.context.ObfuscationContext
import site.hackery.paramorphism.util.hierarchy.ClassHierarchyBuilder
import site.hackery.paramorphism.util.logging.PerformanceProfiler
import java.util.jar.Attributes

class RenamingStrategy : Strategy {
    override val name: String = "Remapper"

    private lateinit var mappingTree: MappingTree
    private lateinit var remapper: Remapper

    override fun runsOnExcludedClasses(): Boolean = true

    override fun initialize(context: ObfuscationContext) {
        mappingTree = PerformanceProfiler.measurePhase("Mapping Tree Generation") {
            MappingTreeBuilder.buildTree(context.classes, context)
        }
        val hierarchy = PerformanceProfiler.measurePhase("Build Hierarchy Map") {
            ClassHierarchyBuilder.buildHierarchy(context.classes, context.libraries)
        }
        PerformanceProfiler.measurePhase("Mapping Application") {
            MappingIndexAssignment.assignIndices(mappingTree, hierarchy, context)
        }
        val lambdaMappings = PerformanceProfiler.measurePhase("Invoke Dynamic") {
            LambdaMappingUtils.collectLambdaMappings(mappingTree, context.classes, hierarchy)
        }

        val redirectMain = context.config.getValue("remapper.redirect_main", Boolean::class.javaObjectType) ?: true
        val mainClassInternal = if (redirectMain) {
            (context.manifest.mainAttributes[Attributes.Name.MAIN_CLASS] as? String)?.replace('.', '/')
        } else {
            null
        }

        remapper = CachingRemapper(
            MappingTreeRemapper(
                context = context,
                mappingTree = mappingTree,
                nameGenerator = context.nameGenerator,
                globalMask = context.globalMask,
                localMask = context.localMask,
                hierarchy = hierarchy,
                lambdaMappings = lambdaMappings,
                mainClass = mainClassInternal
            )
        )
    }

    override fun transform(classNode: ClassNode, context: ObfuscationContext): ClassNode {
        val remappedNode = ClassNode()
        classNode.accept(ClassRemapper(remappedNode, remapper))

        val redirectMain = context.config.getValue("remapper.redirect_main", Boolean::class.javaObjectType) ?: true
        if (redirectMain) {
            val mainAttributes = context.manifest.mainAttributes
            val configuredMain = mainAttributes[Attributes.Name.MAIN_CLASS]
            if (configuredMain == classNode.name.replace('/', '.')) {
                mainAttributes[Attributes.Name.MAIN_CLASS] = remappedNode.name.replace('/', '.')
            }
        }

        return remappedNode
    }
}
