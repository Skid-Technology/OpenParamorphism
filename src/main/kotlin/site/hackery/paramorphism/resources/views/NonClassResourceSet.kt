package site.hackery.paramorphism.resources.views

import site.hackery.paramorphism.resources.Resource
import site.hackery.paramorphism.resources.ResourceSet

class NonClassResourceSet(private val delegate: ResourceSet) : ResourceSet {
    override fun get(name: String): Resource? =
        if (name.endsWith(".class")) null else delegate.get(name)

    override fun put(name: String, resource: Resource?) {
        delegate.put(name, resource)
    }

    override fun contains(name: String): Boolean =
        !name.endsWith(".class") && delegate.contains(name)

    override fun entries(): Sequence<Pair<String, Resource>> =
        delegate.entries().filter { (name, _) -> !name.endsWith(".class") }

    override fun names(): Sequence<String> =
        delegate.names().filter { !it.endsWith(".class") }

    override fun close() {
        delegate.close()
    }
}
