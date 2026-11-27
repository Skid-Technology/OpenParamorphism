package site.hackery.paramorphism.util.zip

class ZipDataDescriptorTransformers(
    val crcTransformer: ((Long) -> Long)? = null,
    val compressedSizeTransformer: ((Long) -> Long)? = null,
    val sizeTransformer: ((Long) -> Long)? = null
)
