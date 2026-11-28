package com.jrlabs.baura.ui.screens.library.share

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.core.view.doOnLayout
import com.jrlabs.baura.utils.AppLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

/**
 * ShareService - Service to render Compose views to bitmaps for sharing
 * Equivalent to FragranceLibraryShareService.swift
 */
object ShareService {

    /**
     * Renders a Composable to a Bitmap
     * @param context Activity context
     * @param width Target width in pixels
     * @param height Target height in pixels
     * @param content The Composable to render
     * @return Bitmap or null if rendering failed
     */
    suspend fun renderComposableToBitmap(
        context: Context,
        width: Int,
        height: Int,
        content: @Composable () -> Unit
    ): Bitmap? = withContext(Dispatchers.Main) {
        try {
            suspendCancellableCoroutine { continuation ->
                val composeView = ComposeView(context).apply {
                    setContent(content)
                }

                // Measure and layout
                val widthSpec = View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY)
                val heightSpec = View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY)

                composeView.measure(widthSpec, heightSpec)
                composeView.layout(0, 0, width, height)

                // Add to window temporarily for proper rendering
                if (context is Activity) {
                    val rootView = context.window.decorView.findViewById<ViewGroup>(android.R.id.content)
                    rootView.addView(
                        composeView,
                        ViewGroup.LayoutParams(width, height)
                    )

                    composeView.doOnLayout {
                        try {
                            // Create bitmap
                            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                            val canvas = Canvas(bitmap)
                            composeView.draw(canvas)

                            // Remove view
                            rootView.removeView(composeView)

                            continuation.resume(bitmap)
                        } catch (e: Exception) {
                            rootView.removeView(composeView)
                            AppLogger.error("ShareService", "Error rendering to bitmap", e)
                            continuation.resume(null)
                        }
                    }
                } else {
                    // Fallback without adding to window
                    try {
                        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        val canvas = Canvas(bitmap)
                        composeView.draw(canvas)
                        continuation.resume(bitmap)
                    } catch (e: Exception) {
                        AppLogger.error("ShareService", "Error rendering to bitmap (fallback)", e)
                        continuation.resume(null)
                    }
                }
            }
        } catch (e: Exception) {
            AppLogger.error("ShareService", "Error in renderComposableToBitmap", e)
            null
        }
    }

    /**
     * Calculate dimensions in pixels for Story format (9:16 ratio)
     * Default: 390 x 693 dp -> pixels based on density
     */
    fun getStoryDimensions(context: Context): Pair<Int, Int> {
        val density = context.resources.displayMetrics.density
        val width = (390 * density).toInt()
        val height = (693 * density).toInt()
        return width to height
    }
}
