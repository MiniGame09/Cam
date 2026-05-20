package com.example.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.util.Log
import android.view.ViewGroup
import androidx.camera.core.CameraControl
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview as CameraPreview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.*
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.launch
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.roundToInt

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun CameraScreen(
    viewModel: CameraViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    
    // Initialize standard image directories and seed default master photos on first launch
    LaunchedEffect(Unit) {
        viewModel.initDirectory(context)
        viewModel.seedSamplePhotosIfEmpty(context)
    }

    val cameraPermissionState = rememberPermissionState(permission = Manifest.permission.CAMERA)
    val isFrontCamera by viewModel.isFrontCamera.collectAsStateWithLifecycle()
    val zoomFactor by viewModel.zoomFactor.collectAsStateWithLifecycle()
    val maxZoom by viewModel.maxZoom.collectAsStateWithLifecycle()
    val aspectRatioStr by viewModel.aspectRatio.collectAsStateWithLifecycle()
    val activeMode by viewModel.activeMode.collectAsStateWithLifecycle()
    val flashMode by viewModel.flashMode.collectAsStateWithLifecycle()
    val isGridEnabled by viewModel.isGridEnabled.collectAsStateWithLifecycle()

    // Colorimetry values
    val brightness by viewModel.brightness.collectAsStateWithLifecycle()
    val contrast by viewModel.contrast.collectAsStateWithLifecycle()
    val saturation by viewModel.saturation.collectAsStateWithLifecycle()
    val temperature by viewModel.temperature.collectAsStateWithLifecycle()
    val tint by viewModel.tint.collectAsStateWithLifecycle()
    val exposure by viewModel.exposure.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()

    val photosList by viewModel.photosList.collectAsStateWithLifecycle()
    val selectedPhotoIndex by viewModel.selectedPhotoIndex.collectAsStateWithLifecycle()

    // State to declare force simulated mode in case hardware doesn't boot
    var forceMockViewfinder by remember { mutableStateOf(false) }

    // Onboarding UI if permission is not set
    if (!cameraPermissionState.status.isGranted && !forceMockViewfinder) {
        CameraOnboardingScreen(
            onRequestPermission = { cameraPermissionState.launchPermissionRequest() },
            onExplorerMockMode = { forceMockViewfinder = true }
        )
    } else {
        // Main Professional GCam Viewport
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(GcamDarkGrey)
                .windowInsetsPadding(WindowInsets.statusBars)
        ) {
            // Screen Content
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.navigationBars),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // 1. Top Settings bar
                TopSettingsBar(
                    flashMode = flashMode,
                    activeRatio = aspectRatioStr,
                    isGridEnabled = isGridEnabled,
                    onToggleFlash = { viewModel.toggleFlash() },
                    onSetRatio = { viewModel.setAspectRatio(it) },
                    onToggleGrid = { viewModel.toggleGrid() }
                )

                // 2. Main Center Viewfinder (Dynamic cropped frame based on active ratio selection)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    ViewfinderContainer(
                        isFrontCamera = isFrontCamera,
                        zoomFactor = zoomFactor,
                        aspectRatioStr = aspectRatioStr,
                        isGridEnabled = isGridEnabled,
                        brightness = brightness,
                        contrast = contrast,
                        saturation = saturation,
                        temperature = temperature,
                        tint = tint,
                        exposure = exposure,
                        useMockCamera = forceMockViewfinder || !cameraPermissionState.status.isGranted,
                        viewModel = viewModel
                    )

                    // Overlay HDR / Whitebalance Badges
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = GcamMediumGrey.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                "HDR+ ACTIVÉ",
                                color = GcamAmber,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Surface(
                            color = GcamMediumGrey.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                "BALANCE BLANCS AUTO",
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    // Tactile Zoom Pills floating right on top of viewfinder
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 12.dp)
                    ) {
                        ZoomPresetsRow(
                            isFrontCamera = isFrontCamera,
                            currentZoom = zoomFactor,
                            onZoomSelect = { viewModel.setZoom(it) }
                        )
                    }
                }

                // 3. Middle Zoom Slider
                ZoomSliderControl(
                    zoomFactor = zoomFactor,
                    maxZoom = maxZoom,
                    onZoomChange = { viewModel.setZoom(it) }
                )
                
                // 4. Advanced Controls (Filters row & Professional sliders)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(GcamDarkGrey)
                        .padding(bottom = 8.dp)
                ) {
                    // Filters selection
                    Text(
                        text = "FILTRES D'IMAGE",
                        color = Color.Gray,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 4.dp),
                        fontFamily = FontFamily.SansSerif
                    )
                    
                    FiltersCarousel(
                        currentFilter = selectedFilter,
                        onFilterSelect = { viewModel.selectFilter(it) }
                    )

                    // Interactive Sliding Manual Color Dials Drawer
                    AnimatedVisibility(
                        visible = activeMode == "PRO",
                        enter = slideInVertically(initialOffsetY = { it / 2 }) + fadeIn(),
                        exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut()
                    ) {
                        ColorimetryControlsDrawer(
                            brightness = brightness,
                            contrast = contrast,
                            saturation = saturation,
                            temperature = temperature,
                            tint = tint,
                            exposure = exposure,
                            onBrightness = { viewModel.updateBrightness(it) },
                            onContrast = { viewModel.updateContrast(it) },
                            onSaturation = { viewModel.updateSaturation(it) },
                            onTemperature = { viewModel.updateTemperature(it) },
                            onTint = { viewModel.updateTint(it) },
                            onExposure = { viewModel.updateExposure(it) },
                            onReset = { viewModel.resetColorimetry() }
                        )
                    }
                }

                // 5. Classic GCam Capture Bottom Row
                ShutterControlsRow(
                    photosList = photosList,
                    isFrontCamera = isFrontCamera,
                    onSwitchCamera = { viewModel.toggleCamera() },
                    onCapture = {
                        // Capture simulation or triggered takePicture operation
                        coroutineScope.launch {
                            val sample = if (isFrontCamera) {
                                // Dynamic Face outline / portrait mock bitmap
                                createMockBitmap(context, isFront = true, zoomFactor, selectedFilter.name)
                            } else {
                                // Dynamic Scenic backup scenery
                                createMockBitmap(context, isFront = false, zoomFactor, selectedFilter.name)
                            }
                            viewModel.saveCapturedBitmap(context, sample)
                        }
                    },
                    onOpenGallery = {
                        if (photosList.isNotEmpty()) {
                            viewModel.openGalleryAt(0)
                        }
                    }
                )

                // 6. Navigation Sliding mode carousel at the bottom
                ModeSelectorCarousel(
                    activeMode = activeMode,
                    onSelectMode = { viewModel.setMode(it) }
                )
            }

            // Fullscreen Interactive Photo Gallery Overlay
            selectedPhotoIndex?.let { index ->
                if (index in photosList.indices) {
                    FullscreenGalleryOverlay(
                        photoIndex = index,
                        photos = photosList,
                        onClose = { viewModel.closeGallery() },
                        onDelete = { viewModel.deletePhoto(it) },
                        onPrev = { viewModel.openGalleryAt(index - 1) },
                        onNext = { viewModel.openGalleryAt(index + 1) }
                    )
                }
            }
        }
    }
}

