package site.hackery.paramorphism.resources

class LazyResource(
    val supplier: () -> ByteArray,
    writePriority: Int = 1
) : Resource(writePriority) {
    override fun getBytes(): ByteArray = supplier()
}
