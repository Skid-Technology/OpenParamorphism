package site.hackery.paramorphism.util.context

import site.hackery.paramorphism.config.ElementMask
import site.hackery.paramorphism.config.ParamorphismConfig
import site.hackery.paramorphism.resources.ClassSet
import site.hackery.paramorphism.resources.ClassSetGroup
import site.hackery.paramorphism.resources.ResourceSet
import site.hackery.paramorphism.util.naming.NameGenerator
import java.util.jar.Manifest

class ObfuscationContext(private val store: ContextStore) {
    val config: ParamorphismConfig by store.typedProperty(ParamorphismConfig::class.java)
    val classes: ClassSet by store.typedProperty(ClassSet::class.java)
    val resources: ResourceSet by store.typedProperty(ResourceSet::class.java)
    val libraries: ClassSetGroup by store.namedProperty("libraries")
    val globalMask: ElementMask by store.namedProperty("globalMask")
    val localMask: ElementMask? by store.namedProperty("localMask")
    val nameGenerator: NameGenerator by store.typedProperty(NameGenerator::class.java)
    val manifest: Manifest by store.typedProperty(Manifest::class.java)

    fun <T> getService(type: Class<T>): T = store.getTyped(type)
}