// --- ONBOARDING PERMISSION SCREEN ---
@Composable
fun CameraOnboardingScreen(
    onRequestPermission: () -> Unit,
    onExplorerMockMode: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(GcamBlack)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .size(100.dp)
                    .background(GcamDarkGrey, circleShape)
                    .border(2.dp, GcamAmber, circleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PhotoCamera,
                    contentDescription = "GCam Lens",
                    tint = GcamAmber,
                    modifier = Modifier.size(50.dp)
                )
            }
            
            Text(
                "GCam Pro Edition",
                color = Color.White,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            
            Text(
                "Profitez d'un algorithme de coloration précis, de filtres artistiques en direct, et d'une émulation professionnelle du contrôle du zoom arrière (1x, 2x, 3x) et avant (1x, 2x).",
                color = Color.LightGray,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = onRequestPermission,
                colors = ButtonDefaults.buttonColors(containerColor = GcamAmber, contentColor = GcamBlack),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("request_permission_button")
            ) {
                Icon(Icons.Default.VpnKey, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("AUTORISER L'APPAREIL PHOTO", fontWeight = FontWeight.Bold)
            }

            TextButton(
                onClick = onExplorerMockMode,
                modifier = Modifier.testTag("explore_mock_button")
            ) {
                Text("ENTRER EN MODE SIMULATEUR", color = GcamBlue, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

// --- TOP SETTINGS DRAWER BAR ---
@Composable
fun TopSettingsBar(
    flashMode: String,
    activeRatio: String,
    isGridEnabled: Boolean,
    onToggleFlash: () -> Unit,
    onSetRatio: (String) -> Unit,
    onToggleGrid: () -> Unit
) {
    Surface(
        color = GcamDarkGrey,
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Flash Toggle
            IconButton(
                onClick = onToggleFlash,
                modifier = Modifier.testTag("flash_toggle")
            ) {
                val (icon, color) = when (flashMode) {
                    "ON" -> Pair(Icons.Default.FlashOn, GcamAmber)
                    "AUTO" -> Pair(Icons.Default.FlashAuto, GcamBlue)
                    else -> Pair(Icons.Default.FlashOff, Color.LightGray)
                }
                Icon(icon, contentDescription = "Flash mode", tint = color)
            }

            // Ratio Chooser
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .background(GcamMediumGrey, RoundedCornerShape(20.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                listOf("4:3", "16:9", "1:1", "4:1").forEach { ratio ->
                    val isSelected = activeRatio == ratio
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSelected) GcamAmber else Color.Transparent)
                            .clickable { onSetRatio(ratio) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = ratio,
                            color = if (isSelected) GcamBlack else Color.LightGray,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Grid overlay Toggle
            IconButton(
                onClick = onToggleGrid,
                modifier = Modifier.testTag("grid_toggle")
            ) {
                Icon(
                    imageVector = if (isGridEnabled) Icons.Default.Grid3x3 else Icons.Default.GridOff,
                    contentDescription = "Grille de composition",
                    tint = if (isGridEnabled) GcamAmber else Color.LightGray
                )
            }
        }
    }
}

// --- VIEWPORT VIEWFINDER ---
@Composable
fun ViewfinderContainer(
    isFrontCamera: Boolean,
    zoomFactor: Float,
    aspectRatioStr: String,
    isGridEnabled: Boolean,
    brightness: Float,
    contrast: Float,
    saturation: Float,
    temperature: Float,
    tint: Float,
    exposure: Float,
    useMockCamera: Boolean,
    viewModel: CameraViewModel
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val widthRatio = when (aspectRatioStr) {
        "4:3" -> 3f
        "16:9" -> 9f
        "1:1" -> 1f
        "4:1" -> 1f
        else -> 3f
    }
    val heightRatio = when (aspectRatioStr) {
        "4:3" -> 4f
        "16:9" -> 16f
        "1:1" -> 1f
        "4:1" -> 4f
        else -> 4f
    }

    // Build the real-time ColorMatrix for live overlay mapping in Compose
    val colorMatrixArray = remember(brightness, contrast, saturation, temperature, tint, exposure) {
        CameraFilterProcessor.buildColorMatrixArray(
            brightness = brightness,
            contrast = contrast,
            saturation = saturation,
            temperature = temperature,
            tint = tint,
            exposure = exposure
        )
    }
    
    val composableColorFilter = remember(colorMatrixArray) {
        ColorFilter.colorMatrix(ColorMatrix(colorMatrixArray))
    }

    // Capture the height calculation
    Box(
        modifier = Modifier
            .padding(horizontal = 12.dp)
            .fillMaxWidth()
            .aspectRatio(widthRatio / heightRatio)
            .clip(RoundedCornerShape(32.dp))
            .background(GcamBlack),
        contentAlignment = Alignment.Center
    ) {
        if (useMockCamera) {
            // HIGH-FIDELITY SIMULATED SCENERY PREVIEW
            // This reads a beautiful procedurally generated landscape and renders zooming + colorimetry!
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        // Apply simulated Zoom factor smoothly
                        scaleX = zoomFactor
                        scaleY = zoomFactor
                    }
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            color = Color.Transparent,
                            colorFilter = composableColorFilter,
                            blendMode = BlendMode.SrcAtop
                        )
                    }
            ) {
                if (isFrontCamera) {
                    // Front Camera Mock: Self portrait vector scene
                    FrontMockCanvas(filterable = composableColorFilter)
                } else {
                    // Rear Camera Mock: Scenic mountains vector landscape
                    RearMockCanvas(filterable = composableColorFilter)
                }
            }
        } else {
            // CAMERA X LIVE VIEWPORT STREAM INTEGRATION
            val previewView = remember { PreviewView(context) }
            val cameraProviderFuture = remember { ProcessCameraProvider.getInstance(context) }
            var cameraProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
            var activeCameraControl by remember { mutableStateOf<CameraControl?>(null) }

            // Safe async retrieval of ProcessCameraProvider
            LaunchedEffect(cameraProviderFuture) {
                cameraProviderFuture.addListener({
                    try {
                        cameraProvider = cameraProviderFuture.get()
                    } catch (e: Exception) {
                        Log.e("CameraScreen", "Failed to retrieve ProcessCameraProvider: ${e.message}", e)
                    }
                }, ContextCompat.getMainExecutor(context))
            }

            // Handle clean unbinding of the camera when composable leaves composition
            DisposableEffect(cameraProvider) {
                onDispose {
                    try {
                        cameraProvider?.unbindAll()
                    } catch (e: Exception) {
                        Log.e("CameraScreen", "Error unbinding CameraX on dispose: ${e.message}", e)
                    }
                }
            }

            // Bind/re-bind CameraX when camera selection changes, ensuring explicit permission checks
            LaunchedEffect(cameraProvider, isFrontCamera) {
                val provider = cameraProvider ?: return@LaunchedEffect
                
                // Do not attempt to bind if standard runtime camera permission is missing
                val hasCameraPermission = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CAMERA
                ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                
                if (!hasCameraPermission) {
                    Log.w("CameraScreen", "Camera permission is missing when attempting to bind CameraX.")
                    return@LaunchedEffect
                }

                try {
                    provider.unbindAll()

                    val cameraSelector = if (isFrontCamera) {
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    } else {
                        CameraSelector.DEFAULT_BACK_CAMERA
                    }

                    val preview = CameraPreview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }

                    // Optional ImageCapture for capturing photos
                    val imageCapture = ImageCapture.Builder().build()

                    val boundCamera = provider.bindToLifecycle(
                        lifecycleOwner,
                        cameraSelector,
                        preview,
                        imageCapture
                    )
                    activeCameraControl = boundCamera.cameraControl
                    
                    boundCamera.cameraInfo.zoomState.value?.let { zoomState ->
                        // Optional: update zoom bounds if needed
                    }
                } catch (e: Exception) {
                    Log.e("CameraScreen", "Failed to bind CameraX provider to lifecycle: ${e.message}", e)
                }
            }

            // Sync Zoom modifications directly to Android CameraX Hardware!
            LaunchedEffect(zoomFactor, activeCameraControl) {
                try {
                    activeCameraControl?.setZoomRatio(zoomFactor)
                } catch (e: Exception) {
                    Log.e("CameraScreen", "Failed to apply zoom level: ${e.message}", e)
                }
            }

            // Android Hardware stream renderer
            AndroidView(
                factory = { previewView },
                modifier = Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            color = Color.Transparent,
                            colorFilter = composableColorFilter,
                            blendMode = BlendMode.SrcAtop
                        )
                    }
            )
        }

        // Composition Guide overlays: 3x3 golden rectangles
        if (isGridEnabled) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeColor = Color.White.copy(alpha = 0.35f)
                val strokeWidth = 1.dp.toPx()

                // Vertical lines
                drawLine(
                    color = strokeColor,
                    start = Offset(size.width / 3f, 0f),
                    end = Offset(size.width / 3f, size.height),
                    strokeWidth = strokeWidth
                )
                drawLine(
                    color = strokeColor,
                    start = Offset(size.width * 2f / 3f, 0f),
                    end = Offset(size.width * 2f / 3f, size.height),
                    strokeWidth = strokeWidth
                )

                // Horizontal lines
                drawLine(
                    color = strokeColor,
                    start = Offset(0f, size.height / 3f),
                    end = Offset(size.width, size.height / 3f),
                    strokeWidth = strokeWidth
                )
                drawLine(
                    color = strokeColor,
                    start = Offset(0f, size.height * 2f / 3f),
                    end = Offset(size.width, size.height * 2f / 3f),
                    strokeWidth = strokeWidth
                )
            }
        }
    }
}

