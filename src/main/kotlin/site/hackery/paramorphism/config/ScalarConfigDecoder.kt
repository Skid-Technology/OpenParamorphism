package site.hackery.paramorphism.config

import kotlin.reflect.KClass

class ScalarConfigDecoder<T : Any>(private val type: KClass<T>) : ConfigDecoder<T> {
    override fun decode(document: ConfigDocument, key: String): T? =
        document.getValue(key, type.java)
}
