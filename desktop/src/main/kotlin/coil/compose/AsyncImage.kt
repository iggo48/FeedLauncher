package coil.compose

import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale

/** Android-style coil 2 entry point backed by coil 3. */
@Composable
fun AsyncImage(
    model: Any?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    onSuccess: ((Any) -> Unit)? = null,
    onError: ((Any) -> Unit)? = null,
    alignment: Alignment = Alignment.Center,
    contentScale: ContentScale = ContentScale.Fit,
    alpha: Float = 1f
) {
    coil3.compose.AsyncImage(
        model = model,
        contentDescription = contentDescription,
        modifier = modifier,
        onSuccess = onSuccess?.let { cb -> { s: coil3.compose.AsyncImagePainter.State.Success -> cb(s) } },
        onError = onError?.let { cb -> { s: coil3.compose.AsyncImagePainter.State.Error -> cb(s) } },
        alignment = alignment,
        contentScale = contentScale,
        alpha = alpha
    )
}
