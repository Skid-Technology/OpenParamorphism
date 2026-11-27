package site.hackery.paramorphism.strategy.indirection.generation.impl

import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.MethodNode
import site.hackery.paramorphism.resources.ClassSet
import site.hackery.paramorphism.resources.ResourceSet
import site.hackery.paramorphism.strategy.indirection.generation.GeneratedMethod
import site.hackery.paramorphism.strategy.indirection.generation.GeneratedMethodFactory
import site.hackery.paramorphism.strategy.renaming.tree.MappingElementKind
import site.hackery.paramorphism.util.naming.NameGenerator

class DirectMethodGenerator(
    private val packagePrefix: String,
    private val nameGenerator: NameGenerator
) : GeneratedMethodFactory {
    private lateinit var classes: ClassSet
    private val generatedClasses = ArrayList<ClassNode>()
    private var nextClassIndex = 0
    private var methodCount = 0

    private fun createClass(): ClassNode = ClassNode().apply {
        access = Opcodes.ACC_PUBLIC
        name = packagePrefix + nameGenerator.generateName(1, nextClassIndex, MappingElementKind.CLASS)!!
        version = Opcodes.V1_8
        superName = "java/lang/Object"
        nextClassIndex++
    }

    override fun initialize(classes: ClassSet, resources: ResourceSet) {
        this.classes = classes
        generatedClasses.add(createClass())
    }

    override fun createMethod(descriptor: String): GeneratedMethod {
        if (methodCount >= 1024) {
            methodCount = 0
            generatedClasses.add(createClass())
        }
        methodCount++
        val targetClass = generatedClasses.last()
        val methodName = nameGenerator.generateName(-1, methodCount - 1, MappingElementKind.METHOD)!!
        val methodNode = MethodNode(Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC, methodName, descriptor, null, null)
        targetClass.methods.add(methodNode)
        return GeneratedMethod(targetClass.name, methodNode.name, methodNode.desc, methodNode, targetClass)
    }

    override fun finish() {
        for (classNode in generatedClasses) {
            classes.put(classNode.name, classNode)
        }
    }
}
