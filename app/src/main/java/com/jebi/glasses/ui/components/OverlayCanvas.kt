package com.jebi.glasses.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.jebi.glasses.recognition.RecognitionState

private val BoxColor = Color(0xFF4CAF50)
private val LabelBackground = Color.Black.copy(alpha = 0.65f)
private val LabelTextStyle = TextStyle(color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)

/**
 * Purely data-driven: takes frame dimensions + recognized faces in, issues draw calls out.
 * Unmatched faces (member == null) contribute nothing — nothing is drawn for strangers.
 * Keeping this decoupled from "what to render" means a future smart-glasses display can
 * swap in a different renderer without touching the recognition pipeline.
 */
@Composable
fun OverlayCanvas(recognitionState: RecognitionState, isFrontCamera: Boolean = false, modifier: Modifier = Modifier) {
    val textMeasurer = rememberTextMeasurer()

    Canvas(modifier = modifier) {
        val frameWidth = recognitionState.frameWidth.toFloat()
        val frameHeight = recognitionState.frameHeight.toFloat()
        if (frameWidth <= 0f || frameHeight <= 0f) return@Canvas

        // Maps frame pixel coords -> view coords assuming FILL_CENTER, matching PreviewView's default scale type.
        val scale = maxOf(size.width / frameWidth, size.height / frameHeight)
        val offsetX = (size.width - frameWidth * scale) / 2f
        val offsetY = (size.height - frameHeight * scale) / 2f

        for (face in recognitionState.faces) {
            val member = face.member ?: continue
            val box = face.boundingBox
            var left = box.left * scale + offsetX
            var right = box.right * scale + offsetX
            val top = box.top * scale + offsetY
            val bottom = box.bottom * scale + offsetY

            // The raw analysis frame is never mirrored, but PreviewView mirrors the front
            // camera's display (selfie-style) — mirror box positions to match what's on screen.
            if (isFrontCamera) {
                val mirroredLeft = size.width - right
                val mirroredRight = size.width - left
                left = mirroredLeft
                right = mirroredRight
            }

            drawRoundRect(
                color = BoxColor,
                topLeft = Offset(left, top),
                size = Size(right - left, bottom - top),
                cornerRadius = CornerRadius(12f, 12f),
                style = Stroke(width = 4f)
            )

            val label = if (member.info.isNotBlank()) "${member.name}\n${member.info}" else member.name
            val layout = textMeasurer.measure(text = label, style = LabelTextStyle)
            val labelTopLeft = Offset(left, (top - layout.size.height - 12f).coerceAtLeast(0f))

            drawRoundRect(
                color = LabelBackground,
                topLeft = labelTopLeft - Offset(8f, 4f),
                size = Size(layout.size.width + 16f, layout.size.height + 8f),
                cornerRadius = CornerRadius(8f, 8f)
            )
            drawText(textLayoutResult = layout, topLeft = labelTopLeft)
        }
    }
}
