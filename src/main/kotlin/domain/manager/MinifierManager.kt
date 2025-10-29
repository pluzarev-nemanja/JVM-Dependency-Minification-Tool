package org.example.domain.manager

import java.io.File

interface MinifierManager {
    suspend fun createMinifiedJar(outputJar: File, rulesFileName: String): File?
}