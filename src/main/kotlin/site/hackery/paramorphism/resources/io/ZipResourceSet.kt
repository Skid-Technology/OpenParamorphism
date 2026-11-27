package site.hackery.paramorphism.resources.io

import site.hackery.paramorphism.resources.ByteArrayResource
import site.hackery.paramorphism.resources.Resource
import site.hackery.paramorphism.resources.ResourceSet
import java.io.File
import java.util.zip.ZipFile
import kotlin.streams.asSequence

class ZipResourceSet(file: File) : ResourceSet {
    private val zipFile = ZipFile(file)

    override fun get(name: String): Resource? {
        val entry = zipFile.getEntry(name) ?: return null
        val bytes = zipFile.getInputStream(entry).use { it.readBytes() }
        return ByteArrayResource(bytes)
    }

    override fun put(name: String, resource: Resource?) {
        throw UnsupportedOperationException()
    }

    override fun contains(name: String): Boolean = zipFile.getEntry(name) != null

    override fun entries(): Sequence<Pair<String, Resource>> =
        zipFile.stream()
            .asSequence()
            .map { entry -> entry.name to zipFile.getInputStream(entry) }
            .filter { (_, stream) -> stream.available() > 0 }
            .map { (name, stream) ->
                val bytes = stream.use { it.readBytes() }
                name to ByteArrayResource(bytes)
            }

    override fun names(): Sequence<String> =
        zipFile.stream().asSequence().map { it.name }

    override fun close() {
        zipFile.close()
    }
}
