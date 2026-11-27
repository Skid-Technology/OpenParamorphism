package site.hackery.paramorphism

import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassWriter
import site.hackery.paramorphism.config.ElementMask
import site.hackery.paramorphism.config.ParamorphismConfig
import site.hackery.paramorphism.resources.ClassSet
import site.hackery.paramorphism.resources.ClassSetGroup
import site.hackery.paramorphism.resources.LazyResource
import site.hackery.paramorphism.resources.ManifestResource
import site.hackery.paramorphism.resources.ResourceSet
import site.hackery.paramorphism.resources.TaggedResource
import site.hackery.paramorphism.resources.io.ZipResourceSet
import site.hackery.paramorphism.resources.masking.IncludedClassSet
import site.hackery.paramorphism.resources.masking.MaskedClassSet
import site.hackery.paramorphism.resources.overlay.OverlayClassSet
import site.hackery.paramorphism.resources.overlay.OverlayResourceSet
import site.hackery.paramorphism.resources.views.NonClassResourceSet
import site.hackery.paramorphism.resources.views.ResourceBackedClassSet
import site.hackery.paramorphism.strategy.StrategyPipeline
import site.hackery.paramorphism.util.RandomContext
import site.hackery.paramorphism.util.context.ContextStore
import site.hackery.paramorphism.util.context.MutableObfuscationContext
import site.hackery.paramorphism.util.context.ObfuscationContext
import site.hackery.paramorphism.util.logging.LogLevel
import site.hackery.paramorphism.util.logging.Logger
import site.hackery.paramorphism.util.logging.PerformanceProfiler
import site.hackery.paramorphism.util.manifest.ManifestAttributes
import site.hackery.paramorphism.util.runtime.JavaRuntimeClassSet
import site.hackery.paramorphism.util.zip.ZipDataDescriptorTransformers
import site.hackery.paramorphism.util.zip.ZipEntry
import site.hackery.paramorphism.util.zip.ZipOutputStream
import java.io.ByteArrayInputStream
import java.io.Closeable
import java.io.File
import java.io.FileFilter
import java.io.FileOutputStream
import java.math.BigInteger
import java.security.MessageDigest
import java.util.jar.Attributes
import java.util.jar.Manifest

