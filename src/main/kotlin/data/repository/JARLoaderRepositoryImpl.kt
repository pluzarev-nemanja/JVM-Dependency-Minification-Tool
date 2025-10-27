package org.example.data.repository

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.example.domain.repository.JARLoaderRepository
import java.io.File
import java.net.URLClassLoader

class JARLoaderRepositoryImpl : JARLoaderRepository {

    override suspend fun loadJars(): URLClassLoader = withContext(Dispatchers.IO) {
        val jarFiles = getAllDependencyJars()
        if (jarFiles.isEmpty()) {
            println("No dependency JARs found on classpath")
        }
        val urls = jarFiles.map { it.toURI().toURL() }.toTypedArray()
        URLClassLoader(urls, javaClass.classLoader)
    }

    private fun getAllDependencyJars(): List<File> = runCatching {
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