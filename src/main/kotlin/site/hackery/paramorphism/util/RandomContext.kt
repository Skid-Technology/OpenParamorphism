package site.hackery.paramorphism.util

import java.util.Random

class RandomContext(seed: Long) {
    private val random = Random(seed)

    fun getRandom(): Random = Random(random.nextLong())
}
