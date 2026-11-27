package site.hackery.paramorphism.util.naming

import site.hackery.paramorphism.strategy.renaming.tree.MappingElementKind
import java.util.Random

class NameGenerator(
    private val dictionaries: Array<NameDictionary>,
    private val inflation: Int? = null,
    private val prefixes: Array<String?> = arrayOfNulls(4),
    private val suffixes: Array<String?> = arrayOfNulls(4),
    private val shuffle: Boolean = false
) {
    lateinit var random: Random
    var prefixClassNamesWithNul: Boolean = false

    private val inflationRandom = Random(0L)
    private val indexPermutations = LinkedHashMap<Pair<NameDictionary, Int>, IntArray>()

    private fun dictionaryFor(kind: MappingElementKind): NameDictionary =
        dictionaries[minOf(kind.ordinal, dictionaries.lastIndex)]

    private fun permutationFor(dictionary: NameDictionary, generation: Int): IntArray {
        val cacheKey = dictionary to generation
        return indexPermutations.getOrPut(cacheKey) {
            if (shuffle) {
                DictionaryIndexEncoding.shuffleIndices(dictionary.tokens.size, random)
            } else {
                DictionaryIndexEncoding.identityIndices(dictionary.tokens.size)
            }
        }
    }

    fun generateName(generation: Int, index: Int, kind: MappingElementKind): String? {
        if (index < 0) {
            return null
        }
        val dictionary = dictionaryFor(kind)
        val inflationCount = inflation ?: dictionary.defaultInflation
        val permutation = permutationFor(dictionary, generation)
        val builder = StringBuilder()

        if (inflationCount != 0) {
            inflationRandom.setSeed(index.toLong())
            repeat(inflationCount) {
                val randomToken = DictionaryIndexEncoding.tokenAt(
                    dictionary,
                    inflationRandom.nextInt(dictionary.tokens.size),
                    permutation
                )
                builder.insert(0, randomToken)
                builder.insert(0, dictionary.separator)
            }
        }

        var remaining = index
        if (remaining == 0) {
            builder.insert(0, DictionaryIndexEncoding.tokenAt(dictionary, 0, permutation))
        }
        while (remaining > 0) {
            val digit = remaining % dictionary.tokens.size
            remaining /= dictionary.tokens.size
            builder.insert(0, DictionaryIndexEncoding.tokenAt(dictionary, digit, permutation))
            if (remaining != 0) {
                builder.insert(0, dictionary.separator)
            }
        }

        suffixes[kind.ordinal]?.let { builder.append(it) }
        prefixes[kind.ordinal]?.let { builder.insert(0, it) }

        if (prefixClassNamesWithNul && (kind == MappingElementKind.CLASS || kind == MappingElementKind.PACKAGE)) {
            builder.insert(0, '\u0000')
        }

        return builder.toString()
    }
}
