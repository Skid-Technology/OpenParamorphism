package site.hackery.paramorphism.strategy.indirection.generation

import site.hackery.paramorphism.resources.ClassSet
import site.hackery.paramorphism.resources.ResourceSet

interface GeneratedMethodFactory {
    fun initialize(classes: ClassSet, resources: ResourceSet)

    fun createMethod(descriptor: String): GeneratedMethod

    fun finish()
}
