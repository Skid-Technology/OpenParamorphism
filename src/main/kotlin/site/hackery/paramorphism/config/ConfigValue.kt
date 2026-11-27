package site.hackery.paramorphism.config

class ConfigValue<T>(
    private val document: ConfigDocument,
    private val key: String,
    private val decoder: ConfigDecoder<T>,
    private val defaultValue: T? = null
) {
    fun get(): T? = decoder.decode(document, key) ?: defaultValue

    fun getOrDefault(fallback: T): T = decoder.decode(document, key) ?: fallback
}
