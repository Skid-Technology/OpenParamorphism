package site.hackery.paramorphism.config

import com.fasterxml.jackson.core.type.TypeReference
import site.hackery.paramorphism.util.maven.MavenLibraryResolver
import site.hackery.paramorphism.util.naming.NameDictionaries
import site.hackery.paramorphism.util.naming.NameDictionary
import site.hackery.paramorphism.util.naming.NameGenerator
import java.io.File

interface ConfigDecoder<T> {
    fun decode(document: ConfigDocument, key: String): T?

    companion object {
        val stringDecoder: ScalarConfigDecoder<String> = ScalarConfigDecoder(String::class)
        val stringArrayDecoder: ScalarConfigDecoder<Array<String>> = ScalarConfigDecoder(Array<String>::class)
        val integerDecoder: ScalarConfigDecoder<Int> = ScalarConfigDecoder(Int::class)
        val booleanDecoder: ScalarConfigDecoder<Boolean> = ScalarConfigDecoder(Boolean::class)

        val fileDecoder: ConfigDecoder<File> = object : ConfigDecoder<File> {
            override fun decode(document: ConfigDocument, key: String): File? =
                document.getValue(key, String::class.java)?.let { document.resolvePath(it) }
        }

        val fileArrayDecoder: ConfigDecoder<Array<File>> = object : ConfigDecoder<Array<File>> {
            override fun decode(document: ConfigDocument, key: String): Array<File>? {
                val paths = document.getValue(key, Array<String>::class.java) ?: return null
                return paths.map { document.resolvePath(it) }.toTypedArray()
            }
        }

        val elementMaskDecoder: ConfigDecoder<ElementMask> = object : ConfigDecoder<ElementMask> {
            override fun decode(document: ConfigDocument, key: String): ElementMask? {
                val includes = stringArrayDecoder.decode(document, "$key.include") ?: emptyArray()
                val excludes = stringArrayDecoder.decode(document, "$key.exclude") ?: emptyArray()
                return if (includes.isEmpty() && excludes.isEmpty()) null else ElementMask(includes, excludes)
            }
        }

        val nameAffixDecoder: ConfigDecoder<Array<String?>> = object : ConfigDecoder<Array<String?>> {
            override fun decode(document: ConfigDocument, key: String): Array<String?>? {
                val map = document.getValue(key, object : TypeReference<Map<String, String>>() {}) ?: return null
                val defaultAffix = map["all"]
                val scopes = arrayOf("packages", "classes", "fields", "methods")
                return Array(scopes.size) { index -> map[scopes[index]] ?: defaultAffix }
            }
        }

        val dictionaryArrayDecoder: ConfigDecoder<Array<NameDictionary>> = object : ConfigDecoder<Array<NameDictionary>> {
            override fun decode(document: ConfigDocument, key: String): Array<NameDictionary> {
                val result = Array(4) { NameDictionaries.ALPHABET }
                val map = document.getValue(key, object : TypeReference<Map<String, String>>() {}) ?: return result
                fun resolve(scopeKey: String): NameDictionary? {
                    val spec = map[scopeKey] ?: return null
                    return NameDictionaries.dictionaries[spec]
                        ?: error("Invalid dictionary specifier: $spec")
                }

                val defaultDict = resolve("all")
                val scopes = arrayOf("packages", "classes", "fields", "methods")
                for (i in scopes.indices) {
                    val selected = resolve(scopes[i]) ?: defaultDict
                    if (selected != null) {
                        result[i] = selected
                    }
                }
                return result
            }
        }

        val nameGeneratorDecoder: ConfigDecoder<NameGenerator> = object : ConfigDecoder<NameGenerator> {
            override fun decode(document: ConfigDocument, key: String): NameGenerator {
                val dictionaries = dictionaryArrayDecoder.decode(document, "$key.dictionaries")
                    ?: Array(4) { NameDictionaries.ALPHABET }
                val inflation = document.getValue("$key.inflation", Int::class.javaObjectType)
                val prefixes = nameAffixDecoder.decode(document, "$key.prefixes") ?: arrayOfNulls(4)
                val suffixes = nameAffixDecoder.decode(document, "$key.suffixes") ?: arrayOfNulls(4)
                val shuffle = document.getValue("$key.shuffle", Boolean::class.javaObjectType) ?: true
                return NameGenerator(dictionaries, inflation, prefixes, suffixes, shuffle)
            }
        }

        val flagsDecoder: ConfigDecoder<ConfigFlags> = object : ConfigDecoder<ConfigFlags> {
            override fun decode(document: ConfigDocument, key: String): ConfigFlags {
                val map = document.getValue(key, object : TypeReference<Map<String, Boolean>>() {}) ?: emptyMap()
                return ConfigFlags(map)
            }
        }

        val mavenLibrariesDecoder: ConfigDecoder<Array<File>> = object : ConfigDecoder<Array<File>> {
            override fun decode(document: ConfigDocument, key: String): Array<File>? {
                val repos = document.getValue(key, object : TypeReference<Map<String, List<String>>>() {}) ?: return null
                val resolvedFiles = ArrayList<File>()
                for ((repoPath, coordinates) in repos) {
                    val resolver = MavenLibraryResolver(document.resolvePath(repoPath))
                    for (coord in coordinates) {
                        resolver.resolveArtifact(coord)?.let { resolvedFiles.add(it) }
                    }
                }
                return resolvedFiles.toTypedArray()
            }
        }
    }
}
