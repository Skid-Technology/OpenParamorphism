package site.hackery.paramorphism.util

import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.ClassNode

object ReservedMembers {
    fun isReservedMethod(classNode: ClassNode, name: String, descriptor: String): Boolean {
        if ((classNode.access and Opcodes.ACC_ANNOTATION) != 0) {
            return true
        }
        if (name == "<init>" || name == "<clinit>") {
            return true
        }
        if (name == "main" && descriptor == "([Ljava/lang/String;)V") {
            return true
        }
        if (name == "premain" || name == "agentmain") {
            return true
        }
        if ((classNode.access and Opcodes.ACC_ENUM) != 0) {
            if (name == "values" && descriptor == "()[L${classNode.name};") {
                return true
            }
            if (name == "valueOf" && descriptor == "(Ljava/lang/String;)L${classNode.name};") {
                return true
            }
        }
        return false
    }

    fun isReservedField(classNode: ClassNode, name: String, descriptor: String): Boolean =
        (classNode.access and Opcodes.ACC_ENUM) != 0 &&
            name == "\$VALUES" &&
            descriptor == "[L${classNode.name};"
}
