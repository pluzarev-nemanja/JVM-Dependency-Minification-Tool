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

    private fun getAllDependencyJars(): List<File> {
        val classPath = System.getProperty("java.class.path")
        return classPath
            .split(File.pathSeparator)
            .map { File(it) }
            .filter { it.exists() && it.extension == "jar" }
    }
}