object ObfuscationPipeline {
    fun run(config: ParamorphismConfig) {
        var inputArchive: ZipResourceSet? = null
        var classSet: ClassSet? = null
        var resourceSet: ResourceSet? = null
        var libraries: ClassSetGroup? = null
        try {
            PerformanceProfiler.beginPhase("Initialize")
            val store = ContextStore()
            val context = ObfuscationContext(store)
            val mutableContext = MutableObfuscationContext(store)
            mutableContext.config = config

            val (resolvedInput, outputFile) = resolveInputOutput(config)
            inputArchive = ZipResourceSet(resolvedInput)
            val randomContext = createRandomContext(config, inputArchive)
            mutableContext.putService(RandomContext::class.java, randomContext)

            val shadedMask = config.shadedLibraries.get()
            classSet = createClassSet(inputArchive, shadedMask)
            resourceSet = createResourceSet(inputArchive)
            libraries = loadLibraries(inputArchive, config, shadedMask)
            mutableContext.classes = classSet
            mutableContext.resources = resourceSet
            mutableContext.libraries = libraries
            mutableContext.globalMask = config.mask.getOrDefault(ElementMask(emptyArray(), emptyArray()))
            mutableContext.nameGenerator = config.nameGeneration.get()!!
            context.nameGenerator.random = randomContext.getRandom()

            val flags = config.flags.get()!!
            mutableContext.putService(site.hackery.paramorphism.config.ConfigFlags::class.java, flags)

            flags["anti_decompression"]?.let { context.nameGenerator.prefixClassNamesWithNul = it }

            try {
                val manifestResource = context.resources.get("META-INF/MANIFEST.MF")
                if (manifestResource != null) {
                    mutableContext.manifest = Manifest(ByteArrayInputStream(manifestResource.getBytes()))
                } else {
                    mutableContext.manifest = Manifest()
                    context.manifest.mainAttributes[Attributes.Name.MANIFEST_VERSION] = "1.0"
                }
            } catch (_: Exception) {
                Logger.log(LogLevel.WARNING, "Error parsing MANIFEST.MF - It will be overwritten")
                mutableContext.manifest = Manifest()
                context.manifest.mainAttributes[Attributes.Name.MANIFEST_VERSION] = "1.0"
            }

            context.resources.put("META-INF/MANIFEST.MF", ManifestResource(context.manifest, -999))
            if (config.branding.getOrDefault(true)) {
                context.manifest.mainAttributes[ManifestAttributes.OBFUSCATED_BY] = "Paramorphism"
            }

            val pipeline = StrategyPipeline(context)
            val initMillis = PerformanceProfiler.endPhase()

            PerformanceProfiler.beginPhase("Obfuscate")
            pipeline.run(context, mutableContext)
            val obfuscateMillis = PerformanceProfiler.endPhase()

            PerformanceProfiler.beginPhase("Write")
            val classes = context.classes
            val resources = context.resources

            PerformanceProfiler.measurePhase("Assemble Classes") {
                for ((_, classNode) in classes.entries()) {
                    resources.put(
                        "${classNode.name}.class",
                        TaggedResource(
                            "assembled_class",
                            LazyResource({
                                val writer = ClassWriter(ClassWriter.COMPUTE_MAXS)
                                classNode.accept(writer)
                                writer.toByteArray()
                            }, 0)
                        )
                    )
                }
            }

            shadedMask?.let { mask ->
                PerformanceProfiler.measurePhase("Shade Library Resources") {
                    inputArchive.names()
                        .filter { mask.matches(it) }
                        .map { it to inputArchive.get(it)!! }
                        .forEach { (name, resource) -> resources.put(name, resource) }
                }
            }

            PerformanceProfiler.measurePhase("Write Resources") {
                if (outputFile.exists()) {
                    outputFile.delete()
                }

                ZipOutputStream(FileOutputStream(outputFile)).use { zipOut ->
                    val corruptArchive = flags["corruption"] ?: false
                    if (corruptArchive) {
                        zipOut.dataDescriptorTransformers = ZipDataDescriptorTransformers(
                            crcTransformer = { -1L },
                            compressedSizeTransformer = null,
                            sizeTransformer = { -1L }
                        )
                        zipOut.putNextEntry(ZipEntry("//\u0000//.class"))
                        zipOut.write('i'.code)
                        zipOut.closeEntry()
                        zipOut.dataDescriptorTransformers = null
                    }

                    val writeRandom = randomContext.getRandom()
                    val groupedByPriority = resources.entries()
                        .filter { (name, _) -> !name.endsWith(".SF") && !name.endsWith(".RSA") }
                        .distinctBy { (name, _) -> name }
                        .groupBy { (_, resource) -> resource.writePriority }
                        .toSortedMap()

                    for (group in groupedByPriority.values) {
                        for ((name, resource) in group.shuffled(writeRandom)) {
                            val isClassEntry = name.endsWith(".class")
                            val corruptEntry = corruptArchive &&
                                isClassEntry &&
                                resource is TaggedResource &&
                                resource.tag == "assembled_class"
                            val entryName = if (corruptEntry) "$name/" else name

                            zipOut.putNextEntry(ZipEntry(entryName))
                            zipOut.write(resource.getBytes())
                            zipOut.closeEntry()

                            if (corruptEntry) {
                                zipOut.dataDescriptorTransformers = ZipDataDescriptorTransformers(
                                    crcTransformer = { writeRandom.nextLong() },
                                    compressedSizeTransformer = null,
                                    sizeTransformer = { resource.getBytes().size.toLong() }
                                )
                                zipOut.putNextEntry(ZipEntry("$name/encrypted_data"))
                                zipOut.write('i'.code)
                                zipOut.closeEntry()
                                zipOut.dataDescriptorTransformers = null

                                zipOut.putNextEntry(ZipEntry("$name/name"))
                                zipOut.write(name.dropLast(".class".length).toByteArray(Charsets.UTF_8))
                                zipOut.closeEntry()
                            }
                        }
                    }
                }
            }
            val writeMillis = PerformanceProfiler.endPhase()

            val totalMillis = initMillis + obfuscateMillis + writeMillis
            val formatMs: (Double) -> String = { "%.2fms".format(it) }
            Logger.log(
                "Finished in ${formatMs(totalMillis)} (init: ${formatMs(initMillis)}, obfuscate: ${formatMs(obfuscateMillis)}, write: ${formatMs(writeMillis)})"
            )

            try {
                val relativeOut = outputFile.absoluteFile.toRelativeString(config.file.absoluteFile.parentFile)
                Logger.log("Saved output to: $relativeOut")
            } catch (_: Exception) {
                Logger.log("Saved output to: ${outputFile.absolutePath}")
            }
        } catch (ex: Exception) {
            Logger.log(LogLevel.ERROR, "An error occurred during obfuscation: ${ex.message ?: ex}")
            Logger.writer.flush()
            ex.printStackTrace()
        } finally {
            closeQuietly(libraries)
            closeQuietly(classSet)
            closeQuietly(resourceSet)
            closeQuietly(inputArchive)
        }
    }

