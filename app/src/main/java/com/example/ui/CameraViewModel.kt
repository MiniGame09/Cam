package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.media.MediaScannerConnection
import android.os.Environment
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class CapturedPhoto(
    val id: String,
    val filePath: String,
    val isFrontCamera: Boolean,
    val zoomFactor: Float,
    val filterName: String,
    val timestamp: Long,
    val brightness: Float,
    val contrast: Float,
    val saturation: Float,
    val temperature: Float,
    val tint: Float,
    val exposure: Float,
    val aspectRatio: String
)

class CameraViewModel : ViewModel() {

    // --- State Properties ---
    private val _isFrontCamera = MutableStateFlow(false)
    val isFrontCamera: StateFlow<Boolean> = _isFrontCamera.asStateFlow()

    private val _zoomFactor = MutableStateFlow(1.0f)
    val zoomFactor: StateFlow<Float> = _zoomFactor.asStateFlow()

    private val _maxZoom = MutableStateFlow(10.0f)
    val maxZoom: StateFlow<Float> = _maxZoom.asStateFlow()

    private val _aspectRatio = MutableStateFlow("4:3") // "4:3", "16:9", "1:1", "4:1"
    val aspectRatio: StateFlow<String> = _aspectRatio.asStateFlow()

    private val _activeMode = MutableStateFlow("CAMÉRA") // "CAMÉRA", "PORTRAIT", "NUIT", "PRO"
    val activeMode: StateFlow<String> = _activeMode.asStateFlow()

    private val _flashMode = MutableStateFlow("OFF") // "OFF", "ON", "AUTO"
    val flashMode: StateFlow<String> = _flashMode.asStateFlow()

    private val _isGridEnabled = MutableStateFlow(true)
    val isGridEnabled: StateFlow<Boolean> = _isGridEnabled.asStateFlow()

    // --- Dynamic Colorimetry Parameters ---
    private val _selectedFilter = MutableStateFlow(CameraFilter.presets[0])
    val selectedFilter: StateFlow<CameraFilter> = _selectedFilter.asStateFlow()

    private val _brightness = MutableStateFlow(0.0f)
    val brightness: StateFlow<Float> = _brightness.asStateFlow()

    private val _contrast = MutableStateFlow(1.0f)
    val contrast: StateFlow<Float> = _contrast.asStateFlow()

    private val _saturation = MutableStateFlow(1.0f)
    val saturation: StateFlow<Float> = _saturation.asStateFlow()

    private val _temperature = MutableStateFlow(0.0f)
    val temperature: StateFlow<Float> = _temperature.asStateFlow()

    private val _tint = MutableStateFlow(0.0f)
    val tint: StateFlow<Float> = _tint.asStateFlow()

    private val _exposure = MutableStateFlow(1.0f)
    val exposure: StateFlow<Float> = _exposure.asStateFlow()

    // --- Captured Photos State ---
    private val _photosList = MutableStateFlow<List<CapturedPhoto>>(emptyList())
    val photosList: StateFlow<List<CapturedPhoto>> = _photosList.asStateFlow()

    private val _selectedPhotoIndex = MutableStateFlow<Int?>(null)
    val selectedPhotoIndex: StateFlow<Int?> = _selectedPhotoIndex.asStateFlow()

    private var photosDir: File? = null

    // --- Public Operations ---

    fun initDirectory(context: Context) {
        val dir = File(context.filesDir, "gcam_photos")
        if (!dir.exists()) {
            dir.mkdirs()
        }
        photosDir = dir
        loadSavedPhotos()
    }

