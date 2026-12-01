package com.jaswanth.panda.command

import java.io.File

/**
 * Abstraction for reading command-pack JSON files from either Android assets
 * or a local filesystem/classpath directory on desktop.
 */
interface CommandPackSource {
    fun readText(relativePath: String): String?
    fun listDirs(relativePath: String): List<String>
}

class FileSystemPackSource(private val rootDir: File) : CommandPackSource {
    override fun readText(relativePath: String): String? {
        val file = File(rootDir, relativePath)
        return if (file.isFile) file.readText(Charsets.UTF_8) else null
    }

    override fun listDirs(relativePath: String): List<String> {
        val dir = File(rootDir, relativePath)
        if (!dir.isDirectory) return emptyList()
        return dir.listFiles()?.filter { it.isDirectory }?.map { it.name } ?: emptyList()
    }
}
