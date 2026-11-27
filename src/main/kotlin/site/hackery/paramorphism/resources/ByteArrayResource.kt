package site.hackery.paramorphism.resources

class ByteArrayResource(
    private val data: ByteArray,
    writePriority: Int = 1
) : Resource(writePriority) {
    override fun getBytes(): ByteArray = data
}
