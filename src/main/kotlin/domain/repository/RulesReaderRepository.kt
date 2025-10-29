package org.example.domain.repository

import org.example.domain.model.DeclarationSignature

interface RulesReaderRepository {
    suspend fun readRulesFromFile(fileName: String): Set<DeclarationSignature>
}