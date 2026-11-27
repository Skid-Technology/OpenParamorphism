package site.hackery.paramorphism.strategy.indirection.generation.impl

import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type
import org.objectweb.asm.commons.ClassRemapper
import org.objectweb.asm.commons.SimpleRemapper
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.FieldInsnNode
import org.objectweb.asm.tree.FieldNode
import org.objectweb.asm.tree.InsnNode
import org.objectweb.asm.tree.LdcInsnNode
import org.objectweb.asm.tree.MethodInsnNode
import org.objectweb.asm.tree.MethodNode
import org.objectweb.asm.tree.TypeInsnNode
import org.objectweb.asm.tree.VarInsnNode
import site.hackery.paramorphism.resources.ByteArrayResource
import site.hackery.paramorphism.resources.ClassSet
import site.hackery.paramorphism.resources.LazyResource
import site.hackery.paramorphism.resources.Resource
import site.hackery.paramorphism.resources.ResourceSet
import site.hackery.paramorphism.resources.TaggedResource
import site.hackery.paramorphism.runtime.PackedFileClassLoader
import site.hackery.paramorphism.strategy.indirection.generation.GeneratedMethod
import site.hackery.paramorphism.strategy.indirection.generation.GeneratedMethodFactory
import site.hackery.paramorphism.strategy.indirection.generation.loadArguments
import site.hackery.paramorphism.strategy.indirection.generation.returnInstruction
import site.hackery.paramorphism.strategy.renaming.tree.MappingElementKind
import site.hackery.paramorphism.util.naming.NameGenerator
import java.io.ByteArrayOutputStream
import java.util.Random
import java.util.zip.GZIPOutputStream

