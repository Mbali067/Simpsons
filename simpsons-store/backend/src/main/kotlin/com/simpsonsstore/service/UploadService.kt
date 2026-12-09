package com.simpsonsstore.service

import com.simpsonsstore.config.AppProperties
import com.simpsonsstore.web.ApiException
import org.springframework.stereotype.Service
import org.springframework.web.multipart.MultipartFile
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.util.UUID

/**
 * Stores uploaded images. Safety rules:
 *  - the file type is decided from the file's first bytes, never from the name the client sent
 *  - the stored name is a random UUID, so client-supplied names never touch the file system
 *  - customer uploads live in their own folder, and designs may only reference the customer's own files
 */
@Service
class UploadService(props: AppProperties) {

    private val root: Path = Paths.get(props.uploads.dir).toAbsolutePath().normalize()

    fun saveCustomerImage(userId: Long, file: MultipartFile) = save("store/$userId", file)

    fun saveStaffImage(file: MultipartFile) = save("admin", file)

    /** Throws unless [url] points at an existing image uploaded by this customer. */
    fun requireOwnedByCustomer(userId: Long, url: String) {
        val pattern = Regex("^/uploads/store/$userId/$UUID_PATTERN\\.(png|jpg|webp)$")
        if (!pattern.matches(url)) throw ApiException.badRequest("Image must be one you uploaded through the upload endpoint")
        if (!Files.isRegularFile(root.resolve(url.removePrefix("/uploads/")).normalize())) {
            throw ApiException.badRequest("Uploaded image not found")
        }
    }

    private fun save(subDir: String, file: MultipartFile): String {
        if (file.isEmpty) throw ApiException.badRequest("No file received")
        val head = file.inputStream.use { it.readNBytes(12) }
        val ext = detectExtension(head) ?: throw ApiException.badRequest("Only PNG, JPEG or WebP images are allowed")
        val dir = root.resolve(subDir).normalize()
        check(dir.startsWith(root)) { "Upload path escaped the uploads folder" }
        Files.createDirectories(dir)
        val name = "${UUID.randomUUID()}.$ext"
        file.inputStream.use { Files.copy(it, dir.resolve(name)) }
        return "/uploads/$subDir/$name"
    }

    companion object {
        private const val UUID_PATTERN = "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"

        /** Returns the file extension for a supported image type, or null. */
        fun detectExtension(head: ByteArray): String? {
            fun at(i: Int) = head.getOrNull(i)?.toInt()?.and(0xFF) ?: -1
            return when {
                at(0) == 0x89 && at(1) == 0x50 && at(2) == 0x4E && at(3) == 0x47 -> "png"
                at(0) == 0xFF && at(1) == 0xD8 && at(2) == 0xFF -> "jpg"
                head.size >= 12 && String(head, 0, 4, Charsets.US_ASCII) == "RIFF" &&
                    String(head, 8, 4, Charsets.US_ASCII) == "WEBP" -> "webp"
                else -> null
            }
        }
    }
}
