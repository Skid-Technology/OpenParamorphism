package site.hackery.paramorphism

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Handle
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type
import org.objectweb.asm.tree.ClassNode
import site.hackery.paramorphism.config.ElementMask
import site.hackery.paramorphism.config.ParamorphismConfig
import site.hackery.paramorphism.strategy.controlflow.graph.buildBlocks
import site.hackery.paramorphism.util.naming.NameDictionaries
import site.hackery.paramorphism.util.naming.NameGenerator
import java.io.File
import java.nio.file.Path
import java.util.Random
import java.util.jar.Attributes
import java.util.jar.JarEntry
import java.util.jar.JarFile
import java.util.jar.JarOutputStream
import java.util.jar.Manifest

class ObfuscationPipelineTest {

    @Test
    fun `obfuscates and executes sample jar end to end`(@TempDir tempDir: Path) {
        val inputJar = tempDir.resolve("sample-in.jar").toFile()
        val outputJar = tempDir.resolve("sample-out.jar").toFile()
        val configFile = tempDir.resolve("config.yml").toFile()

        createSampleJar(inputJar)

        configFile.writeText(
            """
            input: ${inputJar.absolutePath.replace("\\", "/")}
            output: ${outputJar.absolutePath.replace("\\", "/")}
            flags:
              corruption: false
              kotlin: false
            """.trimIndent()
        )

        ObfuscationPipeline.run(ParamorphismConfig(configFile))
        assertTrue(outputJar.exists(), "Expected obfuscated jar to be created")

        JarFile(outputJar).use { jar ->
            val manifest = jar.manifest
            assertEquals("Paramorphism", manifest.mainAttributes.getValue("Obfuscated-By"))
            val mainClass = manifest.mainAttributes.getValue(Attributes.Name.MAIN_CLASS)
            assertNotEquals("sample.app.SampleApp", mainClass, "Main-Class should be redirected")

            val classEntries = jar.entries().toList().filter { it.name.endsWith(".class") && !it.name.endsWith("/") }
            assertTrue(classEntries.size > 3, "Expected packed indirection classes in output jar")
            assertFalse(classEntries.any { it.name == "sample/app/SampleApp.class" }, "Original class name should be remapped")
        }

        val javaExe = Path.of(System.getProperty("java.home"), "bin", "java").toString()
        val process = ProcessBuilder(javaExe, "-jar", outputJar.absolutePath)
            .redirectErrorStream(true)
            .start()
        val stdout = process.inputStream.bufferedReader().readText().trim()
        val exitCode = process.waitFor()
        assertEquals(0, exitCode, "Obfuscated jar failed with output:\n$stdout")
        assertEquals("PARAMORPHISM_OK:42:ALPHA", stdout)
    }

    @Test
    fun `element mask and name generator handle includes excludes and dictionaries`() {
        val mask = ElementMask(
            includes = arrayOf("com/example/*"),
            excludes = arrayOf("com/example/keep/")
        )
        assertTrue(mask.matches("com/example/Service"))
        assertFalse(mask.matches("com/example/keep/Config"))
        assertFalse(mask.matches("org/other/Util"))

        val generator = NameGenerator(
            dictionaries = arrayOf(NameDictionaries.ENTERPRISE),
            shuffle = true
        ).apply {
            random = Random(1234L)
        }
        val first = generator.generateName(0, 0, site.hackery.paramorphism.strategy.renaming.tree.MappingElementKind.CLASS)
        val second = generator.generateName(0, 1, site.hackery.paramorphism.strategy.renaming.tree.MappingElementKind.CLASS)
        assertTrue(!first.isNullOrBlank() && !second.isNullOrBlank() && first != second)
    }

    @Test
    fun `control flow graph builder extracts basic blocks`() {
        val classBytes = buildSampleMainClass()
        val classNode = ClassNode()
        ClassReader(classBytes).accept(classNode, 0)
        val mainMethod = classNode.methods.first { it.name == "main" }
        val blocks = buildBlocks(classNode, mainMethod)
        assertTrue(blocks.isNotEmpty())
    }

