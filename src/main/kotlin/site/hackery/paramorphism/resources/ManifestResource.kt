package site.hackery.paramorphism.resources

import java.io.ByteArrayOutputStream
import java.util.jar.Manifest

class ManifestResource(
    val manifest: Manifest,
    writePriority: Int
) : Resource(writePriority) {
    override fun getBytes(): ByteArray =
        ByteArrayOutputStream().also { manifest.write(it) }.toByteArray()
}
