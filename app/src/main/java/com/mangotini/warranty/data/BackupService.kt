package com.mangotini.warranty.data

import android.content.Context
import com.mangotini.warranty.photo.PhotoStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class ImportSession(
    val id: String,
    val data: BackupData,
    val stagingDir: File
) {
    val itemCount: Int get() = data.items.size
    val photoCount: Int get() = data.referencedPhotos.size
}

/** One zip with backup.json and the two optional photos per item. */
class BackupService(
    private val context: Context,
    private val repository: WarrantyRepository,
    private val settingsRepository: SettingsRepository,
    private val photoStore: PhotoStore
) {
    suspend fun exportTo(output: OutputStream) = withContext(Dispatchers.IO) {
        val items = repository.getAll()
        val settings = settingsRepository.settings.first()
        // Only list photos that really exist, so an old missing file cannot break a backup.
        val exportItems = items.map { item ->
            item.copy(
                receiptPhoto = item.receiptPhoto?.takeIf { photoStore.exists(it) },
                itemPhoto = item.itemPhoto?.takeIf { photoStore.exists(it) }
            )
        }
        val json = BackupCodec.encode(
            items = exportItems,
            settings = BackupSettings(settings.remindersEnabled, settings.reminderLeadDays),
            exportedAtEpochMs = System.currentTimeMillis()
        )
        val photoNames = exportItems.flatMap { listOfNotNull(it.receiptPhoto, it.itemPhoto) }.distinct()

        ZipOutputStream(BufferedOutputStream(output)).use { zip ->
            zip.putNextEntry(ZipEntry("backup.json"))
            zip.write(json.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            for (name in photoNames) {
                zip.putNextEntry(ZipEntry("photos/$name"))
                photoStore.file(name).inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }

    /** Checks the whole zip and stages its photos. Nothing local changes yet. */
    suspend fun prepareImport(input: InputStream): ImportSession = withContext(Dispatchers.IO) {
        val id = UUID.randomUUID().toString()
        val dir = File(context.cacheDir, "import-$id").apply { mkdirs() }
        val photosDir = File(dir, "photos").apply { mkdirs() }
        try {
            var jsonBytes: ByteArray? = null
            val photoNames = HashSet<String>()
            var entries = 0
            var totalBytes = 0L

            ZipInputStream(input).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    entries++
                    if (entries > MAX_ENTRIES) throw BackupException("This backup has too many files.")
                    if (entry.isDirectory) {
                        zip.closeEntry()
                        continue
                    }
                    when {
                        entry.name == "backup.json" -> {
                            if (jsonBytes != null) throw BackupException("This backup has two data files.")
                            jsonBytes = readBounded(zip, MAX_JSON_BYTES, "The backup data is too large.")
                            totalBytes = checkedTotal(totalBytes, jsonBytes.size.toLong())
                        }
                        entry.name.startsWith("photos/") -> {
                            val name = entry.name.removePrefix("photos/")
                            if (!BackupCodec.isValidPhotoName(name)) {
                                throw BackupException("This backup has an unsafe photo name.")
                            }
                            if (!photoNames.add(name)) {
                                throw BackupException("This backup has two photos with the same name.")
                            }
                            val target = File(photosDir, name)
                            val copied = copyBounded(zip, target, MAX_PHOTO_BYTES)
                            totalBytes = checkedTotal(totalBytes, copied)
                            if (!hasJpegHeader(target)) {
                                throw BackupException("This backup has a photo that is not a JPEG.")
                            }
                        }
                        else -> throw BackupException("This backup has an unexpected file: ${entry.name}")
                    }
                    zip.closeEntry()
                }
            }

            val bytes = jsonBytes ?: throw BackupException("This backup has no data file.")
            val data = BackupCodec.decode(bytes.toString(Charsets.UTF_8))
            for (name in data.referencedPhotos) {
                if (!File(photosDir, name).isFile) {
                    throw BackupException("This backup is missing a photo.")
                }
            }
            ImportSession(id, data, dir)
        } catch (error: BackupException) {
            dir.deleteRecursively()
            throw error
        } catch (error: Exception) {
            dir.deleteRecursively()
            throw BackupException("This backup file is damaged or not a Warranty Keeper backup.")
        }
    }

    /** Replaces local data with a checked session. Returns the number of imported items. */
    suspend fun commitImport(session: ImportSession): Int {
        val stagedPhotos = File(session.stagingDir, "photos")
        val newNames = session.data.referencedPhotos
        val existed = newNames.filter { photoStore.exists(it) }.toSet()
        try {
            photoStore.photosDir.mkdirs()
            for (name in newNames) {
                File(stagedPhotos, name).copyTo(photoStore.file(name), overwrite = true)
            }
            repository.replaceAll(session.data.items)
            settingsRepository.setRemindersEnabled(session.data.settings.remindersEnabled)
            settingsRepository.setReminderLeadDays(session.data.settings.reminderLeadDays)
        } catch (error: Exception) {
            for (name in newNames) {
                if (name !in existed) photoStore.delete(name)
            }
            throw BackupException("Could not import this backup. Your current data was kept.")
        }
        photoStore.keepOnly(newNames)
        session.stagingDir.deleteRecursively()
        return session.itemCount
    }

    fun discardImport(session: ImportSession) {
        session.stagingDir.deleteRecursively()
    }

    private fun readBounded(input: InputStream, maxBytes: Int, message: String): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > maxBytes) throw BackupException(message)
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }

    private fun copyBounded(input: InputStream, target: File, maxBytes: Int): Long {
        var total = 0L
        val buffer = ByteArray(32 * 1024)
        FileOutputStream(target).use { output ->
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                total += read
                if (total > maxBytes) throw BackupException("This backup has a photo that is too large.")
                output.write(buffer, 0, read)
            }
        }
        if (total <= 0L) throw BackupException("This backup has an empty photo.")
        return total
    }

    private fun checkedTotal(current: Long, add: Long): Long {
        val size = if (add > 0L) add else 0L
        if (current + size > MAX_TOTAL_BYTES) throw BackupException("This backup is too large.")
        return current + size
    }

    private fun hasJpegHeader(file: File): Boolean {
        val header = ByteArray(3)
        val read = file.inputStream().use { it.read(header) }
        return read == 3 && header[0] == 0xFF.toByte() && header[1] == 0xD8.toByte() && header[2] == 0xFF.toByte()
    }

    private companion object {
        const val MAX_ENTRIES = 10_001
        const val MAX_JSON_BYTES = 2 * 1024 * 1024
        const val MAX_PHOTO_BYTES = 10 * 1024 * 1024
        const val MAX_TOTAL_BYTES = 250L * 1024L * 1024L
    }
}
