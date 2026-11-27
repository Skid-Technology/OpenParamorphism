package site.hackery.paramorphism.resources

sealed class Resource(val writePriority: Int) {
    abstract fun getBytes(): ByteArray
}
