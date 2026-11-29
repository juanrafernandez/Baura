package com.jrlabs.baura.search

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.google.mlkit.vision.common.InputImage
import com.jrlabs.baura.data.model.PerfumeMetadata
import com.jrlabs.baura.domain.search.PerfumeCameraReading
import com.jrlabs.baura.domain.search.PerfumeSearchMatcher
import com.jrlabs.baura.ui.screens.search.PerfumeTextRecognizer
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * ML Kit en el dispositivo: una caja dibujada pasa por el mismo reconocedor que la cámara y por la
 * lectura a lo largo del tiempo, y abre el perfume correcto (no la variante más popular).
 */
@RunWith(AndroidJUnit4::class)
class PerfumeTextRecognizerTest {

    private fun perfume(key: String, name: String, popularity: Double) =
        PerfumeMetadata(id = key, name = name, brand = "dior", brandName = "Dior", key = key, gender = "male",
            family = "woody", popularity = popularity)

    private val matcher = PerfumeSearchMatcher(listOf(
        perfume("dior_sauvage", "Sauvage", 9.7),
        perfume("dior_sauvage_eau_de_parfum", "Sauvage Eau de Parfum", 8.9),
        perfume("dior_sauvage_elixir", "Sauvage Elixir", 8.8),
        perfume("dior_eau_sauvage", "Eau Sauvage", 8.1)
    ))

    /** Una caja: marca, nombre, concentración y tamaño, en líneas separadas */
    private fun box(vararg lines: String): Bitmap {
        val bitmap = Bitmap.createBitmap(1080, 900, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 110f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        lines.forEachIndexed { index, line -> canvas.drawText(line, 540f, 200f + index * 170f, paint) }
        return bitmap
    }

    private fun recognize(bitmap: Bitmap): List<String> {
        val recognizer = PerfumeTextRecognizer {}
        val latch = CountDownLatch(1)
        var result: List<String> = emptyList()
        recognizer.recognize(InputImage.fromBitmap(bitmap, 0)) { lines ->
            result = lines
            latch.countDown()
        }
        assertThat(latch.await(20, TimeUnit.SECONDS)).isTrue()
        recognizer.close()
        return result
    }

    @Test
    fun aBoxIsReadAndTheRightPerfumeIsConfirmed() {
        val lines = recognize(box("DIOR", "SAUVAGE", "EAU DE PARFUM", "100 ml"))
        assertThat(lines.joinToString(" ").uppercase()).contains("SAUVAGE")

        val reading = PerfumeCameraReading()
        // La cámara entrega lo mismo en cada fotograma mientras se apunta a la caja
        var outcome: PerfumeCameraReading.Outcome = PerfumeCameraReading.Outcome.Reading
        for (ms in 0L..3_000L step 200L) {
            reading.add(lines, ms)
            outcome = reading.evaluate(matcher, ms)
            if (outcome is PerfumeCameraReading.Outcome.Confirmed) break
        }
        assertThat((outcome as PerfumeCameraReading.Outcome.Confirmed).metadata.key).isEqualTo("dior_sauvage_eau_de_parfum")
    }

    @Test
    fun theNameReadAsAPhraseBeatsScatteredWords() {
        val lines = recognize(box("DIOR", "EAU SAUVAGE", "EAU DE TOILETTE"))
        assertThat(matcher.confidentMatch(lines.joinToString("\n"))?.key).isEqualTo("dior_eau_sauvage")
    }
}
