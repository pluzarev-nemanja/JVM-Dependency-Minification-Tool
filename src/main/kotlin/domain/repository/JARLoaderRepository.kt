package org.example.domain.repository

import java.io.File
import java.net.URLClassLoader

interface JARLoaderRepository {
    suspend fun loadJars(): URLClassLoader
}