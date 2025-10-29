package org.example.data.repository

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.example.domain.repository.JARLoaderRepository
import java.io.File

class JARLoaderRepositoryImpl : JARLoaderRepository {

    override suspend fun loadJars(): List<File> = withContext(Dispatchers.IO) {
        runCatching {
            System.getProperty("java.class.path")
                .split(File.pathSeparator)
                .map { File(it) }
                .filter { it.exists() && it.extension == "jar" }
        }.onFailure { error ->
            println("[JAR-LOADER][ERROR] Failed to read classpath: ${error.message}")
            error.printStackTrace()
        }.onSuccess { jars ->
            println("[JAR-LOADER] Found ${jars.size} JAR(s) on classpath")
            jars.forEach { println(" - ${it.absolutePath}") }
        }.getOrDefault(emptyList())
    }
}