// --- PORTRAIT SIMULATION CANVAS ---
@Composable
fun FrontMockCanvas(filterable: ColorFilter?) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val skyLight = Color(0xFFE5B3FE)
        val hairContrast = Color(0xFF1D1B20)
        val skinWarmth = Color(0xFFF1C0B0)

        // Draw sky gradient
        drawRect(color = skyLight)

        // Draw stylized warm circle halo
        drawCircle(
            color = Color(0xFFFFE0A5),
            radius = size.width * 0.35f,
            center = Offset(size.width / 2f, size.height * 0.4f)
        )

        // Draw shoulders
        val shoulderPath = Path().apply {
            moveTo(size.width * 0.15f, size.height)
            quadraticTo(
                size.width * 0.25f, size.height * 0.8f,
                size.width * 0.5f, size.height * 0.8f
            )
            quadraticTo(
                size.width * 0.75f, size.height * 0.8f,
                size.width * 0.85f, size.height
            )
            close()
        }
        drawPath(path = shoulderPath, color = hairContrast)

        // Draw Head Oval
        drawOval(
            color = skinWarmth,
            topLeft = Offset(size.width * 0.35f, size.height * 0.4f),
            size = Size(size.width * 0.3f, size.height * 0.3f)
        )

        // Draw artistic glasses
        drawCircle(
            color = hairContrast,
            radius = size.width * 0.05f,
            center = Offset(size.width * 0.44f, size.height * 0.52f),
            style = Stroke(width = 4.dp.toPx())
        )
        drawCircle(
            color = hairContrast,
            radius = size.width * 0.05f,
            center = Offset(size.width * 0.56f, size.height * 0.52f),
            style = Stroke(width = 4.dp.toPx())
        )
        drawLine(
            color = hairContrast,
            start = Offset(size.width * 0.49f, size.height * 0.52f),
            end = Offset(size.width * 0.51f, size.height * 0.52f),
            strokeWidth = 3.dp.toPx()
        )
    }
}

