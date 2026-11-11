package gg.top.minecraft.auth

import java.io.FileOutputStream
import java.io.IOException
import java.nio.channels.FileChannel
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import java.util.Properties

class CredentialStore(private val file: Path) {
    companion object {
        const val FILE_NAME = "credentials.properties"
    }

    /** Returns null when the file is missing; a file that exists but cannot be read throws and is left untouched. */
    fun load(): Credentials? {
        if (Files.notExists(file)) return null
        val properties = Properties()
        try {
            Files.newInputStream(file).use { properties.load(it) }
        } catch (e: IllegalArgumentException) {
            throw IOException("not a valid properties file: ${e.message}")
        }

        fun value(key: String): String? = properties.getProperty(key)?.ifEmpty { null }
        return Credentials(
            installationId = value("installation-id") ?: throw IOException("installation-id is missing"),
            projectId = value("project-id"),
            accessToken = value("access-token"),
            accessTokenExpiresAt = value("access-token-expires-at")
                ?.let { it.toLongOrNull() ?: throw IOException("access-token-expires-at is not a number") } ?: 0,
            refreshToken = value("refresh-token"),
            scope = value("scope"),
        )
    }

    fun save(credentials: Credentials) {
        val properties = Properties()
        properties["installation-id"] = credentials.installationId
        credentials.projectId?.let { properties["project-id"] = it }
        credentials.accessToken?.let { properties["access-token"] = it }
        properties["access-token-expires-at"] = credentials.accessTokenExpiresAt.toString()
        credentials.refreshToken?.let { properties["refresh-token"] = it }
        credentials.scope?.let { properties["scope"] = it }

        val dir = file.toAbsolutePath().parent
        Files.createDirectories(dir)
        // On POSIX file systems createTempFile creates the file as rw-------.
        val temp = Files.createTempFile(dir, FILE_NAME, ".tmp")
        try {
            FileOutputStream(temp.toFile()).use {
                properties.store(it, null)
                it.fd.sync()
            }
            try {
                Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE)
            } catch (e: AtomicMoveNotSupportedException) {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING)
            }
            // Makes the rename survive a power loss, so a consumed refresh token cannot come back.
            try {
                FileChannel.open(dir, StandardOpenOption.READ).use { it.force(true) }
            } catch (e: IOException) {
                // Windows cannot open a directory.
            }
        } finally {
            Files.deleteIfExists(temp)
        }
    }

    fun delete() {
        Files.deleteIfExists(file)
    }
}