    private fun createSampleJar(target: File) {
        val manifest = Manifest().apply {
            mainAttributes[Attributes.Name.MANIFEST_VERSION] = "1.0"
            mainAttributes[Attributes.Name.MAIN_CLASS] = "sample.app.SampleApp"
        }

        JarOutputStream(target.outputStream(), manifest).use { jos ->
            jos.putNextEntry(JarEntry("sample/app/Mode.class"))
            jos.write(buildSampleEnumClass())
            jos.closeEntry()

            jos.putNextEntry(JarEntry("sample/app/Formatter.class"))
            jos.write(buildFormatterInterface())
            jos.closeEntry()

            jos.putNextEntry(JarEntry("sample/app/SampleApp.class"))
            jos.write(buildSampleMainClass())
            jos.closeEntry()
        }
    }

    private fun buildSampleEnumClass(): ByteArray {
        val cw = ClassWriter(ClassWriter.COMPUTE_MAXS or ClassWriter.COMPUTE_FRAMES)
        cw.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SUPER or Opcodes.ACC_ENUM,
            "sample/app/Mode", "Ljava/lang/Enum<Lsample/app/Mode;>;", "java/lang/Enum", null)

        cw.visitField(Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL or Opcodes.ACC_ENUM,
            "ALPHA", "Lsample/app/Mode;", null, null).visitEnd()
        cw.visitField(Opcodes.ACC_PRIVATE or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL or Opcodes.ACC_SYNTHETIC,
            "\$VALUES", "[Lsample/app/Mode;", null, null).visitEnd()

        cw.visitMethod(Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC, "values", "()[Lsample/app/Mode;", null, null).apply {
            visitCode()
            visitFieldInsn(Opcodes.GETSTATIC, "sample/app/Mode", "\$VALUES", "[Lsample/app/Mode;")
            visitMethodInsn(Opcodes.INVOKEVIRTUAL, "[Lsample/app/Mode;", "clone", "()Ljava/lang/Object;", false)
            visitTypeInsn(Opcodes.CHECKCAST, "[Lsample/app/Mode;")
            visitInsn(Opcodes.ARETURN)
            visitMaxs(1, 0)
            visitEnd()
        }

        cw.visitMethod(Opcodes.ACC_PRIVATE, "<init>", "(Ljava/lang/String;I)V", null, null).apply {
            visitCode()
            visitVarInsn(Opcodes.ALOAD, 0)
            visitVarInsn(Opcodes.ALOAD, 1)
            visitVarInsn(Opcodes.ILOAD, 2)
            visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Enum", "<init>", "(Ljava/lang/String;I)V", false)
            visitInsn(Opcodes.RETURN)
            visitMaxs(3, 3)
            visitEnd()
        }

        cw.visitMethod(Opcodes.ACC_STATIC, "<clinit>", "()V", null, null).apply {
            visitCode()
            visitTypeInsn(Opcodes.NEW, "sample/app/Mode")
            visitInsn(Opcodes.DUP)
            visitLdcInsn("ALPHA")
            visitInsn(Opcodes.ICONST_0)
            visitMethodInsn(Opcodes.INVOKESPECIAL, "sample/app/Mode", "<init>", "(Ljava/lang/String;I)V", false)
            visitFieldInsn(Opcodes.PUTSTATIC, "sample/app/Mode", "ALPHA", "Lsample/app/Mode;")
            visitInsn(Opcodes.ICONST_1)
            visitTypeInsn(Opcodes.ANEWARRAY, "sample/app/Mode")
            visitInsn(Opcodes.DUP)
            visitInsn(Opcodes.ICONST_0)
            visitFieldInsn(Opcodes.GETSTATIC, "sample/app/Mode", "ALPHA", "Lsample/app/Mode;")
            visitInsn(Opcodes.AASTORE)
            visitFieldInsn(Opcodes.PUTSTATIC, "sample/app/Mode", "\$VALUES", "[Lsample/app/Mode;")
            visitInsn(Opcodes.RETURN)
            visitMaxs(4, 0)
            visitEnd()
        }

