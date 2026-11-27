package site.hackery.paramorphism.config

class ConfigFlags(private val flags: Map<String, Boolean>) {
    operator fun get(flag: String): Boolean? = flags[flag]
}
