package org.example.domain.repository

import java.io.File

interface JARLoaderRepository {
    suspend fun loadJars(): List<File>
}