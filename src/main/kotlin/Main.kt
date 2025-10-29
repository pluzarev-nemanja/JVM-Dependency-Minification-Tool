package org.example

import kotlinx.coroutines.runBlocking
import org.example.data.manager.MinifierManagerImpl
import org.example.data.repository.DependencyCollectorRepositoryImpl
import org.example.data.repository.JARLoaderRepositoryImpl
import org.example.data.repository.RulesReaderRepositoryImpl
import java.io.File

fun main() = runBlocking {
    val minifier = MinifierManagerImpl(
        JARLoaderRepositoryImpl(),
        RulesReaderRepositoryImpl(),
        DependencyCollectorRepositoryImpl()
    )
    val result = minifier.createMinifiedJar(
        File("build/minified-output.jar"),
        "rules.txt"
    )
    result?.let {
        println("✅ Minified JAR created: ${result.absolutePath}")
    } ?: run {
        println("❌ Minification failed")
    }
}