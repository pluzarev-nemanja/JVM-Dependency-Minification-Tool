package org.example.domain.repository

import org.objectweb.asm.tree.ClassNode

interface DependencyCollectorRepository {
    fun collectReachableClasses(
        classMap: Map<String, ClassNode>,
        initialClasses: Set<String>
    ): Set<String>
}