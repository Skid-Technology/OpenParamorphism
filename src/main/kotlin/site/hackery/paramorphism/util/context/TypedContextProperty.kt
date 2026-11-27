package site.hackery.paramorphism.util.context

import kotlin.reflect.KProperty

class TypedContextProperty(
    val keyType: Class<*>,
    val values: MutableMap<Class<*>, Any>
) {
    inline operator fun <reified T> getValue(thisRef: Any?, property: KProperty<*>): T =
        values[keyType] as T

    operator fun <T : Any> setValue(thisRef: Any?, property: KProperty<*>, value: T) {
        values[keyType] = value
    }
}
