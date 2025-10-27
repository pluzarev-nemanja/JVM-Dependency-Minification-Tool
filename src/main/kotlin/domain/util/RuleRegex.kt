package org.example.domain.util

object RuleRegex {
    val CLASS_REGEX = Regex("""^([\w/.$]+)$""")
    val FIELD_REGEX = Regex("""^([\w/.$]+)#(\w+)$""")
    val METHOD_REGEX = Regex("""^([\w/.$]+)#(\w+)(\(.*)$""")
}