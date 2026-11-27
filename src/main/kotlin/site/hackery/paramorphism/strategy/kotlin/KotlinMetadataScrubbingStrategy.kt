package site.hackery.paramorphism.strategy.kotlin

import org.objectweb.asm.tree.ClassNode
import site.hackery.paramorphism.strategy.Strategy
import site.hackery.paramorphism.util.context.ObfuscationContext

class KotlinMetadataScrubbingStrategy : Strategy {
    override val name: String = "Kotlin Metadata Scrubbing"

    override fun transform(classNode: ClassNode, context: ObfuscationContext): ClassNode {
        classNode.visibleAnnotations?.removeIf { it.desc == "Lkotlin/Metadata;" }
        return super.transform(classNode, context)
    }

    override fun finish(context: ObfuscationContext) {
        for (resourceName in context.resources.names().toList()) {
            if (resourceName.endsWith(".kotlin_module")) {
                context.resources.put(resourceName, null)
            }
        }
    }
}
