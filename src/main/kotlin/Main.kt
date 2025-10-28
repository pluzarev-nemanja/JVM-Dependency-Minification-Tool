package org.example

import kotlinx.coroutines.runBlocking
import org.example.data.repository.JARLoaderRepositoryImpl
import org.example.data.repository.MinifierRepositoryImpl
import org.example.data.repository.RulesReaderRepositoryImpl
import java.io.File

fun main() = runBlocking{
    val jarLoaderRepository = JARLoaderRepositoryImpl()
    val rulesRepo = RulesReaderRepositoryImpl()

    val minifier = MinifierRepositoryImpl(jarLoaderRepository, rulesRepo)

    val outputFile = File("build/minified-output.jar")
    val result = minifier.createMinifiedJar(outputFile, "rules.txt")

    if (result != null) {
        println("✅ Minified JAR created: ${result.absolutePath}")
    } else {
        println("❌ Minification failed")
    }
}