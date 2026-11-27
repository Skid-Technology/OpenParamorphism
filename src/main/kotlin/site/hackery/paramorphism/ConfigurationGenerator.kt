package site.hackery.paramorphism

import com.fasterxml.jackson.dataformat.yaml.YAMLFactory
import com.fasterxml.jackson.dataformat.yaml.YAMLMapper
import site.hackery.paramorphism.config.ElementMask
import site.hackery.paramorphism.resources.io.ZipResourceSet
import site.hackery.paramorphism.resources.masking.MaskedClassSet
import site.hackery.paramorphism.resources.views.ResourceBackedClassSet
import site.hackery.paramorphism.util.logging.LogLevel
import site.hackery.paramorphism.util.logging.Logger
import java.io.File

object ConfigurationGenerator {
    fun generateConfiguration(jarFile: File, mask: ElementMask) {
        val zipResources = ZipResourceSet(jarFile)
        val classes = MaskedClassSet(mask, ResourceBackedClassSet(zipResources))
        val yamlMapper = YAMLMapper(YAMLFactory())

        val configMap = LinkedHashMap<String, Any>()
        configMap["input"] = jarFile.path
        val flags = LinkedHashMap<String, Boolean>()
        configMap["flags"] = flags

        for ((_, classNode) in classes.entries()) {
            val hasKotlinMetadata = classNode.visibleAnnotations?.any { it.desc == "Lkotlin/Metadata;" } == true
            if (hasKotlinMetadata && flags["kotlin"] != true) {
                Logger.log(LogLevel.INFO, "Kotlin class detected: ${classNode.name}")
                Logger.log(LogLevel.INFO, "Suggesting the 'kotlin' flag be set to true")
                flags["kotlin"] = true
            }
        }

        if (flags.isEmpty()) {
            configMap.remove("flags")
        }

        println("Config:\n${yamlMapper.writeValueAsString(configMap)}")
    }
}