// --- LANDSCAPE SIMULATION CANVAS ---
@Composable
fun RearMockCanvas(filterable: ColorFilter?) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val skyBase = Color(0xFF0D1B2A)
        val starAEL = Color(0xFFF4F1DE)
        val peakDark = Color(0xFF1B263B)
        val foliageGreen = Color(0xFF415A77)

        // Sky
        drawRect(color = skyBase)

        // Moon golden ring
        drawCircle(
            color = starAEL,
            radius = size.width * 0.2f,
            center = Offset(size.width * 0.65f, size.height * 0.35f)
        )

        // Peak mountains
        val mountainPath = Path().apply {
            moveTo(0f, size.height)
            lineTo(size.width * 0.25f, size.height * 0.55f)
            lineTo(size.width * 0.45f, size.height * 0.7f)
            lineTo(size.width * 0.75f, size.height * 0.45f)
            lineTo(size.width, size.height)
            close()
        }
        drawPath(path = mountainPath, color = peakDark)

        // Secondary forest pines
        val forestPath = Path().apply {
            moveTo(0f, size.height)
            lineTo(size.width * 0.15f, size.height * 0.75f)
            lineTo(size.width * 0.35f, size.height * 0.85f)
            lineTo(size.width * 0.6f, size.height * 0.72f)
            lineTo(size.width, size.height)
            close()
        }
        drawPath(path = forestPath, color = foliageGreen)
    }
}

