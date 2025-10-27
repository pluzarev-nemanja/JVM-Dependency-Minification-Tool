package org.example.domain.model

sealed interface DeclarationSignature {
    data class Class(val internalName: String) : DeclarationSignature
    data class Field(val owner: String, val name: String) : DeclarationSignature
    data class Method(val owner: String, val name: String, val desc: String) : DeclarationSignature
}