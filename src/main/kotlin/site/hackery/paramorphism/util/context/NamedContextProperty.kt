package site.hackery.paramorphism.util.context

import kotlin.reflect.KProperty

class NamedContextProperty(
    val key: String,
    val values: MutableMap<String, Any?>
) {
    inline operator fun <reified T> getValue(thisRef: Any?, property: KProperty<*>): T =
        values[key] as T

    operator fun <T> setValue(thisRef: Any?, property: KProperty<*>, value: T) {
        values[key] = value
    }
}
