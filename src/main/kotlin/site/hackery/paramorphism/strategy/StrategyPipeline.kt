package site.hackery.paramorphism.strategy

import site.hackery.paramorphism.config.ConfigDecoder
import site.hackery.paramorphism.config.ElementMask
import site.hackery.paramorphism.config.ParamorphismConfig
import site.hackery.paramorphism.strategy.debug.DebugInfoScrubbingStrategy
import site.hackery.paramorphism.strategy.indirection.FieldAccessIndirectionStrategy
import site.hackery.paramorphism.strategy.indirection.MethodCallIndirectionStrategy
import site.hackery.paramorphism.strategy.indirection.StringIndirectionStrategy
import site.hackery.paramorphism.strategy.kotlin.KotlinIntrinsicsConcealmentStrategy
import site.hackery.paramorphism.strategy.kotlin.KotlinMetadataScrubbingStrategy
import site.hackery.paramorphism.strategy.renaming.RenamingStrategy
import site.hackery.paramorphism.util.RandomContext
import site.hackery.paramorphism.util.context.MutableObfuscationContext
import site.hackery.paramorphism.util.context.ObfuscationContext
import site.hackery.paramorphism.util.logging.PerformanceProfiler

class StrategyPipeline(context: ObfuscationContext) {
    private val config: ParamorphismConfig = context.config
    private val randomProvider: RandomContext = context.getService(RandomContext::class.java)
    private val strategyMasks = LinkedHashMap<Strategy, ElementMask>()
    private val passes: List<StrategyPass>

    init {
        val flags = config.flags.get()!!
        val builtPasses = ArrayList<StrategyPass>()

        fun addPass(name: String, configure: StrategyPass.() -> Unit) {
            val pass = StrategyPass(name, ArrayList())
            pass.configure()
            builtPasses.add(pass)
        }

        fun StrategyPass.appendIfEnabled(strategy: Strategy, defaultEnabled: Boolean = true) {
            val enabled = config.getValue("${strategy.configurationKey()}.enabled", Boolean::class.javaObjectType)
                ?: defaultEnabled
            if (enabled) {
                add(strategy)
            }
        }

        addPass("Metadata Scrubbing") {
            appendIfEnabled(DebugInfoScrubbingStrategy(randomProvider.getRandom()))
            val kotlinEnabled = flags["kotlin"] ?: false
            appendIfEnabled(KotlinMetadataScrubbingStrategy(), kotlinEnabled)
            appendIfEnabled(KotlinIntrinsicsConcealmentStrategy(), kotlinEnabled)
        }

        addPass("Remapper") {
            appendIfEnabled(RenamingStrategy())
        }

        addPass("Indirection") {
            appendIfEnabled(MethodCallIndirectionStrategy(randomProvider.getRandom()))
            appendIfEnabled(FieldAccessIndirectionStrategy(randomProvider.getRandom()))
            appendIfEnabled(StringIndirectionStrategy(randomProvider.getRandom()))
        }

        builtPasses.removeIf { it.isEmpty() }
        this.passes = builtPasses
    }

    fun run(context: ObfuscationContext, mutableContext: MutableObfuscationContext) {
        for (strategy in passes.flatten()) {
            ConfigDecoder.elementMaskDecoder.decode(config, "${strategy.configurationKey()}.mask")?.let { mask ->
                strategyMasks[strategy] = mask
            }
        }

        var passNumber = 0
        for (pass in passes) {
            if (passes.size != 1) {
                PerformanceProfiler.beginPhase("Pass #${++passNumber}: ${pass.name}")
            }

            PerformanceProfiler.measurePhase("Setup") {
                for (strategy in pass) {
                    PerformanceProfiler.measurePhase(strategy.name) {
                        mutableContext.localMask = strategyMasks[strategy]
                        strategy.initialize(context)
                    }
                }
            }

            PerformanceProfiler.measurePhase("Processing") {
                PerformanceProfiler.measureSections {
                    for ((className, initialNode) in context.classes.entries().toList()) {
                        var currentNode = initialNode
                        for (strategy in pass) {
                            val localMask = strategyMasks[strategy]
                            val matchesMasks = context.globalMask.matches(className) &&
                                (localMask?.matches(className) ?: true)
                            if (strategy.runsOnExcludedClasses() || matchesMasks) {
                                PerformanceProfiler.switchSection(strategy.name)
                                mutableContext.localMask = localMask
                                currentNode = strategy.transform(currentNode, context)
                            }
                        }
                        context.classes.put(className, currentNode)
                    }
                }
            }

            PerformanceProfiler.measurePhase("Finalization") {
                for (strategy in pass) {
                    PerformanceProfiler.measurePhase(strategy.name) {
                        mutableContext.localMask = strategyMasks[strategy]
                        strategy.finish(context)
                    }
                }
            }

            if (passes.size != 1) {
                PerformanceProfiler.endPhase()
            }
        }

        strategyMasks.clear()
    }
}
