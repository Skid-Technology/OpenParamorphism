package site.hackery.paramorphism.strategy

class StrategyPass(
    val name: String,
    private val strategies: MutableList<Strategy>
) : MutableList<Strategy> by strategies
