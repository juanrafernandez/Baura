package com.jrlabs.baura.ui.screens.search

import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.jrlabs.baura.utils.AppLogger

/**
 * Reconocimiento de texto en el dispositivo con ML Kit (equivale al DataScannerViewController de iOS):
 * entrega las líneas de texto que se ven en cada fotograma. Junta lo leído a lo largo del tiempo
 * [com.jrlabs.baura.domain.search.PerfumeCameraReading].
 */
class PerfumeTextRecognizer(private val onLines: (List<String>) -> Unit) : ImageAnalysis.Analyzer {

    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(imageProxy: ImageProxy) {
        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            imageProxy.close()
            return
        }
        val image = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
        // Con STRATEGY_KEEP_ONLY_LATEST no se acumulan fotogramas: el siguiente llega al cerrar este
        recognize(image) { lines -> onLines(lines); imageProxy.close() }
    }

    fun recognize(image: InputImage, onResult: (List<String>) -> Unit) {
        recognizer.process(image)
            .addOnSuccessListener { text -> onResult(lines(text)) }
            .addOnFailureListener { e ->
                AppLogger.error(TAG, "Text recognition failed", e)
                onResult(emptyList())
            }
    }

    fun close() = recognizer.close()

    companion object {
        private const val TAG = "PerfumeTextRecognizer"

        /** Las líneas de todos los bloques, como los `transcript` de los elementos de texto de VisionKit */
        fun lines(text: Text): List<String> = text.textBlocks.flatMap { block -> block.lines.map { it.text } }
    }
}
