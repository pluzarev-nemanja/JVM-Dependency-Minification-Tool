package org.example.data.repository

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.example.domain.model.DeclarationSignature
import org.example.domain.repository.RulesReaderRepository
import org.example.domain.util.RuleRegex.CLASS_REGEX
import org.example.domain.util.RuleRegex.FIELD_REGEX
import org.example.domain.util.RuleRegex.METHOD_REGEX
import java.io.File

class RulesReaderRepositoryImpl() : RulesReaderRepository {

    override suspend fun readRulesFromFile(fileName: String): Set<DeclarationSignature> =
        withContext(Dispatchers.IO) {
            runCatching {
                val inputStream = this@RulesReaderRepositoryImpl::class.java.getResourceAsStream("/$fileName")
                    ?: throw IllegalArgumentException("Resource $fileName not found")
                inputStream.bufferedReader().use { reader ->
                    reader.lineSequence()
                        .map { it.trim() }
                        .filter { it.isNotEmpty() && !it.startsWith("#") }
                        .mapNotNull { parseLine(it) }
                        .toSet()
                }
            }.onFailure {
                println("${this@RulesReaderRepositoryImpl::class.simpleName} Error occurred: ${it.message}")
            }.getOrDefault(emptySet())
        }

    private fun parseLine(line: String): DeclarationSignature? =
        when {
            CLASS_REGEX.matches(line) -> {
                CLASS_REGEX.find(line)?.destructured?.let {
                    val (name) = it
                    DeclarationSignature.Class(name)
                }
            }

            FIELD_REGEX.matches(line) -> {
                FIELD_REGEX.find(line)?.destructured?.let {
                    val (owner, field) = it
                    DeclarationSignature.Field(owner, field)
                }
            }

            METHOD_REGEX.matches(line) -> {
                METHOD_REGEX.find(line)?.destructured?.let {
                    val (owner, name, desc) = it
                    DeclarationSignature.Method(owner, name, desc)
                }
            }

            else -> {
                println("${this@RulesReaderRepositoryImpl::class.simpleName} Invalid line ignored: $line")
                null
            }
        }
}