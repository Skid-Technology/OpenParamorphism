package site.hackery.paramorphism.resources

class TaggedResource(
    val tag: String,
    val delegate: Resource
) : Resource(delegate.writePriority) {
    override fun getBytes(): ByteArray = delegate.getBytes()
}
