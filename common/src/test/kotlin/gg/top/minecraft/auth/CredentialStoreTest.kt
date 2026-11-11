package gg.top.minecraft.auth

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.io.IOException
import java.nio.file.FileSystems
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions
import kotlin.io.path.exists
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.readBytes
import kotlin.io.path.writeBytes

class CredentialStoreTest {
    @TempDir
    lateinit var dir: Path

    private val full = Credentials(
        installationId = "0f8fad5b-d9cb-469f-a165-70867728950e",
        projectId = "1234567890123456789",
        accessToken = "access-token-value",
        accessTokenExpiresAt = 1_800_000_000,
        refreshToken = "refresh-token-value",
        scope = "user.projects.write project.information.write project.metrics.write",
    )

    private val file get() = dir.resolve(CredentialStore.FILE_NAME)

    @Test
    fun roundTripsEveryField() {
        val store = CredentialStore(file)

        store.save(full)
        assertEquals(full, store.load())

        val minimal = Credentials("0f8fad5b-d9cb-469f-a165-70867728950e")
        store.save(minimal)
        assertEquals(minimal, CredentialStore(file).load())
    }

    @Test
    fun saveLeavesNoTempFile() {
        val store = CredentialStore(file)

        store.save(full)
        store.save(full.copy(accessToken = "rotated"))

        assertEquals(listOf(file), dir.listDirectoryEntries())
    }

    @Test
    fun saveIsOwnerOnlyOnPosix() {
        assumeTrue(FileSystems.getDefault().supportedFileAttributeViews().contains("posix"))

        CredentialStore(file).save(full)

        assertEquals(PosixFilePermissions.fromString("rw-------"), Files.getPosixFilePermissions(file))
    }

    @Test
    fun garbageFileThrowsAndIsLeftUnchanged() {
        // A malformed \u escape makes java.util.Properties throw IllegalArgumentException; the bytes are not valid UTF-8 either.
        val garbage = "\\uZZZZ".toByteArray(Charsets.ISO_8859_1) + byteArrayOf(0, -1, -2)
        file.writeBytes(garbage)

        assertThrows<IOException> { CredentialStore(file).load() }
        assertArrayEquals(garbage, file.readBytes())
    }

    @Test
    fun fileWithoutInstallationIdThrowsAndIsLeftUnchanged() {
        val content = "project-id=1234567890123456789\naccess-token=abc\nrefresh-token=def\n".toByteArray(Charsets.UTF_8)
        file.writeBytes(content)

        assertThrows<IOException> { CredentialStore(file).load() }
        assertArrayEquals(content, file.readBytes())
    }

    @Test
    fun missingFileLoadsAsNull() {
        assertNull(CredentialStore(file).load())
    }

    @Test
    fun deleteRemovesTheFile() {
        val store = CredentialStore(file)
        store.save(full)

        store.delete()

        assertFalse(file.exists())
        assertNull(store.load())
    }
}
