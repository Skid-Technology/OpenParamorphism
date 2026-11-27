package site.hackery.paramorphism.util.context

import site.hackery.paramorphism.config.ElementMask
import site.hackery.paramorphism.config.ParamorphismConfig
import site.hackery.paramorphism.resources.ClassSet
import site.hackery.paramorphism.resources.ClassSetGroup
import site.hackery.paramorphism.resources.ResourceSet
import site.hackery.paramorphism.util.naming.NameGenerator
import java.util.jar.Manifest

class MutableObfuscationContext(private val store: ContextStore) {
    var config: ParamorphismConfig by store.typedProperty(ParamorphismConfig::class.java)
    var classes: ClassSet by store.typedProperty(ClassSet::class.java)
    var resources: ResourceSet by store.typedProperty(ResourceSet::class.java)
    var libraries: ClassSetGroup by store.namedProperty("libraries")
    var globalMask: ElementMask by store.namedProperty("globalMask")
    var localMask: ElementMask? by store.namedProperty("localMask")
    var nameGenerator: NameGenerator by store.typedProperty(NameGenerator::class.java)
    var manifest: Manifest by store.typedProperty(Manifest::class.java)

    fun <T> getService(type: Class<T>): T = store.getTyped(type)

    fun <T : Any> putService(type: Class<T>, value: T) {
        store.putTyped(value, type)
    }
}
