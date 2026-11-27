package site.hackery.paramorphism.resources.overlay

import site.hackery.paramorphism.resources.Resource
import site.hackery.paramorphism.resources.ResourceSet

class OverlayResourceSet(val parent: ResourceSet?) : ResourceSet {
    val overrides: MutableMap<String, Resource?> = LinkedHashMap()

    override fun get(name: String): Resource? =
        if (overrides.containsKey(name)) overrides[name] else parent?.get(name)

    override fun put(name: String, resource: Resource?) {
        overrides[name] = resource
    }

    override fun contains(name: String): Boolean =
        overrides.containsKey(name) || (parent?.contains(name) == true)

    override fun entries(): Sequence<Pair<String, Resource>> {
        val localEntries = overrides.entries.asSequence().mapNotNull { (key, value) ->
            value?.let { key to it }
        }
        val parentEntries = parent?.entries()?.filter { (name, _) -> !overrides.containsKey(name) } ?: emptySequence()
        return localEntries + parentEntries
    }

    override fun names(): Sequence<String> {
        val localNames = overrides.keys.asSequence()
        val parentNames = parent?.names()?.filter { !overrides.containsKey(it) } ?: emptySequence()
        return localNames + parentNames
    }

    override fun close() {
        parent?.close()
    }
}
