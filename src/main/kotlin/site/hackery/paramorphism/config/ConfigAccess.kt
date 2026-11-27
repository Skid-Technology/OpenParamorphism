@file:JvmName("ConfigAccess")

package site.hackery.paramorphism.config

inline fun <reified T : Any> ConfigDocument.getTyped(key: String): T? =
    getValue(key, T::class.java)

inline fun <reified T : Any> ConfigDocument.getOrDefault(key: String, defaultValue: T): T =
    getValue(key, T::class.java) ?: defaultValue

inline fun <reified T : Any> ConfigDocument.getArray(key: String): Array<T>? =
    getValue(key, Array<T>::class.java)
