package devs.grupo5.sportpro.presentation.profile

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import java.io.ByteArrayOutputStream

/**
 * La foto se guarda dentro de users/{uid} como un data URI JPEG.
 * Así no hace falta Firebase Storage y la imagen viaja con el perfil.
 */
object ProfilePhotoCodec {
    private const val PREFIX = "data:image/jpeg;base64,"
    private const val MAX_DIMENSION = 640
    private const val JPEG_QUALITY = 80

    fun encode(bitmap: Bitmap): String {
        val scale = minOf(
            1f,
            MAX_DIMENSION.toFloat() / maxOf(bitmap.width, bitmap.height).coerceAtLeast(1)
        )
        val resized = if (scale < 1f) {
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * scale).toInt().coerceAtLeast(1),
                (bitmap.height * scale).toInt().coerceAtLeast(1),
                true
            )
        } else {
            bitmap
        }

        val output = ByteArrayOutputStream()
        resized.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output)
        return PREFIX + Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
    }

    fun decode(value: String?): Bitmap? {
        if (value.isNullOrBlank()) return null
        val base64 = value.substringAfter(PREFIX, value)
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (e: Exception) {
            null
        }
    }
}

/** Abre el selector de imágenes del sistema y devuelve la foto ya comprimida. */
@Composable
fun rememberProfilePhotoPicker(
    onPhotoSelected: (String) -> Unit,
    onError: (String) -> Unit = {}
): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            onPhotoSelected(ProfilePhotoCodec.encode(ImageDecoder.decodeBitmap(source)))
        } catch (e: Exception) {
            onError(e.message ?: "No se pudo leer la imagen seleccionada")
        }
    }
    return {
        launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }
}

/** Muestra la foto si existe; si no, deja que la pantalla pinte sus iniciales. */
@Composable
fun ProfileAvatarContent(
    photoUrl: String?,
    fallback: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String? = "Foto de perfil"
) {
    val bitmap = remember(photoUrl) { ProfilePhotoCodec.decode(photoUrl) }
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = ContentScale.Crop
        )
    } else {
        fallback()
    }
}
