package site.hackery.paramorphism.util.context

class ContextStore {
    private val namedValues = LinkedHashMap<String, Any?>()
    private val typedValues = LinkedHashMap<Class<*>, Any>()

    fun putNamed(key: String, value: Any?) {
        if (value == null) {
            namedValues.remove(key)
        } else {
            namedValues[key] = value
        }
    }

    fun namedProperty(key: String): NamedContextProperty = NamedContextProperty(key, namedValues)

    fun <T : Any> putTyped(value: T, type: Class<T>) {
        typedValues[type] = value
    }

    @Suppress("UNCHECKED_CAST")
    fun <T> getTyped(type: Class<T>): T = typedValues[type] as T

    fun <T> typedProperty(type: Class<T>): TypedContextProperty = TypedContextProperty(type, typedValues)
}