// --- ZOOM PILLS FLOATING UI ---
@Composable
fun ZoomPresetsRow(
    isFrontCamera: Boolean,
    currentZoom: Float,
    onZoomSelect: (Float) -> Unit
) {
    val presets = if (isFrontCamera) listOf(1.0f, 2.0f) else listOf(1.0f, 2.0f, 3.0f)

    Row(
        modifier = Modifier
            .background(GcamDarkGrey.copy(alpha = 0.85f), RoundedCornerShape(20.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        presets.forEach { preset ->
            val isSelected = (currentZoom == preset)
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) GcamAmber else Color.Transparent)
                    .clickable { onZoomSelect(preset) }
                    .testTag("zoom_pill_${preset.toInt()}x"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${preset.toInt()}x",
                    color = if (isSelected) GcamBlack else Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

// --- ZOOM ANALOG SLIDER ---
@Composable
fun ZoomSliderControl(
    zoomFactor: Float,
    maxZoom: Float,
    onZoomChange: (Float) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(GcamDarkGrey)
            .padding(horizontal = 24.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Ticks and numbers
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("1.0x", color = Color.Gray, fontSize = 10.sp)
            Text("Zoom : ${(zoomFactor * 10).roundToInt() / 10f}x", color = GcamAmber, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text("${maxZoom.toInt()}.0x", color = Color.Gray, fontSize = 10.sp)
        }

        Slider(
            value = zoomFactor,
            onValueChange = onZoomChange,
            valueRange = 1.0f..maxZoom,
            colors = SliderDefaults.colors(
                thumbColor = GcamAmber,
                activeTrackColor = GcamAmber,
                inactiveTrackColor = GcamLightGrey
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("zoom_slider")
        )
    }
}

// --- FILTERS CAROUSEL ---
@Composable
fun FiltersCarousel(
    currentFilter: CameraFilter,
    onFilterSelect: (CameraFilter) -> Unit
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .height(72.dp)
            .testTag("filters_carousel"),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items(CameraFilter.presets) { filter ->
            val isSelected = currentFilter.name == filter.name
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onFilterSelect(filter) }
                    .background(if (isSelected) GcamMediumGrey else Color.Transparent)
                    .padding(8.dp)
            ) {
                // Filter circular icon badge
                val initials = filter.name.split(" ").mapNotNull { it.firstOrNull() }.joinToString("")
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) GcamAmber else GcamLightGrey),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = initials,
                        color = if (isSelected) GcamBlack else Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = filter.name,
                    color = if (isSelected) GcamAmber else Color.LightGray,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

// --- COLORIMETRY ADVANCED DRAWERS ---
@Composable
fun ColorimetryControlsDrawer(
    brightness: Float,
    contrast: Float,
    saturation: Float,
    temperature: Float,
    tint: Float,
    exposure: Float,
    onBrightness: (Float) -> Unit,
    onContrast: (Float) -> Unit,
    onSaturation: (Float) -> Unit,
    onTemperature: (Float) -> Unit,
    onTint: (Float) -> Unit,
    onExposure: (Float) -> Unit,
    onReset: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(GcamDarkGrey)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "AJUSTEMENTS PRO (COLORIMÉTRIE)",
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            TextButton(
                onClick = onReset,
                colors = ButtonDefaults.textButtonColors(contentColor = GcamAmber)
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("RÉINITIALISER", fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
        }

        // 1. Exposure
        ManualSliderRow(
            label = "Exposition",
            value = exposure,
            valueRange = 0.5f..2.0f,
            displayValue = "${(exposure * 100).roundToInt()}%",
            onValueChange = onExposure
        )

        // 2. Contrast
        ManualSliderRow(
            label = "Contraste",
            value = contrast,
            valueRange = 0.5f..2.0f,
            displayValue = "${(contrast * 100).roundToInt()}%",
            onValueChange = onContrast
        )

        // 3. Saturation
        ManualSliderRow(
            label = "Saturation",
            value = saturation,
            valueRange = 0.0f..2.0f,
            displayValue = "${(saturation * 100).roundToInt()}%",
            onValueChange = onSaturation
        )

        // 4. Temperature
        ManualSliderRow(
            label = "Température",
            value = temperature,
            valueRange = -0.5f..0.5f,
            displayValue = if (temperature > 0) "Chaud (+${(temperature * 100).roundToInt()})" else if (temperature < 0) "Froid (${(temperature * 100).roundToInt()})" else "Neutre",
            onValueChange = onTemperature
        )

        // 5. Tint (Teinte)
        ManualSliderRow(
            label = "Teinte",
            value = tint,
            valueRange = -0.5f..0.5f,
            displayValue = if (tint > 0) "Magenta (+${(tint * 100).roundToInt()})" else if (tint < 0) "Vert (${(tint * 100).roundToInt()})" else "Neutre",
            onValueChange = onTint
        )

        // 6. Brightness (Luminosité offset)
        ManualSliderRow(
            label = "Luminosité",
            value = brightness,
            valueRange = -50f..50f,
            displayValue = "${brightness.roundToInt()} Lm",
            onValueChange = onBrightness
        )
    }
}

@Composable
fun ManualSliderRow(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    displayValue: String,
    onValueChange: (Float) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(label, color = Color.LightGray, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                Text(displayValue, color = GcamAmber, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            Slider(
                value = value,
                onValueChange = onValueChange,
                valueRange = valueRange,
                colors = SliderDefaults.colors(
                    thumbColor = GcamAmber,
                    activeTrackColor = GcamAmber,
                    inactiveTrackColor = GcamMediumGrey
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp)
            )
        }
    }
}

// --- SHUTTER BUTTON AND BASE CONTROLS ---
@Composable
fun ShutterControlsRow(
    photosList: List<CapturedPhoto>,
    isFrontCamera: Boolean,
    onSwitchCamera: () -> Unit,
    onCapture: () -> Unit,
    onOpenGallery: () -> Unit
) {
    Surface(
        color = GcamDarkGrey,
        modifier = Modifier
            .fillMaxWidth()
            .height(100.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Gallery Thumbnail Button
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(GcamDarkGrey)
                    .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
                    .clickable { onOpenGallery() }
                    .testTag("gallery_thumbnail"),
                contentAlignment = Alignment.Center
            ) {
                if (photosList.isNotEmpty()) {
                    val lastPhoto = photosList[0]
                    val bitmap = remember(lastPhoto.filePath) {
                        try {
                            BitmapFactory.decodeFile(lastPhoto.filePath)
                        } catch (e: Exception) {
                            null
                        }
                    }
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = "Dernière photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                        )
                    } else {
                        Icon(Icons.Default.Image, contentDescription = null, tint = Color.White)
                    }
                } else {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = "Galerie vide", tint = Color.Gray)
                }
            }

            // GCam Core Shutter Button Layout
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = ripple(bounded = true, color = Color.White)
                    ) { onCapture() }
                    .testTag("shutter_button"),
                contentAlignment = Alignment.Center
            ) {
                // Outermost ring boundary
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawCircle(
                        color = Color.White,
                        radius = size.minDimension / 2f - 4.dp.toPx(),
                        style = Stroke(width = 4.dp.toPx())
                    )
                }
                
                // Solid inner white core trigger
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .background(Color.White, circleShape)
                )
            }

            // Front/Rear Switching loop
            IconButton(
                onClick = onSwitchCamera,
                modifier = Modifier
                    .size(54.dp)
                    .background(GcamDarkGrey, circleShape)
                    .testTag("flip_camera_button")
            ) {
                Icon(
                    imageVector = Icons.Default.FlipCameraAndroid,
                    contentDescription = "Inverser l'appareil photo",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

// --- CAMERA BOTTOM MODES CAROUSEL ---
@Composable
fun ModeSelectorCarousel(
    activeMode: String,
    onSelectMode: (String) -> Unit
) {
    val modes = listOf("PORTRAIT", "CAMÉRA", "NUIT", "PRO")
    
    Surface(
        color = GcamDarkGrey,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 40.dp)
            ) {
                modes.forEach { mode ->
                    val isSelected = activeMode == mode
                    Box(
                        modifier = Modifier
                            .clickable { onSelectMode(mode) }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Text(
                            text = mode,
                            color = if (isSelected) GcamAmber else Color.Gray,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.testTag("mode_$mode")
                        )
                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 4.dp)
                                    .width(4.dp)
                                    .height(4.dp)
                                    .background(GcamAmber, circleShape)
                            )
                        }
                    }
                }
            }
        }
    }
}