        cw.visitEnd()
        return cw.toByteArray()
    }

    private fun buildFormatterInterface(): ByteArray {
        val cw = ClassWriter(0)
        cw.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC or Opcodes.ACC_INTERFACE or Opcodes.ACC_ABSTRACT,
            "sample/app/Formatter", null, "java/lang/Object", null)
        cw.visitMethod(Opcodes.ACC_PUBLIC or Opcodes.ACC_ABSTRACT, "format", "(ILsample/app/Mode;)Ljava/lang/String;", null, null)
            .visitEnd()
        cw.visitEnd()
        return cw.toByteArray()
    }

    private fun buildSampleMainClass(): ByteArray {
        val cw = ClassWriter(ClassWriter.COMPUTE_MAXS or ClassWriter.COMPUTE_FRAMES)
        cw.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC or Opcodes.ACC_SUPER,
            "sample/app/SampleApp", null, "java/lang/Object", null)

        cw.visitMethod(Opcodes.ACC_PRIVATE or Opcodes.ACC_STATIC, "formatImpl", "(ILsample/app/Mode;)Ljava/lang/String;", null, null).apply {
            visitCode()
            visitTypeInsn(Opcodes.NEW, "java/lang/StringBuilder")
            visitInsn(Opcodes.DUP)
            visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/StringBuilder", "<init>", "()V", false)
            visitLdcInsn("PARAMORPHISM_OK:")
            visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/lang/StringBuilder", "append", "(Ljava/lang/String;)Ljava/lang/StringBuilder;", false)
            visitVarInsn(Opcodes.ILOAD, 0)
            visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/lang/StringBuilder", "append", "(I)Ljava/lang/StringBuilder;", false)
            visitLdcInsn(":")
            visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/lang/StringBuilder", "append", "(Ljava/lang/String;)Ljava/lang/StringBuilder;", false)
            visitVarInsn(Opcodes.ALOAD, 1)
            visitMethodInsn(Opcodes.INVOKEVIRTUAL, "sample/app/Mode", "name", "()Ljava/lang/String;", false)
            visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/lang/StringBuilder", "append", "(Ljava/lang/String;)Ljava/lang/StringBuilder;", false)
            visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/lang/StringBuilder", "toString", "()Ljava/lang/String;", false)
            visitInsn(Opcodes.ARETURN)
            visitMaxs(2, 2)
            visitEnd()
        }

        cw.visitMethod(Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC, "main", "([Ljava/lang/String;)V", null, null).apply {
            visitCode()
            val metafactory = Handle(
                Opcodes.H_INVOKESTATIC,
                "java/lang/invoke/LambdaMetafactory",
                "metafactory",
                "(Ljava/lang/invoke/MethodHandles\$Lookup;Ljava/lang/String;Ljava/lang/invoke/MethodType;Ljava/lang/invoke/MethodType;Ljava/lang/invoke/MethodHandle;Ljava/lang/invoke/MethodType;)Ljava/lang/invoke/CallSite;",
                false
            )
            val implHandle = Handle(
                Opcodes.H_INVOKESTATIC,
                "sample/app/SampleApp",
                "formatImpl",
                "(ILsample/app/Mode;)Ljava/lang/String;",
                false
            )
            visitInvokeDynamicInsn(
                "format",
                "()Lsample/app/Formatter;",
                metafactory,
                Type.getMethodType("(ILsample/app/Mode;)Ljava/lang/String;"),
                implHandle,
                Type.getMethodType("(ILsample/app/Mode;)Ljava/lang/String;")
            )
            visitVarInsn(Opcodes.ASTORE, 1)
            visitFieldInsn(Opcodes.GETSTATIC, "java/lang/System", "out", "Ljava/io/PrintStream;")
            visitVarInsn(Opcodes.ALOAD, 1)
            visitIntInsn(Opcodes.BIPUSH, 42)
            visitFieldInsn(Opcodes.GETSTATIC, "sample/app/Mode", "ALPHA", "Lsample/app/Mode;")
            visitMethodInsn(Opcodes.INVOKEINTERFACE, "sample/app/Formatter", "format", "(ILsample/app/Mode;)Ljava/lang/String;", true)
            visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/io/PrintStream", "println", "(Ljava/lang/String;)V", false)
            visitInsn(Opcodes.RETURN)
            visitMaxs(4, 2)
            visitEnd()
        }

        cw.visitEnd()
        return cw.toByteArray()
    }
}
