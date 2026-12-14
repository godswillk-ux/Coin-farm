package com.example.vision

import android.graphics.Bitmap
import android.media.Image

object BitmapUtils {
    fun bitmapToPixelBuffer(bitmap: Bitmap): PixelBuffer {
        val safeBitmap = if (bitmap.config == Bitmap.Config.ARGB_8888) {
            bitmap
        } else {
            bitmap.copy(Bitmap.Config.ARGB_8888, false)
        }
        val pixels = IntArray(safeBitmap.width * safeBitmap.height)
        safeBitmap.getPixels(pixels, 0, safeBitmap.width, 0, 0, safeBitmap.width, safeBitmap.height)
        if (safeBitmap !== bitmap) {
            safeBitmap.recycle()
        }
        return PixelBuffer(bitmap.width, bitmap.height, pixels)
    }

    fun imageToPixelBuffer(image: Image, targetWidth: Int, targetHeight: Int): PixelBuffer? {
        val plane = image.planes.firstOrNull() ?: return null
        val buffer = plane.buffer
        val pixelStride = plane.pixelStride
        val rowStride = plane.rowStride
        val rowPadding = rowStride - pixelStride * targetWidth

        val tempWidth = targetWidth + rowPadding / pixelStride
        val rawBitmap = Bitmap.createBitmap(tempWidth, targetHeight, Bitmap.Config.ARGB_8888)
        rawBitmap.copyPixelsFromBuffer(buffer)

        val cropped = if (tempWidth != targetWidth) {
            Bitmap.createBitmap(rawBitmap, 0, 0, targetWidth, targetHeight).also {
                rawBitmap.recycle()
            }
        } else {
            rawBitmap
        }
        val pixelBuffer = bitmapToPixelBuffer(cropped)
        cropped.recycle()
        return pixelBuffer
    }
}
