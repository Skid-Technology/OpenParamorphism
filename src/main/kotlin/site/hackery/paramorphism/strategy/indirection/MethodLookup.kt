@file:JvmName("MethodLookup")

package site.hackery.paramorphism.strategy.indirection

import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.MethodNode

internal fun findMethod(
    lookupClass: (String) -> ClassNode?,
    owner: ClassNode,
    name: String,
    descriptor: String
): MethodNode? {
    owner.methods.firstOrNull { it.name == name && it.desc == descriptor }?.let { return it }

    owner.superName?.let(lookupClass)?.let { superClass ->
        findMethod(lookupClass, superClass, name, descriptor)?.let { return it }
    }

    for (iface in owner.interfaces) {
        lookupClass(iface)?.let { ifaceClass ->
            findMethod(lookupClass, ifaceClass, name, descriptor)?.let { return it }
        }
    }

    return null
}