    private fun closeQuietly(closeable: Closeable?) {
        if (closeable != null) {
            runCatching { closeable.close() }
        }
    }

    private fun resolveInputOutput(config: ParamorphismConfig): Pair<File, File> {
        val input = config.input.get() ?: error("Input JAR file was not defined")
        val output = config.output.get() ?: File("${input.absolutePath.substringBeforeLast('.')}.obf.jar")
        if (!input.exists()) {
            error("Input JAR file does not exist")
        }
        return input to output
    }

    private fun createRandomContext(config: ParamorphismConfig, resources: ResourceSet): RandomContext {
        val digest = MessageDigest.getInstance("SHA-256")
        for ((_, resource) in resources.entries()) {
            digest.update(resource.getBytes())
        }
        val hashSeed = BigInteger(digest.digest()).toLong()
        return RandomContext(hashSeed + config.randomOffset.getOrDefault(0).toLong())
    }

    private fun createClassSet(resources: ResourceSet, shadedLibraries: ElementMask?): ClassSet {
        val classSet: ClassSet = ResourceBackedClassSet(resources)
        val filtered: ClassSet = if (shadedLibraries != null) MaskedClassSet(shadedLibraries, classSet) else classSet
        return OverlayClassSet(filtered)
    }

    private fun createResourceSet(resources: ResourceSet): ResourceSet =
        OverlayResourceSet(NonClassResourceSet(resources))

    private fun loadLibraries(
        resources: ResourceSet,
        config: ParamorphismConfig,
        shadedLibraries: ElementMask?
    ): ClassSetGroup {
        val configuredFiles = config.libraries.getOrDefault(emptyArray()).flatMap { file ->
            if (file.isDirectory) {
                file.listFiles(FileFilter { it.extension.equals("jar", ignoreCase = true) })?.toList() ?: emptyList()
            } else {
                listOf(file)
            }
        }

        val classSets = configuredFiles
            .map { ResourceBackedClassSet(ZipResourceSet(it), ClassReader.SKIP_CODE) as ClassSet }
            .toMutableList()

        if (shadedLibraries != null) {
            classSets.add(0, IncludedClassSet(shadedLibraries, ResourceBackedClassSet(resources, ClassReader.SKIP_CODE)))
        }
        if (config.addJavaRuntime.getOrDefault(true)) {
            classSets.add(0, JavaRuntimeClassSet.locateRuntimeClasses())
        }
        classSets.addAll(loadMavenLibraries(config))

        return ClassSetGroup(classSets.toTypedArray())
    }

    private fun loadMavenLibraries(config: ParamorphismConfig): List<ClassSet> =
        config.mavenLibraries.getOrDefault(emptyArray()).map { file ->
            ResourceBackedClassSet(ZipResourceSet(file), ClassReader.SKIP_CODE)
        }
}
