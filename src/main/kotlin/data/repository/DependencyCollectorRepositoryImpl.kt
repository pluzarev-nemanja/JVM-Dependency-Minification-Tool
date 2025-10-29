package org.example.data.repository

import org.example.domain.repository.DependencyCollectorRepository
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type
import org.objectweb.asm.tree.*

class DependencyCollectorRepositoryImpl : DependencyCollectorRepository {

    override fun collectReachableClasses(
        classMap: Map<String, ClassNode>,
        initialClasses: Set<String>
    ): Set<String> {
        val reachable = initialClasses.toMutableSet()
        val toProcess = ArrayDeque(initialClasses)

        fun addDependency(internalName: String?) {
            if (internalName == null) return
            if (!internalName.contains('/')) return
            if (internalName !in reachable && classMap.containsKey(internalName)) {
                reachable.add(internalName)
                toProcess.add(internalName)
            }
        }

        while (toProcess.isNotEmpty()) {
            val current = toProcess.removeFirst()
            val classNode = classMap[current] ?: continue

            listOfNotNull(classNode.superName)
                .plus(classNode.interfaces ?: emptyList())
                .forEach(::addDependency)

            classNode.fields?.forEach { f ->
                val type = Type.getType((f as FieldNode).desc)
                addDependency(type.internalName)
            }

            classNode.methods?.forEach { m ->
                val mn = m as MethodNode
                val methodType = Type.getMethodType(mn.desc)
                addDependency(methodType.returnType.internalName)
                methodType.argumentTypes.forEach { addDependency(it.internalName) }

                mn.instructions?.forEach { insn ->
                    when (insn.opcode) {
                        Opcodes.NEW -> {
                            val typeInsn = insn as TypeInsnNode
                            addDependency(typeInsn.desc)
                        }

                        Opcodes.INVOKEVIRTUAL, Opcodes.INVOKESPECIAL,
                        Opcodes.INVOKESTATIC, Opcodes.INVOKEINTERFACE -> {
                            val mi = insn as MethodInsnNode
                            addDependency(mi.owner)
                        }

                        Opcodes.GETFIELD, Opcodes.PUTFIELD,
                        Opcodes.GETSTATIC, Opcodes.PUTSTATIC -> {
                            val fi = insn as FieldInsnNode
                            addDependency(fi.owner)
                        }
                    }
                }
            }
        }
        return reachable
    }
}