package com.example.system

import android.content.Context
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper
import com.example.model.AegisLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class FlashlightController(context: Context) {

    private val appContext = context.applicationContext
    private val cameraManager = appContext.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private val flashCameraId: String? = findFlashCameraId()

    val hasFlash: Boolean =
        appContext.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH) &&
            flashCameraId != null

    private val _isTorchOn = MutableStateFlow(false)
    val isTorchOn: StateFlow<Boolean> = _isTorchOn.asStateFlow()

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == flashCameraId) {
                _isTorchOn.value = enabled
            }
        }

        override fun onTorchModeUnavailable(cameraId: String) {
            if (cameraId == flashCameraId) {
                _isTorchOn.value = false
            }
        }
    }

    init {
        if (flashCameraId != null) {
            runCatching { cameraManager?.registerTorchCallback(torchCallback, mainHandler) }
        }
    }

    fun setTorchEnabled(enabled: Boolean, language: AegisLanguage): Result<String> {
        val isBn = language == AegisLanguage.BN
        val id = flashCameraId
        if (!hasFlash || id == null || cameraManager == null) {
            return Result.failure(
                IllegalStateException(
                    if (isBn) "এই ডিভাইসে ফ্ল্যাশলাইট পাওয়া যায়নি।"
                    else "Flashlight hardware is not available on this device.",
                ),
            )
        }
        return try {
            cameraManager.setTorchMode(id, enabled)
            Result.success(
                if (enabled) {
                    if (isBn) "ফ্ল্যাশলাইট চালু করা হয়েছে।" else "Flashlight turned on."
                } else {
                    if (isBn) "ফ্ল্যাশলাইট বন্ধ করা হয়েছে।" else "Flashlight turned off."
                },
            )
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(
                    if (isBn) "ফ্ল্যাশলাইট নিয়ন্ত্রণ করা যায়নি (ক্যামেরা ব্যস্ত থাকতে পারে)।"
                    else "Could not toggle flashlight (camera may be in use).",
                    e,
                ),
            )
        }
    }

    fun toggle(language: AegisLanguage): Result<String> = setTorchEnabled(!_isTorchOn.value, language)

    fun release() {
        runCatching { cameraManager?.unregisterTorchCallback(torchCallback) }
    }

    private fun findFlashCameraId(): String? {
        val manager = cameraManager ?: return null
        return runCatching {
            val ids = manager.cameraIdList
            ids.firstOrNull { id ->
                val chars = manager.getCameraCharacteristics(id)
                val hasUnit = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                hasUnit && facing == CameraCharacteristics.LENS_FACING_BACK
            } ?: ids.firstOrNull { id ->
                manager.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull()
    }
}
