package com.omkarnub.kanri.ui.theme

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.ui.text.font.FontFamily
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.io.FileOutputStream

data class CustomFontState(
    val isCustomActive: Boolean = false,
    val displayName: String = "Google Sans Flex (Default)",
    val fontFamily: FontFamily? = null
)

/**
 * Offline manager for importing, validating, and applying a user-supplied .ttf / .otf
 * font file across the entire Kanri app and Instant Popup.
 *
 * Validates every imported file via android.graphics.Typeface.createFromFile() before
 * persisting so a malformed/corrupt file can never crash the app.
 */
class CustomFontManager private constructor(private val appContext: Context) {

    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _fontStateFlow = MutableStateFlow(loadSavedFontState())
    val fontStateFlow: StateFlow<CustomFontState> = _fontStateFlow.asStateFlow()

    val currentState: CustomFontState
        get() = _fontStateFlow.value

    companion object {
        private const val PREFS_NAME = "kanri_custom_font_prefs"
        private const val KEY_FONT_PATH = "custom_font_path"
        private const val KEY_FONT_NAME = "custom_font_name"
        private const val MAX_FONT_BYTES = 15 * 1024 * 1024 // 15 MB safety limit

        @Volatile
        private var INSTANCE: CustomFontManager? = null

        fun getInstance(context: Context): CustomFontManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: CustomFontManager(context.applicationContext).also {
                    INSTANCE = it
                }
            }
        }
    }

    /**
     * Imports a .ttf or .otf file from a SAF document URI, validates it with Android Typeface,
     * saves it into internal app storage, and emits the updated FontFamily immediately.
     */
    fun importFontFromUri(uri: Uri): Result<String> {
        return try {
            val rawName = resolveDisplayName(uri) ?: "CustomFont.ttf"
            val ext = rawName.substringAfterLast('.', "").lowercase()
            if (ext != "ttf" && ext != "otf") {
                return Result.failure(IllegalArgumentException("Please pick a .ttf or .otf font file."))
            }

            val fontDir = File(appContext.filesDir, "fonts").apply { mkdirs() }
            val tempFile = File(fontDir, "candidate_font.$ext")

            appContext.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(8192)
                    var total = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        total += read
                        if (total > MAX_FONT_BYTES) {
                            tempFile.delete()
                            return Result.failure(IllegalArgumentException("Font file is too large (max 15 MB)."))
                        }
                        output.write(buffer, 0, read)
                    }
                }
            } ?: return Result.failure(IllegalStateException("Could not read selected font file."))

            // Verify TrueType / OpenType / TTC header signature so text/corrupt files are rejected upfront
            if (!hasValidFontSignature(tempFile)) {
                tempFile.delete()
                return Result.failure(IllegalArgumentException("Invalid or corrupted font file."))
            }

            // Validate font binary before committing (Typeface.DEFAULT indicates silent fallback on some Android builds)
            val validatedTypeface = try {
                android.graphics.Typeface.createFromFile(tempFile)
            } catch (_: Throwable) {
                tempFile.delete()
                return Result.failure(IllegalArgumentException("Invalid or corrupted font file."))
            }
            if (validatedTypeface == null || validatedTypeface == android.graphics.Typeface.DEFAULT) {
                tempFile.delete()
                return Result.failure(IllegalArgumentException("Could not load font typeface."))
            }

            // Clean up older custom font files
            fontDir.listFiles()?.forEach { f ->
                if (f.name.startsWith("custom_app_font.")) f.delete()
            }
            val finalFile = File(fontDir, "custom_app_font.$ext")
            if (!tempFile.renameTo(finalFile)) {
                tempFile.copyTo(finalFile, overwrite = true)
                tempFile.delete()
            }

            val cleanLabel = rawName.substringBeforeLast('.').ifBlank { "Custom Font" }
            prefs.edit()
                .putString(KEY_FONT_PATH, finalFile.absolutePath)
                .putString(KEY_FONT_NAME, cleanLabel)
                .apply()

            val loadedFamily = FontFamily(android.graphics.Typeface.createFromFile(finalFile))
            _fontStateFlow.value = CustomFontState(
                isCustomActive = true,
                displayName = cleanLabel,
                fontFamily = loadedFamily
            )
            Result.success(cleanLabel)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Resets back to Google Sans Flex default and deletes the stored custom font file.
     */
    fun resetToDefault() {
        val savedPath = prefs.getString(KEY_FONT_PATH, null)
        if (!savedPath.isNullOrBlank()) {
            runCatching { File(savedPath).delete() }
        }
        prefs.edit()
            .remove(KEY_FONT_PATH)
            .remove(KEY_FONT_NAME)
            .apply()
        _fontStateFlow.value = CustomFontState()
    }

    private fun loadSavedFontState(): CustomFontState {
        val savedPath = prefs.getString(KEY_FONT_PATH, null) ?: return CustomFontState()
        val savedName = prefs.getString(KEY_FONT_NAME, "Custom Font") ?: "Custom Font"
        val file = File(savedPath)
        if (!file.exists() || !file.canRead() || !hasValidFontSignature(file)) {
            return CustomFontState()
        }
        return try {
            val tf = android.graphics.Typeface.createFromFile(file)
            if (tf == null || tf == android.graphics.Typeface.DEFAULT) {
                CustomFontState()
            } else {
                CustomFontState(
                    isCustomActive = true,
                    displayName = savedName,
                    fontFamily = FontFamily(tf)
                )
            }
        } catch (_: Throwable) {
            CustomFontState()
        }
    }

    private fun hasValidFontSignature(file: File): Boolean {
        if (file.length() < 12L) return false
        return try {
            val header = ByteArray(4)
            file.inputStream().use { input ->
                if (input.read(header) != 4) return false
            }
            val b0 = header[0].toInt() and 0xFF
            val b1 = header[1].toInt() and 0xFF
            val b2 = header[2].toInt() and 0xFF
            val b3 = header[3].toInt() and 0xFF
            // 0x00010000 (TTF), "OTTO" (OTF CFF), "true" (Apple TTF), "typ1", "ttcf" (TrueType collection)
            (b0 == 0x00 && b1 == 0x01 && b2 == 0x00 && b3 == 0x00) ||
                (b0 == 0x4F && b1 == 0x54 && b2 == 0x54 && b3 == 0x4F) ||
                (b0 == 0x74 && b1 == 0x72 && b2 == 0x75 && b3 == 0x65) ||
                (b0 == 0x74 && b1 == 0x79 && b2 == 0x70 && b3 == 0x31) ||
                (b0 == 0x74 && b1 == 0x74 && b2 == 0x63 && b3 == 0x66)
        } catch (_: Exception) {
            false
        }
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return try {
            appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            } ?: uri.lastPathSegment
        } catch (_: Exception) {
            uri.lastPathSegment
        }
    }
}