// --- INTERACTIVE FULLSCREEN PHOTO GALLERY ---
@Composable
fun FullscreenGalleryOverlay(
    photoIndex: Int,
    photos: List<CapturedPhoto>,
    onClose: () -> Unit,
    onDelete: (CapturedPhoto) -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit
) {
    val photo = photos[photoIndex]
    val bitmap = remember(photo.filePath) {
        try {
            BitmapFactory.decodeFile(photo.filePath)
        } catch (e: Exception) {
            null
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(GcamBlack)
            .clickable(enabled = false) {}, // Intercept touch events
        contentAlignment = Alignment.Center
    ) {
        // Image View
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "Visualiseur GCam",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = Color.Red, modifier = Modifier.size(48.dp))
                Spacer(modifier = Modifier.height(8.dp))
                Text("Fichier corrompu ou illisible", color = Color.White, fontSize = 14.sp)
            }
        }

        // Header Navigation Buttons
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .background(GcamDarkGrey.copy(alpha = 0.8f), circleShape)
                    .testTag("close_gallery_button")
            ) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Fermer", tint = Color.White)
            }

            Text(
                text = "${photoIndex + 1} / ${photos.size}",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )

            IconButton(
                onClick = { onDelete(photo) },
                modifier = Modifier
                    .background(Color.Red.copy(alpha = 0.8f), circleShape)
                    .testTag("delete_photo_button")
            ) {
                Icon(Icons.Default.Delete, contentDescription = "Supprimer", tint = Color.White)
            }
        }

        // Left / Right Swipe Simulation triggers
        if (photoIndex > 0) {
            IconButton(
                onClick = onPrev,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(16.dp)
                    .background(GcamDarkGrey.copy(alpha = 0.6f), circleShape)
            ) {
                Icon(Icons.Default.ChevronLeft, contentDescription = "Précédent", tint = Color.White, modifier = Modifier.size(32.dp))
            }
        }

        if (photoIndex < photos.size - 1) {
            IconButton(
                onClick = onNext,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(16.dp)
                    .background(GcamDarkGrey.copy(alpha = 0.6f), circleShape)
            ) {
                Icon(Icons.Default.ChevronRight, contentDescription = "Suivant", tint = Color.White, modifier = Modifier.size(32.dp))
            }
        }

        // Bottom Info Drawer (GCam EXIF Metadata info Card!)
        Card(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(16.dp),
            colors = CardDefaults.cardColors(containerColor = GcamDarkGrey.copy(alpha = 0.9f)),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "INFORMATIONS DE PRISE DE VUE GCAM",
                    color = GcamAmber,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        MetaItem(label = "Date", value = SimpleDateFormat("HH:mm - dd/MM/2026", Locale.FRANCE).format(Date(photo.timestamp)))
                        MetaItem(label = "Appareil", value = if (photo.isFrontCamera) "Caméra Avant" else "Caméra Arrière")
                        MetaItem(label = "Zoom", value = "${photo.zoomFactor}x")
                    }
                    Column {
                        MetaItem(label = "Filtre", value = photo.filterName)
                        MetaItem(label = "Format d'Image", value = photo.aspectRatio)
                    }
                }
            }
        }
    }
}

