package site.hackery.paramorphism.config

import site.hackery.paramorphism.util.naming.NameGenerator
import java.io.File

class ParamorphismConfig(file: File) : ConfigDocument(file) {
    val input: ConfigValue<File> = ConfigValue(this, "input", ConfigDecoder.fileDecoder)
    val output: ConfigValue<File> = ConfigValue(this, "output", ConfigDecoder.fileDecoder)
    val libraries: ConfigValue<Array<File>> = ConfigValue(this, "libraries", ConfigDecoder.fileArrayDecoder)
    val mavenLibraries: ConfigValue<Array<File>> = ConfigValue(this, "maven_libraries", ConfigDecoder.mavenLibrariesDecoder)
    val addJavaRuntime: ConfigValue<Boolean> = ConfigValue(this, "add_java_runtime", ConfigDecoder.booleanDecoder)
    val shadedLibraries: ConfigValue<ElementMask> = ConfigValue(this, "shaded_libraries", ConfigDecoder.elementMaskDecoder)
    val mask: ConfigValue<ElementMask> = ConfigValue(this, "mask", ConfigDecoder.elementMaskDecoder)
    val flags: ConfigValue<ConfigFlags> = ConfigValue(this, "flags", ConfigDecoder.flagsDecoder)
    val nameGeneration: ConfigValue<NameGenerator> = ConfigValue(this, "name_generation", ConfigDecoder.nameGeneratorDecoder)
    val randomOffset: ConfigValue<Int> = ConfigValue(this, "random_offset", ConfigDecoder.integerDecoder)
    val branding: ConfigValue<Boolean> = ConfigValue(this, "branding", ConfigDecoder.booleanDecoder)
}
