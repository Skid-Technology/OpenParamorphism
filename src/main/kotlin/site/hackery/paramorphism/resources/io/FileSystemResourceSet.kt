package site.hackery.paramorphism.resources.io

import site.hackery.paramorphism.resources.LazyResource
import site.hackery.paramorphism.resources.Resource
import site.hackery.paramorphism.resources.ResourceSet
import java.nio.file.FileSystem
import java.nio.file.Files
import java.nio.file.Path
import kotlin.streams.asSequence

class FileSystemResourceSet(private val fileSystem: FileSystem) : ResourceSet {
    private val moduleRoots: List<Path> by lazy {
        val modulesDir = fileSystem.getPath("/modules")
        if (!Files.isDirectory(modulesDir)) {
            emptyList()
        } else {
            Files.list(modulesDir).use { stream ->
                stream.filter { Files.isDirectory(it) }
                    .toList()
                    .sortedByDescending { it.fileName?.toString() == "java.base" }
            }
        }
    }

    private fun resolvePath(name: String): Path? {
        val direct = fileSystem.getPath(name)
        if (Files.isRegularFile(direct)) {
            return direct
        }
        for (moduleRoot in moduleRoots) {
            val candidate = moduleRoot.resolve(name)
            if (Files.isRegularFile(candidate)) {
                return candidate
            }
        }
        return null
    }

    override fun get(name: String): Resource? {
        val path = resolvePath(name) ?: return null
        return LazyResource({ Files.readAllBytes(path) })
    }

    override fun put(name: String, resource: Resource?) {
        throw UnsupportedOperationException()
    }

    override fun contains(name: String): Boolean = resolvePath(name) != null

    private fun walkRoot(): Path {
        val modulesDir = fileSystem.getPath("/modules")
        return if (Files.isDirectory(modulesDir)) modulesDir else fileSystem.getPath("/")
    }

    private fun normalizeEntryName(path: Path): String {
        val modulesDir = fileSystem.getPath("/modules")
        return if (Files.isDirectory(modulesDir) && path.startsWith(modulesDir) && path.nameCount > 2) {
            path.subpath(2, path.nameCount).toString()
        } else {
            path.toString().drop(1)
        }
    }

    override fun entries(): Sequence<Pair<String, Resource>> =
        Files.walk(walkRoot())
            .asSequence()
            .filter { Files.isRegularFile(it) }
            .map { path -> normalizeEntryName(path) to LazyResource({ Files.readAllBytes(path) }) }

    override fun names(): Sequence<String> =
        Files.walk(walkRoot())
            .asSequence()
            .filter { Files.isRegularFile(it) }
            .map { path -> normalizeEntryName(path) }

    override fun close() {
        try {
            fileSystem.close()
        } catch (_: UnsupportedOperationException) {
            // Built-in jrt:/ FileSystem instances cannot be closed.
        }
    }
}
