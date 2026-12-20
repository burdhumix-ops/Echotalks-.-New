package co.znxdnd.echotalk.ui.screens.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.znxdnd.echotalk.data.editor.EditDocument
import co.znxdnd.echotalk.data.editor.EditorTextFontStyle
import co.znxdnd.echotalk.data.editor.StickerLayer
import co.znxdnd.echotalk.data.editor.TextLayer
import coil.compose.AsyncImage

@Composable
internal fun BoxScope.EditorOverlayStageLayer(
    doc: EditDocument,
    onUpdateTextLayer: (TextLayer) -> Unit,
    onUpdateStickerLayer: (StickerLayer) -> Unit
) {
    doc.textLayers.forEach { layer ->
        Text(
            text = layer.text,
            color = Color(layer.colorArgb.toInt()),
            fontSize = (layer.sizeSp * layer.scale).sp,
            fontWeight = if (layer.fontStyle == EditorTextFontStyle.BOLD_POP) FontWeight.ExtraBold else FontWeight.SemiBold,
            fontFamily = when (layer.fontStyle) {
                EditorTextFontStyle.CLASSIC -> FontFamily.Serif
                EditorTextFontStyle.MONO -> FontFamily.Monospace
                else -> FontFamily.SansSerif
            },
            modifier = Modifier
                .graphicsLayer {
                    translationX = (layer.x - 0.5f) * 400f
                    translationY = (layer.y - 0.5f) * 400f
                    rotationZ = layer.rotationDeg
                }
                .pointerInput(layer.id) {
                    detectTransformGestures { _, pan, zoom, rot ->
                        onUpdateTextLayer(
                            layer.copy(
                                x = (layer.x + pan.x / 400f).coerceIn(0.05f, 0.95f),
                                y = (layer.y + pan.y / 400f).coerceIn(0.05f, 0.95f),
                                scale = (layer.scale * zoom).coerceIn(0.5f, 3f),
                                rotationDeg = layer.rotationDeg + rot
                            )
                        )
                    }
                }
                .background(Color(layer.backgroundArgb.toInt()), RoundedCornerShape(8.dp))
                .padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }

    doc.stickerLayers.forEach { st ->
        val gestureModifier = Modifier
            .graphicsLayer {
                translationX = (st.x - 0.5f) * 400f
                translationY = (st.y - 0.5f) * 400f
                rotationZ = st.rotationDeg
            }
            .pointerInput(st.id) {
                detectTransformGestures { _, pan, zoom, rot ->
                    onUpdateStickerLayer(
                        st.copy(
                            x = (st.x + pan.x / 400f).coerceIn(0.05f, 0.95f),
                            y = (st.y + pan.y / 400f).coerceIn(0.05f, 0.95f),
                            scale = (st.scale * zoom).coerceIn(0.5f, 3f),
                            rotationDeg = st.rotationDeg + rot
                        )
                    )
                }
            }
        if (st.isEmoji) {
            Text(
                text = st.stickerRef,
                fontSize = (40f * st.scale).sp,
                modifier = gestureModifier
            )
        } else {
            AsyncImage(
                model = st.stickerRef,
                contentDescription = st.label.ifBlank { "Sticker" },
                contentScale = ContentScale.Crop,
                modifier = gestureModifier
                    .size((76f * st.scale).dp)
                    .clip(RoundedCornerShape(12.dp))
            )
        }
    }
}
