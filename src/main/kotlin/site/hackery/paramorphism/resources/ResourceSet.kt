package site.hackery.paramorphism.resources

import java.io.Closeable

interface ResourceSet : Closeable {
    fun get(name: String): Resource?

    fun put(name: String, resource: Resource?)

    fun contains(name: String): Boolean

    fun entries(): Sequence<Pair<String, Resource>>

    fun names(): Sequence<String>
}
