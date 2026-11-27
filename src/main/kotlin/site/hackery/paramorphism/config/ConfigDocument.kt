package site.hackery.paramorphism.config

import com.fasterxml.jackson.core.type.TypeReference
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.MapperFeature
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.json.JsonMapper
import com.fasterxml.jackson.databind.node.MissingNode
import com.fasterxml.jackson.dataformat.yaml.YAMLMapper
import java.io.File

abstract class ConfigDocument(val file: File) {
    private val mapper: ObjectMapper = when (file.extension.lowercase()) {
        "json" -> JsonMapper.builder().enable(MapperFeature.ACCEPT_CASE_INSENSITIVE_ENUMS).build()
        else -> YAMLMapper.builder().enable(MapperFeature.ACCEPT_CASE_INSENSITIVE_ENUMS).build()
    }

    private val rootNode: JsonNode = mapper.readTree(file)

    private fun <T> convertValue(node: JsonNode, type: Class<T>): T? {
        if (node.isMissingNode || node.isNull) {
            return null
        }
        return try {
            mapper.treeToValue(node, type)
        } catch (_: Exception) {
            null
        }
    }

    private fun <T> convertValue(node: JsonNode, typeReference: TypeReference<T>): T? {
        if (node.isMissingNode || node.isNull) {
            return null
        }
        return try {
            mapper.convertValue(node, typeReference)
        } catch (_: Exception) {
            null
        }
    }

    private fun findNode(key: String): JsonNode {
        var current: JsonNode? = rootNode
        for (segment in key.split('.')) {
            current = current?.get(segment)
        }
        return current ?: MissingNode.getInstance()
    }

    fun <T> getValue(key: String, type: Class<T>): T? = convertValue(findNode(key), type)

    fun <T> getValue(key: String, typeReference: TypeReference<T>): T? = convertValue(findNode(key), typeReference)

    fun resolvePath(path: String): File {
        val candidate = File(path)
        return if (candidate.isAbsolute) candidate else File(file.parentFile, path)
    }
}
