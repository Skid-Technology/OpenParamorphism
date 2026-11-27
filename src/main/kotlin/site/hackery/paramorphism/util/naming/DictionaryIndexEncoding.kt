package site.hackery.paramorphism.util.naming

import java.util.Random

object DictionaryIndexEncoding {
    fun identityIndices(size: Int): IntArray = IntArray(size) { it }

    fun shuffleIndices(size: Int, random: Random): IntArray {
        val indices = identityIndices(size)
        for (i in indices.indices) {
            val swapIndex = random.nextInt(size)
            val tmp = indices[i]
            indices[i] = indices[swapIndex]
            indices[swapIndex] = tmp
        }
        return indices
    }

    fun tokenAt(dictionary: NameDictionary, index: Int, permutation: IntArray): String =
        dictionary.tokens[permutation[index]]
}
