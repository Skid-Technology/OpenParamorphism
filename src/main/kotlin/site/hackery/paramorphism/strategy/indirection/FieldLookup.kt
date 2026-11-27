@file:JvmName("FieldLookup")

package site.hackery.paramorphism.strategy.indirection

import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.FieldNode

internal fun findField(
    lookupClass: (String) -> ClassNode?,
    owner: ClassNode,
    name: String,
    descriptor: String
): FieldNode? {
    owner.fields.firstOrNull { it.name == name && it.desc == descriptor }?.let { return it }

    owner.superName?.let(lookupClass)?.let { superClass ->
        findField(lookupClass, superClass, name, descriptor)?.let { return it }
    }

    for (iface in owner.interfaces) {
        lookupClass(iface)?.let { ifaceClass ->
            findField(lookupClass, ifaceClass, name, descriptor)?.let { return it }
        }
    }

    return null
}