    private fun loadSavedPhotos() {
        val dir = photosDir ?: return
        val files = dir.listFiles { file -> file.isFile && file.extension.lowercase() == "jpg" } ?: emptyArray()
        
        // Sort files by last modified descending
        val sortedFiles = files.sortedByDescending { it.lastModified() }
        
        val list = sortedFiles.map { file ->
            // Parse some mock metadata based on filename or defaults
            val name = file.nameWithoutExtension
            val parts = name.split("_")
            val id = if (parts.size > 1) parts[1] else UUID.randomUUID().toString()
            val timestamp = file.lastModified()
            
            // Reconstruct a metadata-rich item
            CapturedPhoto(
                id = id,
                filePath = file.absolutePath,
                isFrontCamera = name.contains("FRONT"),
                zoomFactor = if (name.contains("ZOOM")) {
                    name.substringAfter("ZOOM").substringBefore("_").toFloatOrNull() ?: 1.0f
                } else 1.0f,
                filterName = if (name.contains("FILTER")) {
                    name.substringAfter("FILTER").substringBefore("_").replace("-", " ")
                } else "AEL Standard",
                timestamp = timestamp,
                brightness = 0.0f,
                contrast = 1.0f,
                saturation = 1.0f,
                temperature = 0.0f,
                tint = 0.0f,
                exposure = 1.0f,
                aspectRatio = "4:3"
            )
        }
        _photosList.value = list
    }

    fun toggleCamera() {
        _isFrontCamera.value = !_isFrontCamera.value
        // Automatically bound zoom level to standard start zoom when switching cameras
        _zoomFactor.value = 1.0f
    }

    fun setZoom(factor: Float) {
        // Clamp to min/max
        _zoomFactor.value = factor.coerceIn(1.0f, _maxZoom.value)
    }

    fun setAspectRatio(ratio: String) {
        if (ratio in listOf("4:3", "16:9", "1:1", "4:1")) {
            _aspectRatio.value = ratio
        }
    }

    fun setMode(mode: String) {
        _activeMode.value = mode
    }

    fun toggleFlash() {
        _flashMode.value = when (_flashMode.value) {
            "OFF" -> "ON"
            "ON" -> "AUTO"
            else -> "OFF"
        }
    }

    fun toggleGrid() {
        _isGridEnabled.value = !_isGridEnabled.value
    }

    // --- Colorimetry Operations ---

    fun selectFilter(filter: CameraFilter) {
        _selectedFilter.value = filter
        // Apply values directly
        _brightness.value = filter.brightness
        _contrast.value = filter.contrast
        _saturation.value = filter.saturation
        _temperature.value = filter.temperature
        _tint.value = filter.tint
        _exposure.value = filter.exposure
    }

    fun updateBrightness(v: Float) { _brightness.value = v }
    fun updateContrast(v: Float) { _contrast.value = v }
    fun updateSaturation(v: Float) { _saturation.value = v }
    fun updateTemperature(v: Float) { _temperature.value = v }
    fun updateTint(v: Float) { _tint.value = v }
    fun updateExposure(v: Float) { _exposure.value = v }

    fun resetColorimetry() {
        val standard = CameraFilter.presets[0]
        selectFilter(standard)
    }

    // --- Gallery & Navigation ---

    fun openGalleryAt(index: Int) {
        if (index in _photosList.value.indices) {
            _selectedPhotoIndex.value = index
        }
    }

    fun closeGallery() {
        _selectedPhotoIndex.value = null
    }

    fun deletePhoto(photo: CapturedPhoto) {
        viewModelScope.launch {
            val file = File(photo.filePath)
            if (file.exists()) {
                file.delete()
            }
            // If active index is open, handle transitions
            val currentIndex = _selectedPhotoIndex.value
            if (currentIndex != null) {
                val listSize = _photosList.value.size
                if (listSize <= 1) {
                    _selectedPhotoIndex.value = null
                } else if (currentIndex >= listSize - 1) {
                    _selectedPhotoIndex.value = currentIndex - 1
                }
            }
            loadSavedPhotos()
        }
    }

    // --- Save High-Res Captured Bitmaps to App Files ---

