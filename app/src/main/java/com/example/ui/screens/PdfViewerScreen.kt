package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ExportedPdfItem
import com.example.ui.components.AppIcons
import com.example.ui.theme.JetBrainsMonoFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

private sealed interface PdfRenderState {
    data object Loading : PdfRenderState
    data class Ready(val pages: List<Bitmap>) : PdfRenderState
    data class Error(val message: String) : PdfRenderState
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfViewerScreen(
    pdfItem: ExportedPdfItem,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onShare: () -> Unit,
    onSaveCopy: () -> Unit
) {
    BackHandler(onBack = onBack)

    var renderState by remember(pdfItem.filePath) { mutableStateOf<PdfRenderState>(PdfRenderState.Loading) }
    var zoomScale by remember(pdfItem.filePath) { mutableFloatStateOf(1f) }
    var panOffset by remember(pdfItem.filePath) { mutableStateOf(Offset.Zero) }

    LaunchedEffect(pdfItem.filePath) {
        renderState = PdfRenderState.Loading
        renderState = withContext(Dispatchers.IO) {
            renderPdfPages(pdfItem.file)
        }
    }

    DisposableEffect(renderState) {
        val pagesToClean = (renderState as? PdfRenderState.Ready)?.pages.orEmpty()
        onDispose {
            pagesToClean.forEach { bitmap ->
                if (!bitmap.isRecycled) {
                    bitmap.recycle()
                }
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("pdf_viewer_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = pdfItem.fileName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val pageCount = (renderState as? PdfRenderState.Ready)?.pages?.size
                        Text(
                            text = if (pageCount != null) {
                                "${pdfItem.monthYearLabel} • $pageCount ${if (pageCount == 1) "Page" else "Pages"}"
                            } else {
                                pdfItem.monthYearLabel
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = onSaveCopy,
                        modifier = Modifier.testTag("pdf_viewer_save_copy_button")
                    ) {
                        Icon(
                            imageVector = AppIcons.Backup,
                            contentDescription = stringResource(R.string.cd_save_pdf_copy)
                        )
                    }
                    IconButton(
                        onClick = onShare,
                        modifier = Modifier.testTag("pdf_viewer_share_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = stringResource(R.string.cd_share_pdf)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            if (renderState is PdfRenderState.Ready) {
                Surface(
                    tonalElevation = 4.dp,
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                val next = (zoomScale - 0.5f).coerceAtLeast(1f)
                                zoomScale = next
                                if (next <= 1.01f) panOffset = Offset.Zero
                            },
                            enabled = zoomScale > 1f,
                            modifier = Modifier.testTag("pdf_zoom_out_button")
                        ) {
                            Icon(
                                imageVector = AppIcons.ZoomOut,
                                contentDescription = stringResource(R.string.cd_zoom_out)
                            )
                        }

                        TextButton(
                            onClick = {
                                zoomScale = 1f
                                panOffset = Offset.Zero
                            },
                            modifier = Modifier.testTag("pdf_zoom_reset_button")
                        ) {
                            Text(
                                text = "${(zoomScale * 100).roundToInt()}%",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }

                        IconButton(
                            onClick = {
                                zoomScale = (zoomScale + 0.5f).coerceAtMost(3f)
                            },
                            enabled = zoomScale < 3f,
                            modifier = Modifier.testTag("pdf_zoom_in_button")
                        ) {
                            Icon(
                                imageVector = AppIcons.ZoomIn,
                                contentDescription = stringResource(R.string.cd_zoom_in)
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
                .clipToBounds()
        ) {
            when (val state = renderState) {
                is PdfRenderState.Loading -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator()
                        Text(
                            text = stringResource(R.string.pdf_viewer_loading),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                is PdfRenderState.Error -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = AppIcons.Pdf,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }

                is PdfRenderState.Ready -> {
                    val totalPages = state.pages.size
                    val zoomModifier = if (zoomScale > 1.01f) {
                        Modifier
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onDoubleTap = {
                                        zoomScale = 1f
                                        panOffset = Offset.Zero
                                    }
                                )
                            }
                            .pointerInput(Unit) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    val newScale = (zoomScale * zoom).coerceIn(1f, 3f)
                                    zoomScale = newScale
                                    if (newScale <= 1.01f) {
                                        panOffset = Offset.Zero
                                    } else {
                                        val maxPanX = size.width * (newScale - 1f) / 2f
                                        val maxPanY = size.height * (newScale - 1f) / 2f
                                        panOffset = Offset(
                                            x = (panOffset.x + pan.x).coerceIn(-maxPanX, maxPanX),
                                            y = (panOffset.y + pan.y).coerceIn(-maxPanY, maxPanY)
                                        )
                                    }
                                }
                            }
                    } else {
                        Modifier.pointerInput(Unit) {
                            detectTapGestures(
                                onDoubleTap = {
                                    zoomScale = 2f
                                    panOffset = Offset.Zero
                                }
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(zoomModifier)
                            .graphicsLayer(
                                scaleX = zoomScale,
                                scaleY = zoomScale,
                                translationX = panOffset.x,
                                translationY = panOffset.y
                            )
                    ) {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("pdf_viewer_pages_list"),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            itemsIndexed(state.pages) { index, bitmap ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = MaterialTheme.colorScheme.surface
                                    ) {
                                        Text(
                                            text = "Page ${index + 1} of $totalPages",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = JetBrainsMonoFamily
                                            ),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }

                                    val aspect = if (bitmap.height > 0) {
                                        bitmap.width.toFloat() / bitmap.height.toFloat()
                                    } else {
                                        595f / 842f
                                    }
                                    Card(
                                        shape = RoundedCornerShape(8.dp),
                                        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                                        colors = CardDefaults.cardColors(containerColor = Color.White),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Image(
                                            bitmap = bitmap.asImageBitmap(),
                                            contentDescription = "PDF Page ${index + 1}",
                                            contentScale = ContentScale.FillWidth,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .aspectRatio(aspect)
                                        )
                                    }
                                }
                            }
                            item {
                                Spacer(modifier = Modifier.width(1.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun renderPdfPages(file: File): PdfRenderState {
    if (!file.exists() || !file.canRead() || file.length() <= 0L) {
        return PdfRenderState.Error("Unable to open this PDF file. It may be missing or inaccessible.")
    }
    var pfd: ParcelFileDescriptor? = null
    var renderer: PdfRenderer? = null
    val bitmaps = mutableListOf<Bitmap>()
    return try {
        pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        renderer = PdfRenderer(pfd)
        if (renderer.pageCount <= 0) {
            PdfRenderState.Error("This PDF file has no readable pages.")
        } else {
            val renderScale = 2 // High-DPI crisp A4 text rendering (~1190x1684)
            for (i in 0 until renderer.pageCount) {
                val page = renderer.openPage(i)
                try {
                    val width = (page.width * renderScale).coerceIn(300, 1800)
                    val height = (page.height * renderScale).coerceIn(400, 2600)
                    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(AndroidColor.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bitmaps.add(bmp)
                } finally {
                    page.close()
                }
            }
            PdfRenderState.Ready(bitmaps)
        }
    } catch (e: Exception) {
        bitmaps.forEach { if (!it.isRecycled) it.recycle() }
        PdfRenderState.Error("Unable to open this PDF file: ${e.localizedMessage ?: "Corrupted file"}")
    } finally {
        runCatching { renderer?.close() }
        runCatching { pfd?.close() }
    }
}