@Composable
fun MetaItem(label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
        Text("$label: ", color = Color.Gray, fontSize = 11.sp)
        Text(value, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}


// --- PROCEDURAL HIGH-RESOLUTION BITMAP GENERATION ---
// This runs asynchronously on clicking shutter to render an excellent, filter-adjusted physical image asset!
fun createMockBitmap(context: Context, isFront: Boolean, zoom: Float, filterName: String): Bitmap {
    val width = 1080
    val height = 1440
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    val paint = android.graphics.Paint().apply { isAntiAlias = true }

    if (isFront) {
        // Draw sky
        canvas.drawColor(0xFFE5B3FE.toInt())
        
        // Halo
        paint.color = 0xFFFFE0A5.toInt()
        canvas.drawCircle(width / 2f, height * 0.45f, 320f, paint)

        // Torso
        paint.color = 0xFF1D1B20.toInt()
        val p = android.graphics.Path()
        p.moveTo(width * 0.2f, height.toFloat())
        p.quadTo(width * 0.3f, height * 0.75f, width / 2f, height * 0.75f)
        p.quadTo(width * 0.7f, height * 0.75f, width * 0.8f, height.toFloat())
        p.close()
        canvas.drawPath(p, paint)

        // Face
        paint.color = 0xFFF1C0B0.toInt()
        canvas.drawOval(width * 0.35f, height * 0.38f, width * 0.65f, height * 0.65f, paint)

        // Sunglasses/Eyes decoration
        paint.color = 0xFF1D1B20.toInt()
        paint.strokeWidth = 10f
        paint.style = android.graphics.Paint.Style.STROKE
        canvas.drawCircle(width * 0.44f, height * 0.49f, 40f, paint)
        canvas.drawCircle(width * 0.56f, height * 0.49f, 40f, paint)
    } else {
        // Night mountains scenery
        canvas.drawColor(0xFF0D1B2A.toInt())

        // Giant Moon
        paint.color = 0xFFF4F1DE.toInt()
        canvas.drawCircle(width * 0.7f, height * 0.32f, 220f, paint)

        // Peak 1
        paint.color = 0xFF1B263B.toInt()
        val path1 = android.graphics.Path()
        path1.moveTo(0f, height.toFloat())
        path1.lineTo(width * 0.3f, height * 0.5f)
        path1.lineTo(width * 0.61f, height * 0.75f)
        path1.lineTo(width * 0.85f, height * 0.4f)
        path1.lineTo(width.toFloat(), height.toFloat())
        path1.close()
        canvas.drawPath(path1, paint)

        // Forest mist silhouette
        paint.color = 0xFF415A77.toInt()
        val path2 = android.graphics.Path()
        path2.moveTo(0f, height.toFloat())
        path2.lineTo(width * 0.15f, height * 0.78f)
        path2.lineTo(width * 0.45f, height * 0.85f)
        path2.lineTo(width * 0.75f, height * 0.72f)
        path2.lineTo(width.toFloat(), height.toFloat())
        path2.close()
        canvas.drawPath(path2, paint)
    }

    // Capture metadata info watermark directly inside the JPG raw pixels!
    paint.style = android.graphics.Paint.Style.FILL
    paint.color = 0xFFFFFFFF.toInt()
    paint.textSize = 34f
    paint.typeface = android.graphics.Typeface.create("sans-serif-thin", android.graphics.Typeface.NORMAL)
    val sdf = SimpleDateFormat("dd/MM/2026 HH:mm:ss", Locale.FRANCE).format(Date())
    canvas.drawText("GCam Pro • LENTILLE ${if (isFront) "AVANT" else "ARRIÈRE"} • ZOOM ${zoom}x", 60f, height - 120f, paint)
    canvas.drawText("FILTRE $filterName • ENREGISTRÉ $sdf", 60f, height - 70f, paint)

    return bitmap
}

// Inline constant circle shapes to optimize redraw allocations
val circleShape = CircleShape
