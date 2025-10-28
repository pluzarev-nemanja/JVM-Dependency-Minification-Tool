package org.example.domain.repository

import java.io.File

interface MinifierRepository {
    suspend fun createMinifiedJar(outputJar: File, rulesFileName: String): File?
}