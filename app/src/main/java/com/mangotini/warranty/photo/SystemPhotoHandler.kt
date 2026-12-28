package com.mangotini.warranty.photo

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * Real photos through the system camera and the Android photo picker. Both hand back a
 * temp or content URI, so Warranty Keeper needs no camera or storage permission.
 */
class SystemPhotoHandler(
    private val activity: ComponentActivity,
    private val photoStore: PhotoStore
) : PhotoHandler {
    private var pendingCaptureFile: File? = null
    private var pendingCaptureCallback: ((PhotoOutcome) -> Unit)? = null
    private var pendingPickCallback: ((PhotoOutcome) -> Unit)? = null

    private val cameraLauncher = activity.registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val file = pendingCaptureFile
        val callback = pendingCaptureCallback
        pendingCaptureFile = null
        pendingCaptureCallback = null
        if (result.resultCode != Activity.RESULT_OK || file == null || !file.isFile) {
            file?.delete()
            callback?.invoke(PhotoOutcome.Cancelled)
        } else {
            importAndDelete(file, callback)
        }
    }

    private val pickerLauncher = activity.registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val callback = pendingPickCallback
        pendingPickCallback = null
        if (uri == null || callback == null) {
            callback?.invoke(PhotoOutcome.Cancelled)
        } else {
            importUri(uri, callback)
        }
    }

    override fun takePhoto(onResult: (PhotoOutcome) -> Unit) {
        try {
            val dir = File(activity.cacheDir, "captures").apply { mkdirs() }
            val file = File(dir, "capture-${UUID.randomUUID()}.jpg")
            val uri = FileProvider.getUriForFile(activity, "${activity.packageName}.fileprovider", file)
            val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
                putExtra(MediaStore.EXTRA_OUTPUT, uri)
                clipData = ClipData.newRawUri("photo", uri)
                addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            if (intent.resolveActivity(activity.packageManager) == null) {
                onResult(PhotoOutcome.Failed("No camera app was found on this phone."))
                return
            }
            pendingCaptureFile = file
            pendingCaptureCallback = onResult
            cameraLauncher.launch(intent)
        } catch (error: ActivityNotFoundException) {
            onResult(PhotoOutcome.Failed("No camera app was found on this phone."))
        } catch (error: Exception) {
            onResult(PhotoOutcome.Failed("Could not open the camera. Try again."))
        }
    }

    override fun pickPhoto(onResult: (PhotoOutcome) -> Unit) {
        try {
            pendingPickCallback = onResult
            pickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        } catch (error: Exception) {
            pendingPickCallback = null
            onResult(PhotoOutcome.Failed("Could not open the photo picker. Try again."))
        }
    }

    private fun importAndDelete(file: File, callback: ((PhotoOutcome) -> Unit)?) {
        val uri = Uri.fromFile(file)
        activity.lifecycleScope.launch {
            val outcome = importFrom(uri)
            file.delete()
            withContext(Dispatchers.Main) { callback?.invoke(outcome) }
        }
    }

    private fun importUri(uri: Uri, callback: (PhotoOutcome) -> Unit) {
        activity.lifecycleScope.launch {
            val outcome = importFrom(uri)
            withContext(Dispatchers.Main) { callback(outcome) }
        }
    }

    private suspend fun importFrom(uri: Uri): PhotoOutcome = try {
        PhotoOutcome.Saved(photoStore.importFromUri(uri))
    } catch (error: OutOfMemoryError) {
        PhotoOutcome.Failed("That photo is too large to use. Try a smaller image.")
    } catch (error: Exception) {
        PhotoOutcome.Failed("Could not save that photo. Try again.")
    }
}