class PackedMethodGenerator(
    private val packagePrefix: String,
    private val nameGenerator: NameGenerator,
    private val random: Random
) : GeneratedMethodFactory {
    private val generatedClasses = ArrayList<ClassNode>()
    private val generatedResources = ArrayList<Pair<String, Resource>>()

    private lateinit var loaderClass: ClassNode
    private lateinit var wrapperClass: ClassNode
    private lateinit var interfaceClass: ClassNode
    private lateinit var implementationClass: ClassNode
    private lateinit var delegateField: FieldNode
    private lateinit var classes: ClassSet
    private lateinit var resources: ResourceSet

    private var nextClassIndex = 0
    private var methodCount = 0

    override fun initialize(classes: ClassSet, resources: ResourceSet) {
        this.classes = classes
        this.resources = resources

        val remappedLoaderName = packagePrefix +
            nameGenerator.generateName(4, 0, MappingElementKind.CLASS) +
            '/' +
            nameGenerator.generateName(1, 0, MappingElementKind.CLASS)

        val loaderType = PackedFileClassLoader::class.java
        val loaderBytes = loaderType.getResourceAsStream("${loaderType.simpleName}.class")!!.use { it.readBytes() }
        val originalInternalName = loaderType.canonicalName.replace('.', '/')

        val loaderNode = ClassNode()
        ClassReader(loaderBytes).accept(
            ClassRemapper(loaderNode, SimpleRemapper(mapOf(originalInternalName to remappedLoaderName))),
            ClassReader.SKIP_DEBUG or ClassReader.EXPAND_FRAMES
        )
        loaderClass = loaderNode

        beginGroup()
    }

    override fun createMethod(descriptor: String): GeneratedMethod {
        if (methodCount >= 2048) {
            finishGroup()
            beginGroup()
        }

        val methodName = nameGenerator.generateName(-1, methodCount, MappingElementKind.METHOD)!!
        methodCount++

        val wrapperMethod = MethodNode(Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC, methodName, descriptor, null, null)
        wrapperClass.methods.add(wrapperMethod)
        wrapperMethod.instructions.apply {
            add(FieldInsnNode(Opcodes.GETSTATIC, wrapperClass.name, delegateField.name, delegateField.desc))
            add(loadArguments(wrapperMethod.desc))
            add(MethodInsnNode(Opcodes.INVOKEINTERFACE, interfaceClass.name, methodName, descriptor, true))
            add(returnInstruction(wrapperMethod.desc))
        }

        interfaceClass.methods.add(
            MethodNode(Opcodes.ACC_PUBLIC or Opcodes.ACC_ABSTRACT, methodName, descriptor, null, null)
        )

        val implMethod = MethodNode(Opcodes.ACC_PUBLIC, methodName, descriptor, null, null)
        implementationClass.methods.add(implMethod)

        return GeneratedMethod(wrapperClass.name, methodName, descriptor, implMethod, implementationClass)
    }

    override fun finish() {
        if (methodCount != 0) {
            finishGroup()
        }
        classes.put(loaderClass.name, loaderClass)
        for (classNode in generatedClasses) {
            classes.put(classNode.name, classNode)
        }
        for ((name, resource) in generatedResources) {
            resources.put(name, resource)
        }
    }

    private fun beginGroup() {
        methodCount = 0
        wrapperClass = createClass()
        interfaceClass = createClass().apply {
            access = Opcodes.ACC_PUBLIC or Opcodes.ACC_INTERFACE or Opcodes.ACC_ABSTRACT
        }
        implementationClass = createClass().apply {
            interfaces.add(interfaceClass.name)
        }

        delegateField = FieldNode(
            Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC,
            "\ud83e\udd14",
            "L${interfaceClass.name};",
            null,
            null
        )
        wrapperClass.fields.add(delegateField)

        val initMethod = MethodNode(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null).apply {
            instructions.add(VarInsnNode(Opcodes.ALOAD, 0))
            instructions.add(MethodInsnNode(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false))
            instructions.add(InsnNode(Opcodes.RETURN))
        }
        implementationClass.methods.add(initMethod)
    }

    private fun finishGroup() {
        generatedClasses.add(wrapperClass)

        val interfaceWriter = ClassWriter(ClassWriter.COMPUTE_MAXS)
        interfaceClass.accept(interfaceWriter)
        generatedResources.add(
            "${interfaceClass.name}.class" to TaggedResource(
                "assembled_class",
                ByteArrayResource(interfaceWriter.toByteArray())
            )
        )

        val packedEntryBase = implementationClass.name
        implementationClass.name = "?"

        val (unpackedSize, packedResource) = packClass(implementationClass)
        generatedResources.add("$packedEntryBase.class" to packedResource)

        val clinit = MethodNode(Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC, "<clinit>", "()V", null, null).apply {
            instructions.add(TypeInsnNode(Opcodes.NEW, loaderClass.name))
            instructions.add(InsnNode(Opcodes.DUP))
            instructions.add(LdcInsnNode(Type.getObjectType(wrapperClass.name)))
            instructions.add(
                MethodInsnNode(Opcodes.INVOKEVIRTUAL, "java/lang/Class", "getClassLoader", "()Ljava/lang/ClassLoader;", false)
            )
            instructions.add(LdcInsnNode("$packedEntryBase.class"))
            instructions.add(LdcInsnNode(unpackedSize))
            instructions.add(
                MethodInsnNode(
                    Opcodes.INVOKESPECIAL,
                    loaderClass.name,
                    "<init>",
                    "(Ljava/lang/ClassLoader;Ljava/lang/String;I)V",
                    false
                )
            )
            instructions.add(LdcInsnNode(implementationClass.name.replace('/', '.')))
            instructions.add(
                MethodInsnNode(
                    Opcodes.INVOKEVIRTUAL,
                    loaderClass.name,
                    "createClass",
                    "(Ljava/lang/String;)Ljava/lang/Class;",
                    false
                )
            )
            instructions.add(
                MethodInsnNode(Opcodes.INVOKEVIRTUAL, "java/lang/Class", "newInstance", "()Ljava/lang/Object;", false)
            )
            instructions.add(FieldInsnNode(Opcodes.PUTSTATIC, wrapperClass.name, delegateField.name, delegateField.desc))
            instructions.add(InsnNode(Opcodes.RETURN))
        }
        wrapperClass.methods.add(clinit)
    }

    private fun packClass(classNode: ClassNode): Pair<Int, Resource> {
        val writer = ClassWriter(ClassWriter.COMPUTE_MAXS)
        classNode.accept(writer)
        val rawBytes = writer.toByteArray()

        val resource = TaggedResource(
            "assembled_class",
            LazyResource({
                val buffer = ByteArrayOutputStream()
                GZIPOutputStream(buffer).use { it.write(rawBytes) }
                val packed = buffer.toByteArray()
                // Disguise the GZIP header as a Java 13 classfile header; PackedFileClassLoader restores it at runtime.
                packed[0] = 0xCA.toByte()
                packed[1] = 0xFE.toByte()
                packed[2] = 0xBA.toByte()
                packed[3] = 0xBE.toByte()
                packed[4] = 0
                packed[5] = 0
                packed[6] = 0
                packed[7] = 57
                val salt = ByteArray(2)
                random.nextBytes(salt)
                packed[8] = salt[0]
                packed[9] = salt[1]
                packed
            })
        )
        return rawBytes.size to resource
    }

    private fun createClass(): ClassNode = ClassNode().apply {
        access = Opcodes.ACC_PUBLIC
        name = packagePrefix + nameGenerator.generateName(0, nextClassIndex, MappingElementKind.CLASS)!!
        version = Opcodes.V1_8
        superName = "java/lang/Object"
        nextClassIndex++
    }
}
