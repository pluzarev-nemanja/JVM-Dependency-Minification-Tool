package org.example.data.manager

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.example.domain.manager.MinifierManager
import org.example.domain.model.DeclarationSignature
import org.example.domain.repository.DependencyCollectorRepository
import org.example.domain.repository.JARLoaderRepository
import org.example.domain.repository.RulesReaderRepository
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.FieldNode
import org.objectweb.asm.tree.InsnList
import org.objectweb.asm.tree.InsnNode
import org.objectweb.asm.tree.LdcInsnNode
import org.objectweb.asm.tree.MethodNode
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.jar.JarEntry
import java.util.jar.JarFile
import java.util.jar.JarOutputStream

class MinifierManagerImpl(
    private val jarLoaderRepository: JARLoaderRepository,
    private val rulesReaderRepository: RulesReaderRepository,
    private val dependencyCollectorRepository: DependencyCollectorRepository
) : MinifierManager {

    override suspend fun createMinifiedJar(outputJar: File, rulesFileName: String): File? =
        withContext(Dispatchers.IO) {
            runCatching {
                val jarFiles = jarLoaderRepository.loadJars()
                if (jarFiles.isEmpty()) {
                    println("[Minifier] No JARs found on classpath")
                    return@withContext null
                }

                val rules = rulesReaderRepository.readRulesFromFile(rulesFileName)
                if (rules.isEmpty()) {
                    println("[Minifier] No rules in $rulesFileName")
                    return@withContext null
                }

                val classMap = loadAllClassesFromJars(jarFiles)
                val allowedFields = mutableMapOf<String, MutableSet<String>>()
                val allowedMethods = mutableMapOf<String, MutableSet<Pair<String, String>>>()
                val allowedClasses = mutableSetOf<String>()

                for (signature in rules) {
                    when (signature) {
                        is DeclarationSignature.Class -> allowedClasses.add(signature.internalName)
                        is DeclarationSignature.Field -> allowedFields.getOrPut(signature.owner) { mutableSetOf() }
                            .add(signature.name)

                        is DeclarationSignature.Method -> allowedMethods.getOrPut(signature.owner) { mutableSetOf() }
                            .add(signature.name to signature.desc)
                    }
                }

                allowedClasses.addAll(allowedFields.keys)
                allowedClasses.addAll(allowedMethods.keys)

                outputJar.parentFile?.mkdirs()
                val parentPath = outputJar.parentFile?.toPath() ?: File(".").toPath()
                val temp = Files.createTempFile(parentPath, "minified-", ".jar").toFile()
                val expandedClasses = dependencyCollectorRepository.collectReachableClasses(classMap, allowedClasses)
                println("[DependencyCollector] Expanded ${allowedClasses.size} → ${expandedClasses.size} reachable classes")

                expandedClasses.forEach { cls ->
                    if (cls !in allowedClasses) {
                        println("  → [Dependency] $cls")
                    }
                }
                val wrote = writeClassesToJar(
                    temp = temp,
                    allowedClasses = expandedClasses,
                    classMap = classMap,
                    allowedFields = allowedFields,
                    allowedMethods = allowedMethods
                )
                if (!wrote) throw IllegalStateException("Failed to write classes to temp jar")

                val moved = moveTempToOutput(temp, outputJar)
                if (!moved) throw IllegalStateException("Failed to move temp jar to output location")

                println("[Minifier] Minimized jar written to ${outputJar.absolutePath}")
                outputJar
            }.onFailure {
                println("[Minifier][ERROR] ${it.message}")
                it.printStackTrace()
            }.getOrNull()
        }

    private fun writeClassesToJar(
        temp: File,
        allowedClasses: Set<String>,
        classMap: Map<String, ClassNode>,
        allowedFields: Map<String, Set<String>>,
        allowedMethods: Map<String, Set<Pair<String, String>>>
    ): Boolean = runCatching {
        JarOutputStream(FileOutputStream(temp)).use { jarOut ->
            for (className in allowedClasses) {
                val original = classMap[className]
                if (original == null) {
                    println("[Minifier] Warning: class $className not found in scanned JARs")
                    continue
                }
                runCatching {
                    val copy = deepCopyClassNode(original)
                    copy.fields?.removeIf { f ->
                        val fn = f as FieldNode
                        val allowed = allowedFields[copy.name]
                        allowed != null && fn.name !in allowed || (allowed == null)
                    }
                    copy.methods?.removeIf { m ->
                        val mn = m as MethodNode
                        val isCtor = mn.name == "<init>" || mn.name == "<clinit>"
                        val allowedSet = allowedMethods[copy.name]
                        val allowed = allowedSet?.contains(mn.name to mn.desc) == true
                        !(isCtor || allowed)
                    }
                    copy.methods?.forEach { m ->
                        val mn = m as MethodNode
                        if (mn.name != "<init>" && mn.name != "<clinit>") stubMethod(mn)
                    }
                    writeClassEntry(copy, jarOut)
                }.onFailure { ex ->
                    println("[Minifier] Failed to process/write class $className: ${ex.message}")
                    ex.printStackTrace()
                }
            }
        }
    }.onFailure {
        println("[Minifier] Error while writing classes to temp jar: ${it.message}")
        it.printStackTrace()
    }.isSuccess

    private fun writeClassEntry(copy: ClassNode, jarOut: JarOutputStream) {
        val cw = ClassWriter(ClassWriter.COMPUTE_MAXS or ClassWriter.COMPUTE_FRAMES)
        copy.accept(cw)
        val bytes = cw.toByteArray()
        val entryName = "${copy.name}.class"
        val entry = JarEntry(entryName)
        jarOut.putNextEntry(entry)
        jarOut.write(bytes)
        jarOut.closeEntry()
    }

    private fun moveTempToOutput(temp: File, outputJar: File): Boolean = runCatching {
        Files.move(
            temp.toPath(),
            outputJar.toPath(),
            StandardCopyOption.REPLACE_EXISTING,
            StandardCopyOption.ATOMIC_MOVE
        )
    }.onFailure {
        println("[Minifier] Failed to move temp jar to output: ${it.message}")
        it.printStackTrace()
        Files.move(temp.toPath(), outputJar.toPath(), StandardCopyOption.REPLACE_EXISTING)
    }.isSuccess


    private fun loadAllClassesFromJars(jars: List<File>): Map<String, ClassNode> {
        val map = mutableMapOf<String, ClassNode>()
        jars.forEach { jarFile ->
            try {
                JarFile(jarFile).use { jf ->
                    jf.entries().asSequence()
                        .filter { it.name.endsWith(".class") }
                        .forEach { entry ->
                            jf.getInputStream(entry).use { input ->
                                val cr = ClassReader(input)
                                val cn = ClassNode()
                                cr.accept(cn, ClassReader.SKIP_DEBUG)
                                map.putIfAbsent(cn.name, cn)
                            }
                        }
                }
            } catch (t: Throwable) {
                println("[Minifier] Failed to read jar ${jarFile.absolutePath}: ${t.message}")
            }
        }
        return map
    }

    private fun stubMethod(method: MethodNode) {
        method.instructions?.clear()
        method.tryCatchBlocks?.clear()
        method.localVariables?.clear()

        val retType = Type.getReturnType(method.desc)
        val insns = InsnList()

        when (retType.sort) {
            Type.VOID -> insns.add(InsnNode(Opcodes.RETURN))
            Type.BOOLEAN, Type.BYTE, Type.CHAR, Type.SHORT, Type.INT -> {
                insns.add(InsnNode(Opcodes.ICONST_0))
                insns.add(InsnNode(Opcodes.IRETURN))
            }

            Type.LONG -> {
                insns.add(LdcInsnNode(0L))
                insns.add(InsnNode(Opcodes.LRETURN))
            }

            Type.FLOAT -> {
                insns.add(LdcInsnNode(0f))
                insns.add(InsnNode(Opcodes.FRETURN))
            }

            Type.DOUBLE -> {
                insns.add(LdcInsnNode(0.0))
                insns.add(InsnNode(Opcodes.DRETURN))
            }

            Type.OBJECT, Type.ARRAY -> {
                insns.add(InsnNode(Opcodes.ACONST_NULL))
                insns.add(InsnNode(Opcodes.ARETURN))
            }

            else -> insns.add(InsnNode(Opcodes.RETURN))
        }

        method.instructions = insns
    }

    private fun deepCopyClassNode(original: ClassNode): ClassNode {
        val cw = ClassWriter(0)
        original.accept(cw)
        val bytes = cw.toByteArray()
        val cr = ClassReader(bytes)
        val copy = ClassNode()
        cr.accept(copy, ClassReader.SKIP_DEBUG)
        return copy
    }
}