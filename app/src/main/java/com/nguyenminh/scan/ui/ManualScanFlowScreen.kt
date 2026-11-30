package com.nguyenminh.scan.ui

import android.graphics.Bitmap
import android.graphics.PointF
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.nguyenminh.scan.ImageProcessor
import com.nguyenminh.scan.ScanFilter
import kotlin.math.hypot
import kotlin.math.min

data class PendingScannedPage(
    val id: Long,
    val croppedBitmap: Bitmap,
    val filter: ScanFilter = ScanFilter.ENHANCE
) {
    val displayBitmap: Bitmap
        get() = ImageProcessor.applyFilter(croppedBitmap, filter)
}

@Composable
fun ManualCropScreen(
    sourceBitmap: Bitmap,
    onRotateSource: () -> Unit,
    onCancel: () -> Unit,
    onConfirmCrop: (Bitmap) -> Unit
) {
    val corners = remember(sourceBitmap) {
        mutableStateListOf(
            PointF(0.06f, 0.06f),
            PointF(0.94f, 0.06f),
            PointF(0.94f, 0.94f),
            PointF(0.06f, 0.94f)
        )
    }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    var activeCornerIndex by remember { mutableIntStateOf(-1) }

    val imageRect = remember(boxSize, sourceBitmap) {
        if (boxSize.width == 0 || boxSize.height == 0) {
            null
        } else {
            val scale = min(
                boxSize.width.toFloat() / sourceBitmap.width.toFloat(),
                boxSize.height.toFloat() / sourceBitmap.height.toFloat()
            )
            val drawW = sourceBitmap.width * scale
            val drawH = sourceBitmap.height * scale
            val left = (boxSize.width - drawW) / 2f
            val top = (boxSize.height - drawH) / 2f
            listOf(left, top, drawW, drawH)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0E1116))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12px.value.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onCancel) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Quay lại",
                    tint = Color.White
                )
            }
            Text(
                text = "Kéo 4 góc khớp mép giấy",
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            IconButton(onClick = onRotateSource) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.RotateRight,
                    contentDescription = "Xoay 90 độ",
                    tint = Color.White
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(12.dp)
                .onSizeChanged { boxSize = it }
                .pointerInput(imageRect) {
                    val rect = imageRect ?: return@pointerInput
                    val left = rect[0]
                    val top = rect[1]
                    val drawW = rect[2]
                    val drawH = rect[3]

                    detectDragGestures(
                        onDragStart = { offset ->
                            var bestIdx = -1
                            var bestDist = 110f
                            corners.forEachIndexed { idx, pt ->
                                val px = left + pt.x * drawW
                                val py = top + pt.y * drawH
                                val d = hypot((offset.x - px).toDouble(), (offset.y - py).toDouble()).toFloat()
                                if (d < bestDist) {
                                    bestDist = d
                                    bestIdx = idx
                                }
                            }
                            activeCornerIndex = bestIdx
                        },
                        onDragEnd = { activeCornerIndex = -1 },
                        onDragCancel = { activeCornerIndex = -1 },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            val idx = activeCornerIndex
                            if (idx in 0..3 && drawW > 0f && drawH > 0f) {
                                val cur = corners[idx]
                                val nx = (cur.x + dragAmount.x / drawW).coerceIn(0f, 1f)
                                val ny = (cur.y + dragAmount.y / drawH).coerceIn(0f, 1f)
                                corners[idx] = PointF(nx, ny)
                            }
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Image(
                bitmap = sourceBitmap.asImageBitmap(),
                contentDescription = "Ảnh tài liệu",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )

            Canvas(modifier = Modifier.fillMaxSize()) {
                val rect = imageRect ?: return@Canvas
                val left = rect[0]
                val top = rect[1]
                val drawW = rect[2]
                val drawH = rect[3]

                val pts = corners.map { pt ->
                    Offset(left + pt.x * drawW, top + pt.y * drawH)
                }

                val path = Path().apply {
                    moveTo(pts[0].x, pts[0].y)
                    lineTo(pts[1].x, pts[1].y)
                    lineTo(pts[2].x, pts[2].y)
                    lineTo(pts[3].x, pts[3].y)
                    close()
                }

                drawPath(
                    path = path,
                    color = Color(0xFF38BDF8),
                    style = Stroke(width = 6f)
                )

                pts.forEachIndexed { idx, offset ->
                    val isSelected = idx == activeCornerIndex
                    drawCircle(
                        color = if (isSelected) Color(0xFFFACC15) else Color(0xFF38BDF8),
                        radius = if (isSelected) 28f else 22f,
                        center = offset
                    )
                    drawCircle(
                        color = Color.White,
                        radius = if (isSelected) 16f else 12f,
                        center = offset
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
            ) {
                Text("Hủy")
            }
            Button(
                onClick = {
                    val cropped = ImageProcessor.perspectiveCrop(sourceBitmap, corners.toList())
                    onConfirmCrop(cropped)
                },
                modifier = Modifier.weight(1.4f),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0F4C81))
            ) {
                Icon(Icons.Default.Check, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Cắt trang này")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatchReviewScreen(
    pages: List<PendingScannedPage>,
    onChangeFilter: (Long, ScanFilter) -> Unit,
    onDeletePage: (Long) -> Unit,
    onAddMoreCamera: () -> Unit,
    onAddMoreGallery: () -> Unit,
    onBack: () -> Unit,
    onSavePdf: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Xem lại (${pages.size} trang)", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Quay lại",
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .navigationBarsPadding()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onAddMoreCamera,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Chụp thêm")
                    }
                    OutlinedButton(
                        onClick = onAddMoreGallery,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Thư viện")
                    }
                }
                Button(
                    onClick = onSavePdf,
                    enabled = pages.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Check, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Xuất file PDF")
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            itemsIndexed(pages, key = { _, item -> item.id }) { index, page ->
                val displayBmp = remember(page.id, page.filter) { page.displayBitmap }
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Trang ${index + 1}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            IconButton(onClick = { onDeletePage(page.id) }) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Xóa trang",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }

                        Image(
                            bitmap = displayBmp.asImageBitmap(),
                            contentDescription = "Trang ${index + 1}",
                            contentScale = ContentScale.FillWidth,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                        )

                        Spacer(Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ScanFilter.entries.forEach { f ->
                                FilterChip(
                                    selected = page.filter == f,
                                    onClick = { onChangeFilter(page.id, f) },
                                    label = { Text(f.label) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
