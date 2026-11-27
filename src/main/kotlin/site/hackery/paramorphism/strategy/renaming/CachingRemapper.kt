package site.hackery.paramorphism.strategy.renaming

import org.objectweb.asm.commons.Remapper

class CachingRemapper(private val delegate: Remapper) : Remapper() {
    private val classNames = LinkedHashMap<String, String>()
    private val methodNames = LinkedHashMap<String, String>()
    private val fieldNames = LinkedHashMap<String, String>()

    override fun map(internalName: String): String =
        classNames.getOrPut(internalName) { delegate.map(internalName) }

    override fun mapMethodName(owner: String, name: String, descriptor: String): String =
        methodNames.getOrPut("$owner $name $descriptor") { delegate.mapMethodName(owner, name, descriptor) }

    override fun mapFieldName(owner: String?, name: String?, descriptor: String?): String =
        fieldNames.getOrPut("$owner $name $descriptor") { delegate.mapFieldName(owner, name, descriptor) }

    override fun mapInvokeDynamicMethodName(name: String?, descriptor: String?): String =
        delegate.mapInvokeDynamicMethodName(name, descriptor)

    override fun mapTypes(internalNames: Array<out String>?): Array<String> =
        delegate.mapTypes(internalNames)

    override fun mapMethodDesc(methodDescriptor: String?): String =
        delegate.mapMethodDesc(methodDescriptor)

    override fun mapInnerClassName(name: String?, ownerName: String?, innerName: String?): String? =
        delegate.mapInnerClassName(name, ownerName, innerName)

    override fun mapSignature(signature: String?, typeSignature: Boolean): String? =
        delegate.mapSignature(signature, typeSignature)

    override fun mapModuleName(name: String?): String? =
        delegate.mapModuleName(name)

    override fun mapPackageName(name: String?): String? =
        delegate.mapPackageName(name)

    override fun mapValue(value: Any?): Any? =
        delegate.mapValue(value)

    override fun mapType(internalName: String?): String? =
        delegate.mapType(internalName)

    override fun mapDesc(descriptor: String?): String? =
        delegate.mapDesc(descriptor)
}
