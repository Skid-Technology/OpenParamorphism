package site.hackery.paramorphism.util.naming

object NameDictionaries {
    val ALPHABET: NameDictionary = fromCharacters("abcdefghijklmnopqrstuvwxyz")
    val ALPHABET_UPPER: NameDictionary = fromCharacters("ABCDEFGHIJKLMNOPQRSTUVWXYZ")

    val JAVA_KEYWORDS: NameDictionary = NameDictionary(
        tokens = arrayOf(
            "abstract", "assert", "boolean", "break", "byte", "case", "catch", "char",
            "class", "const", "continue", "default", "do", "double", "else", "enum",
            "extends", "false", "final", "finally", "float", "for", "goto", "if",
            "implements", "import", "instanceof", "int", "interface", "long", "native", "new",
            "null", "package", "private", "protected", "public", "return", "short", "static",
            "strictfp", "super", "switch", "synchronized", "this", "throw", "throws", "transient",
            "true", "try", "void", "volatile", "while"
        ),
        separator = "\u00a0"
    )

    val ENTERPRISE: NameDictionary = NameDictionary(
        tokens = arrayOf(
            "Abstract", "Adapter", "Advisable", "Advisor", "Annotation", "Aspect", "Attribute",
            "Authentication", "Aware", "Based", "Batch", "Bean", "Bridge", "Broadcaster",
            "Business", "Callback", "Candidate", "Client", "Clone", "Collection", "Common",
            "Comparator", "Composer", "Composite", "Concrete", "Configuration", "Connection",
            "Consumer", "Container", "Context", "Data", "Database", "Decorator", "Definition",
            "Descriptor", "Dispatcher", "Distributed", "Driven", "Error", "Event", "Exception",
            "Exporter", "Expression", "Facade", "Factory", "Failure", "Field", "Filter",
            "Focus", "Generic", "Getter", "Global", "Helper", "HTTP", "Identifiable",
            "Identifier", "Importer", "Info", "Initializer", "Instance", "Interceptor",
            "Interface", "Interpreter", "Interruptible", "Invalid", "Invocation", "Iterable",
            "Iterator", "JDBC", "JMS", "List", "Listener", "Literal", "Management",
            "Manager", "Map", "Mapper", "Mapping", "Message", "Meta", "Method", "Mock",
            "Model", "Multipart", "Notification", "Object", "Observable", "Observer", "Order",
            "Parameter", "Parser", "Policy", "Pool", "Predicate", "Prepared", "Principal",
            "Printer", "Proccesor", "Producer", "Property", "Prototype", "Proxy", "Publisher",
            "Queue", "Readable", "Reflective", "Registry", "Remote", "Response", "Repository",
            "Request", "Resolver", "Rules", "Schema", "Scope", "Serializer", "Server",
            "Service", "Servlet", "Session", "Setter", "Simple", "Singleton", "State",
            "Stateless", "Statement", "Strategy", "String", "Stub", "Supported", "Tag",
            "Task", "Template", "Test", "Tests", "Thread", "Token", "Tokenizer",
            "Transaction", "Transactional", "Transformer", "Traversal", "Type", "Util",
            "Utilities", "Utils", "Value", "Visitor", "Watcher", "Worker", "Wrapper", "XML"
        ),
        defaultInflation = 3
    )

    val dictionaries: Map<String, NameDictionary> = mapOf(
        "alphabet" to ALPHABET,
        "alphabet_upper" to ALPHABET_UPPER,
        "java_keywords" to JAVA_KEYWORDS,
        "enterprise" to ENTERPRISE
    )

    private fun fromCharacters(characters: String): NameDictionary =
        NameDictionary(characters.toCharArray().map { it.toString() }.toTypedArray())
}
