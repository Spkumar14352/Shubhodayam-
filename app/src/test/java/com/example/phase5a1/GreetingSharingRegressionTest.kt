package com.example.phase5a1

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.AppConfig
import com.example.data.model.GreetingTemplatesData
import com.example.data.model.Language
import com.example.utils.GreetingCardGenerator
import com.example.utils.PanchangShareCardGenerator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GreetingSharingRegressionTest {

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Before
    fun resetFileProviderCache() {
        val field = FileProvider::class.java.getDeclaredField("sCache")
        field.isAccessible = true
        val cache = field.get(null) as? MutableMap<*, *>
        cache?.clear()
    }

    @Test
    fun filePathsXml_preservesImages_andRestrictsGreetingsAndSavedCreations() {
        val filePaths = readProjectFile("src/main/res/xml/file_paths.xml")
        assertTrue(filePaths.contains("<cache-path name=\"shared_images\" path=\"images/\" />"))
        assertTrue(filePaths.contains("<cache-path name=\"shared_greetings\" path=\"greetings/\" />"))
        assertTrue(filePaths.contains("<files-path name=\"saved_greetings\" path=\"greetings/\" />"))
        // Must never expose entire cache, files, or external root directories.
        assertFalse(filePaths.contains("path=\"\""))
        assertFalse(filePaths.contains("path=\".\""))
        assertFalse(filePaths.contains("path=\"/\""))
        assertFalse(filePaths.contains("<root-path"))
    }

    @Test
    fun manifest_declaresCorrectFileProviderAuthority_andNoBroadStoragePermissions() {
        val manifest = readProjectFile("src/main/AndroidManifest.xml")
        assertTrue(manifest.contains("android:authorities=\"\${applicationId}.fileprovider\""))
        assertTrue(manifest.contains("android:exported=\"false\""))
        assertTrue(manifest.contains("android:grantUriPermissions=\"true\""))
        assertTrue(manifest.contains("android:resource=\"@xml/file_paths\""))
        assertFalse(manifest.contains("READ_MEDIA_IMAGES"))
        assertFalse(manifest.contains("READ_MEDIA_VIDEO"))
    }

    @Test
    fun fileProvider_resolvesCacheGreetings_filesGreetings_andCacheImages() {
        val authority = GreetingCardGenerator.getFileProviderAuthority(context)
        assertEquals("${context.packageName}.fileprovider", authority)

        val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.RED)
        }
        val cachedGreeting = GreetingCardGenerator.saveBitmapToCache(context, bmp)
        val savedGreeting = GreetingCardGenerator.saveBitmapToSavedCreations(context, bmp)
        val cachedPanchang = PanchangShareCardGenerator.saveBitmapToCache(context, bmp)
        bmp.recycle()

        try {
            listOf(cachedGreeting, savedGreeting, cachedPanchang).forEach { file ->
                assertTrue("Expected file to exist: ${file.path}", file.exists())
                assertTrue("Expected non-zero file: ${file.path}", file.length() > 0L)
                val uri = FileProvider.getUriForFile(context, authority, file)
                assertEquals("content", uri.scheme)
                assertEquals(authority, uri.authority)
                assertTrue(
                    "Expected URI to be readable for ${file.path}",
                    GreetingCardGenerator.verifyUriReadable(context, uri)
                )
            }
        } finally {
            cachedGreeting.delete()
            savedGreeting.delete()
            cachedPanchang.delete()
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun fileProvider_rejectsUnconfiguredCacheSubdirectory() {
        val unauthorizedDir = File(context.cacheDir, "private_tmp").apply { mkdirs() }
        val file = File(unauthorizedDir, "secret.png").apply { writeBytes(byteArrayOf(1, 2, 3, 4)) }
        try {
            FileProvider.getUriForFile(
                context,
                GreetingCardGenerator.getFileProviderAuthority(context),
                file
            )
        } finally {
            file.delete()
            unauthorizedDir.delete()
        }
    }

    @Test
    fun buildShareIntent_setsSecureContentUri_clipData_flags_andCorrectPlayStoreUrl() {
        val bmp = Bitmap.createBitmap(80, 80, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.GREEN)
        }
        val savedFile = GreetingCardGenerator.saveBitmapToSavedCreations(context, bmp)
        bmp.recycle()

        try {
            val (sendIntent, uri) = GreetingCardGenerator.buildShareIntent(
                context = context,
                file = savedFile,
                shareMessage = GreetingCardGenerator.shareText(isTelugu = true),
                specificPackage = "com.whatsapp"
            )
            assertEquals(Intent.ACTION_SEND, sendIntent.action)
            assertEquals("image/png", sendIntent.type)
            assertEquals("com.whatsapp", sendIntent.`package`)
            @Suppress("DEPRECATION")
            val streamUri = sendIntent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
            assertEquals(uri, streamUri)
            assertEquals("content", uri.scheme)
            assertNotNull(sendIntent.clipData)
            assertEquals(uri, sendIntent.clipData!!.getItemAt(0).uri)
            assertTrue((sendIntent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0)
            val sharedText = sendIntent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
            assertTrue(sharedText.contains("https://play.google.com/store/apps/details?id=com.spk.shubhodaya"))
            assertFalse(sharedText.contains("com.aistudio"))

            val chooser = GreetingCardGenerator.buildShareChooserIntent(
                context = context,
                sendIntent = sendIntent,
                uri = uri,
                chooserTitle = "Share Greeting Card"
            )
            assertEquals(Intent.ACTION_CHOOSER, chooser.action)
            assertNotNull(chooser.clipData)
            assertEquals(uri, chooser.clipData!!.getItemAt(0).uri)
            assertTrue((chooser.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0)
            assertTrue((chooser.flags and Intent.FLAG_ACTIVITY_NEW_TASK) != 0)
        } finally {
            savedFile.delete()
        }
    }

    @Test(expected = IOException::class)
    fun buildShareIntent_rejectsMissingFile() {
        val missing = File(GreetingCardGenerator.getSavedGreetingsDir(context), "does_not_exist.png")
        GreetingCardGenerator.buildShareIntent(context, missing)
    }

    @Test(expected = IOException::class)
    fun buildShareIntent_rejectsZeroByteFile() {
        val empty = File(GreetingCardGenerator.getCacheGreetingsDir(context), "empty.png").apply {
            writeBytes(ByteArray(0))
        }
        try {
            GreetingCardGenerator.buildShareIntent(context, empty)
        } finally {
            empty.delete()
        }
    }

    @Test(expected = SecurityException::class)
    fun buildShareIntent_rejectsFileOutsideApprovedDirectories() {
        val outsideDir = File(context.filesDir, "other_private").apply { mkdirs() }
        val outsideFile = File(outsideDir, "outside.png").apply {
            writeBytes(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47))
        }
        try {
            GreetingCardGenerator.buildShareIntent(context, outsideFile)
        } finally {
            outsideFile.delete()
            outsideDir.delete()
        }
    }

    @Test
    fun christmasGreetingCard_rendersWithPhoto_andTeluguAndEnglish_andExportsValidPng() {
        val christmasTemplate = GreetingTemplatesData.templates.firstOrNull {
            it.id.contains("christmas", ignoreCase = true) ||
                it.titleEn.contains("Christmas", ignoreCase = true)
        } ?: GreetingTemplatesData.templates.first()

        val photo = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.BLUE)
        }

        val teluguBitmap = GreetingCardGenerator.createCardBitmap(
            GreetingCardGenerator.GreetingCardParams(
                template = christmasTemplate,
                messageText = christmasTemplate.defaultMessageTe,
                senderName = "ప్రవీణ్",
                textColor = 0xFFD4A537,
                fontSizeMultiplier = 1.1f,
                language = Language.TELUGU,
                photoBitmap = photo,
                photoZoom = 1.2f
            )
        )
        val englishBitmap = GreetingCardGenerator.createCardBitmap(
            GreetingCardGenerator.GreetingCardParams(
                template = christmasTemplate,
                messageText = "Merry Christmas and Happy New Year!",
                senderName = "Praveen",
                textColor = 0xFFFFFFFF,
                fontSizeMultiplier = 1.0f,
                language = Language.ENGLISH,
                photoBitmap = null
            )
        )

        val savedTe = GreetingCardGenerator.saveBitmapToSavedCreations(context, teluguBitmap)
        val savedEn = GreetingCardGenerator.saveBitmapToSavedCreations(context, englishBitmap)
        photo.recycle()
        teluguBitmap.recycle()
        englishBitmap.recycle()

        try {
            assertTrue(savedTe.exists() && savedTe.length() > 1_000L)
            assertTrue(savedEn.exists() && savedEn.length() > 1_000L)
            assertTrue(savedTe.canonicalPath.startsWith(File(context.filesDir, "greetings").canonicalPath))
            assertTrue(savedEn.canonicalPath.startsWith(File(context.filesDir, "greetings").canonicalPath))
        } finally {
            savedTe.delete()
            savedEn.delete()
        }
    }

    @Test
    fun formatShareError_returnsBilingualTeluguAndEnglishMessages() {
        val teIo = GreetingCardGenerator.formatShareError(IOException("missing"), isTelugu = true)
        val enIo = GreetingCardGenerator.formatShareError(IOException("missing"), isTelugu = false)
        assertTrue(teIo.contains("కార్డ్ ఫైల్"))
        assertTrue(teIo.contains("Card file"))
        assertTrue(enIo.contains("missing"))

        val teSec = GreetingCardGenerator.formatShareError(SecurityException("denied"), isTelugu = true)
        assertTrue(teSec.contains("భద్రతా"))
    }

    @Test
    fun appConfig_andSourceFiles_useCorrectPlayStoreId_andEliminateDuplicateCacheSaves() {
        assertEquals(
            "https://play.google.com/store/apps/details?id=com.spk.shubhodaya",
            AppConfig.PLAY_STORE_URL
        )

        val editorSrc = readProjectFile("src/main/java/com/example/screens/GreetingEditorScreen.kt")
        assertTrue(editorSrc.contains("GreetingCardGenerator.saveBitmapToSavedCreations(context, bmp)"))
        assertTrue(editorSrc.contains("GreetingCardGenerator.shareGreetingFile("))
        assertFalse(editorSrc.contains("GreetingCardGenerator.shareGreetingCard("))
        assertFalse(editorSrc.contains("GreetingCardGenerator.saveBitmapToCache("))

        val greetingsSrc = readProjectFile("src/main/java/com/example/screens/GreetingsScreen.kt")
        assertTrue(greetingsSrc.contains("GreetingCardGenerator.shareGreetingFile("))
        assertFalse(greetingsSrc.contains("com.aistudio.shubhodaya"))

        val panchangSheet = readProjectFile("src/main/java/com/example/components/PanchangSharePreviewBottomSheet.kt")
        assertTrue(panchangSheet.contains("clipData = clip"))
        assertTrue(panchangSheet.contains("Dispatchers.IO"))

        val invitationSrc = readProjectFile("src/main/java/com/example/utils/InvitationExport.kt")
        assertTrue(invitationSrc.contains("clipData = clip"))

        val calendarSrc = readProjectFile("src/main/java/com/example/utils/CalendarExport.kt")
        assertTrue(calendarSrc.contains("clipData = clip"))

        val mainDir = resolveProjectFile("src/main")
        val staleRefs = mainDir.walkTopDown()
            .filter { it.isFile && (it.extension == "kt" || it.extension == "xml") }
            .filter { it.readText().contains("com.aistudio") }
            .map { it.path }
            .toList()
        assertTrue("Unexpected obsolete package IDs found: $staleRefs", staleRefs.isEmpty())
    }

    private fun resolveProjectFile(relativePath: String): File {
        val candidates = listOf(
            File(relativePath),
            File("app/$relativePath"),
            File("../app/$relativePath")
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("Could not locate $relativePath from ${File(".").absolutePath}")
    }

    private fun readProjectFile(relativePath: String): String =
        resolveProjectFile(relativePath).readText()
}
