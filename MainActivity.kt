package ir.photocopy.app

import android.content.ContentValues
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

private val Navy = Color(0xFF14213D)
private val Blue = Color(0xFF2563EB)
private val Mint = Color(0xFF14B8A6)
private val SurfaceTint = Color(0xFFF3F6FC)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            PhotoCopyTheme {
                PhotoCopyScreen(
                    onChoose = { uri, onState -> copyPhoto(uri, onState) }
                )
            }
        }
    }

    private fun copyPhoto(uri: Uri, onState: (String, Boolean) -> Unit) {
        onState("در حال کپی عکس با کیفیت اصلی…", false)
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { saveExactCopy(uri) }
            }
            result.onSuccess { name ->
                onState("عکس با موفقیت ذخیره شد\n$name", true)
            }.onFailure { error ->
                onState("ذخیره‌سازی انجام نشد: ${error.localizedMessage ?: "خطای نامشخص"}", false)
            }
        }
    }

    /**
     * Copies the original byte stream. No bitmap decoding, recompression,
     * resizing, metadata rewriting, or format conversion is performed.
     */
    private fun saveExactCopy(source: Uri): String {
        val resolver = contentResolver
        val mime = resolver.getType(source) ?: "image/jpeg"
        val extension = findExtension(source, mime)
        val fileName = "${UUID.randomUUID().toString().replace("-", "")}.$extension"

        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, mime)
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/PhotoCopy")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }

        val destination = resolver.insert(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values
        ) ?: error("امکان ساخت فایل خروجی وجود ندارد")

        try {
            val input = resolver.openInputStream(source)
                ?: error("خواندن فایل ورودی ممکن نیست")
            val output = resolver.openOutputStream(destination, "w")
                ?: error("نوشتن فایل خروجی ممکن نیست")

            input.use { inputStream ->
                output.use { outputStream ->
                    val buffer = ByteArray(256 * 1024)
                    while (true) {
                        val count = inputStream.read(buffer)
                        if (count < 0) break
                        outputStream.write(buffer, 0, count)
                    }
                    outputStream.flush()
                }
            }

            val ready = ContentValues().apply {
                put(MediaStore.Images.Media.IS_PENDING, 0)
            }
            resolver.update(destination, ready, null, null)
            return fileName
        } catch (t: Throwable) {
            resolver.delete(destination, null, null)
            throw t
        }
    }

    private fun findExtension(uri: Uri, mime: String): String {
        val displayName = contentResolver.query(
            uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
            null, null, null
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
        val fromName = displayName
            ?.substringAfterLast('.', "")
            ?.lowercase()
            ?.takeIf { it.matches(Regex("[a-z0-9]{2,5}")) }

        if (fromName != null) return fromName

        return android.webkit.MimeTypeMap.getSingleton()
            .getExtensionFromMimeType(mime)
            ?.lowercase() ?: "img"
    }
}

@Composable
private fun PhotoCopyTheme(content: @Composable () -> Unit) {
    val colors = lightColorScheme(
        primary = Blue,
        secondary = Mint,
        background = SurfaceTint,
        surface = Color.White,
        onPrimary = Color.White,
        onBackground = Navy,
        onSurface = Navy
    )
    MaterialTheme(colorScheme = colors, content = content)
}

@Composable
private fun PhotoCopyScreen(onChoose: (Uri, (String, Boolean) -> Unit) -> Unit) {
    var status by remember { mutableStateOf("یک عکس انتخاب کن تا نسخه‌ای دقیقاً مشابه ذخیره شود.") }
    var isSuccess by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            busy = true
            isSuccess = false
            onChoose(uri) { message, success ->
                status = message
                isSuccess = success
                busy = false
            }
        }
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Scaffold(containerColor = SurfaceTint) { padding ->
            Box(
                modifier = Modifier.fillMaxSize().padding(padding)
                    .background(
                        Brush.verticalGradient(listOf(Color(0xFFEAF1FF), SurfaceTint))
                    )
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)
                        .align(Alignment.TopCenter),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(Modifier.height(46.dp))
                    Box(
                        modifier = Modifier.size(76.dp).background(
                            Brush.linearGradient(listOf(Blue, Mint)), CircleShape
                        ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.ContentCopy, null, tint = Color.White,
                            modifier = Modifier.size(34.dp))
                    }
                    Spacer(Modifier.height(18.dp))
                    Text("عکس‌کپی", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Navy)
                    Spacer(Modifier.height(6.dp))
                    Text("کپی سریع عکس، بدون تغییر کیفیت", color = Color(0xFF64748B), fontSize = 14.sp)

                    Spacer(Modifier.height(42.dp))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(28.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 5.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier.size(66.dp).background(Color(0xFFEFF4FF), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.PhotoLibrary, null, tint = Blue,
                                    modifier = Modifier.size(32.dp))
                            }
                            Spacer(Modifier.height(16.dp))
                            Text("انتخاب تصویر", fontSize = 20.sp,
                                fontWeight = FontWeight.Bold, color = Navy)
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "عکس از گالری انتخاب می‌شود و یک نسخه با نام تصادفی در پوشه Pictures/PhotoCopy ذخیره خواهد شد.",
                                color = Color(0xFF64748B), fontSize = 13.sp,
                                lineHeight = 22.sp
                            )
                            Spacer(Modifier.height(22.dp))
                            Button(
                                onClick = { picker.launch(arrayOf("image/*")) },
                                enabled = !busy,
                                modifier = Modifier.fillMaxWidth().height(54.dp),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                if (busy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = Color.White, strokeWidth = 2.dp
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text("در حال ذخیره…")
                                } else {
                                    Icon(Icons.Default.Image, null)
                                    Spacer(Modifier.width(9.dp))
                                    Text("انتخاب عکس از گالری", fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(18.dp))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.82f))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                if (isSuccess) Icons.Default.CheckCircle else Icons.Default.ContentCopy,
                                null,
                                tint = if (isSuccess) Color(0xFF0F9D72) else Mint,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(status, color = Navy, fontSize = 13.sp, lineHeight = 21.sp)
                        }
                    }

                    Spacer(Modifier.height(22.dp))
                    Text("بدون فشرده‌سازی  •  نام تصادفی  •  کپی مستقیم فایل",
                        color = Color(0xFF718096), fontSize = 11.sp)
                }
            }
        }
    }
}