    fun saveCapturedBitmap(context: Context, originalBitmap: Bitmap) {
        viewModelScope.launch {
            val dir = photosDir ?: File(context.filesDir, "gcam_photos").also {
                it.mkdirs()
                photosDir = it
            }

            // Apply custom adjustments live on the captured high-resolution bitmap mathematically!
            val processedBitmap = CameraFilterProcessor.applyColorMatrixToBitmap(
                src = originalBitmap,
                brightness = _brightness.value,
                contrast = _contrast.value,
                saturation = _saturation.value,
                temperature = _temperature.value,
                tint = _tint.value,
                exposure = _exposure.value
            )

            // Construct uniquely descriptive filename
            val uuid = UUID.randomUUID().toString().take(6)
            val cameraLabel = if (_isFrontCamera.value) "FRONT" else "REAR"
            val zoomLabel = "ZOOM${_zoomFactor.value}"
            val filterLabel = "FILTER${_selectedFilter.value.name.replace(" ", "-")}"
            val timestamp = System.currentTimeMillis()
            
            val filename = "GCAM_${timestamp}_${cameraLabel}_${zoomLabel}_${filterLabel}_$uuid.jpg"
            val file = File(dir, filename)

            try {
                FileOutputStream(file).use { out ->
                    processedBitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
                    out.flush()
                }
                
                // Add to list and notify system
                loadSavedPhotos()
            } catch (e: Exception) {
                Log.e("CameraViewModel", "Error saving final photo", e)
            }
        }
    }

    /**
     * Seeds initial beautiful placeholder images so the app doesn't load into an empty gallery.
     */
    fun seedSamplePhotosIfEmpty(context: Context) {
        viewModelScope.launch {
            val dir = photosDir ?: return@launch
            val existing = dir.listFiles { f -> f.isFile && f.extension.lowercase() == "jpg" }
            if (existing != null && existing.isNotEmpty()) return@launch

            // If empty, generate 3 gorgeous decorative bitmap canvases that represent GCam master shots!
            val samples = listOf(
                Triple("Golden Sunset Peak", 0xFFE07A5F, "GCam_SAMPLE_Sunset.jpg"),
                Triple("Midnight Neon Skyline", 0xFF3D5A80, "GCam_SAMPLE_Skyline.jpg"),
                Triple("Mystic Foggy Forest", 0xFF2D6A4F, "GCam_SAMPLE_Forest.jpg")
            )

            for ((title, colorVal, filename) in samples) {
                val file = File(dir, filename)
                if (file.exists()) continue

                // Create a beautiful synthetic master design
                val width = 1080
                val height = 1440
                val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                val canvas = android.graphics.Canvas(bitmap)
                
                // Draw elegant procedural artistic landscape
                val paint = Paint().apply { isAntiAlias = true }
                
                // Background sky gradient
                val skyColor = colorVal.toInt()
                canvas.drawColor(skyColor)
                
                // Draw a golden glowing celestial body (sun/moon)
                paint.color = 0xFFF4F1DE.toInt()
                canvas.drawCircle(width / 2f, height * 0.4f, 250f, paint)

                // Draw mountains
                paint.color = 0xFF2F3E46.toInt()
                val path = android.graphics.Path()
                path.moveTo(0f, height.toFloat())
                path.lineTo(width * 0.3f, height * 0.6f)
                path.lineTo(width * 0.6f, height * 0.8f)
                path.lineTo(width * 0.8f, height * 0.5f)
                path.lineTo(width.toFloat(), height.toFloat())
                path.close()
                canvas.drawPath(path, paint)

                // Ambient mist
                paint.color = 0x40FFFFFF
                canvas.drawRect(0f, height * 0.7f, width.toFloat(), height.toFloat(), paint)

                // Text badge
                paint.color = 0xFFFFFFFF.toInt()
                paint.textSize = 40f
                paint.typeface = android.graphics.Typeface.create("sans-serif-thin", android.graphics.Typeface.NORMAL)
                canvas.drawText("GCam Shot: $title", 50f, height - 80f, paint)

                // GCam Branding watermark
                paint.color = 0xAAFFB300.toInt()
                paint.textSize = 28f
                canvas.drawText("DESIGNED BY GOOGLE CAMERA INSPIRED ENGINE", 50f, height - 40f, paint)

                try {
                    FileOutputStream(file).use { out ->
                        bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
                    }
                } catch (e: Exception) {
                    Log.e("CameraViewModel", "Error writing sample image", e)
                }
            }
            loadSavedPhotos()
        }
    }
}
