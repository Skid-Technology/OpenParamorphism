package site.hackery.paramorphism.util.runtime

import org.objectweb.asm.ClassReader
import site.hackery.paramorphism.resources.ClassSet
import site.hackery.paramorphism.resources.io.FileSystemResourceSet
import site.hackery.paramorphism.resources.io.ZipResourceSet
import site.hackery.paramorphism.resources.views.ResourceBackedClassSet
import java.io.File
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.nio.file.FileSystems

object JavaRuntimeClassSet {
    fun locateRuntimeClasses(): ClassSet {
        val objectResource = Any::class.java.getResource("Object.class")
            ?: error("Error obtaining resource for runtime class 'java/lang/Object'")

        return when (objectResource.protocol) {
            "jar" -> {
                val filePart = objectResource.file
                val start = filePart.indexOf(':') + 1
                val end = filePart.indexOf('!')
                val jarPath = URLDecoder.decode(filePart.substring(start, end), StandardCharsets.UTF_8.name())
                ResourceBackedClassSet(ZipResourceSet(File(jarPath)), ClassReader.SKIP_CODE)
            }
            "jrt" -> {
                val jrtFileSystem = FileSystems.getFileSystem(URI.create("jrt:/"))
                ResourceBackedClassSet(FileSystemResourceSet(jrtFileSystem), ClassReader.SKIP_CODE)
            }
            else -> error("Could not locate the runtime classes.")
        }
    }
}
