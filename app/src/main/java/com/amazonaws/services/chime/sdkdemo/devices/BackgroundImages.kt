/*
 * Copyright Amazon.com, Inc. or its affiliates. All Rights Reserved.
 * SPDX-License-Identifier: Apache-2.0
 */

package com.amazonaws.services.chime.sdkdemo.devices

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.exifinterface.media.ExifInterface
import com.amazonaws.services.chime.sdkdemo.R
import java.io.File
import java.io.IOException
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The background images: the Beach sample and the images the user uploaded, oldest first. Uploads are JPEGs in app
 * storage; one that could not be saved stays in memory until the app process ends.
 */
class BackgroundImages(private val context: Context) {
    class Added(val id: String, val saved: Boolean)

    private val dir = File(context.filesDir, DIR)
    private val unsaved = mutableMapOf<String, Bitmap>()

    var ids by mutableStateOf(ordered(dir.list()?.toList() ?: emptyList()))
        private set

    /** Decodes, scales and saves the picked image; null when it cannot be read as an image. */
    suspend fun add(uri: Uri): Added? {
        val bitmap = withContext(Dispatchers.IO) { decode(uri) } ?: return null
        val id = nextId(ids)
        unsaved[id] = bitmap
        ids = ids + id
        val saved = withContext(Dispatchers.IO) { save(id, bitmap) }
        if (saved) unsaved.remove(id)
        return Added(id, saved)
    }

    fun delete(id: String) {
        unsaved.remove(id)
        file(id).delete()
        ids = ids - id
    }

    /** The image for [id], or Beach when [id] is empty or its image is gone. */
    fun bitmap(id: String): Bitmap =
        id.takeIf { it in ids }?.let { unsaved[it] ?: BitmapFactory.decodeFile(file(it).path) }
            ?: BitmapFactory.decodeResource(context.resources, R.drawable.beach)

    suspend fun thumbnail(id: String): Bitmap? =
        unsaved[id] ?: withContext(Dispatchers.IO) {
            BitmapFactory.decodeFile(file(id).path, BitmapFactory.Options().apply { inSampleSize = THUMBNAIL_SAMPLE_SIZE })
        }

    private fun file(id: String) = File(dir, "$id$SUFFIX")

    private fun decode(uri: Uri): Bitmap? = try {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            null
        } else {
            val options = BitmapFactory.Options().apply { inSampleSize = sampleSize(max(bounds.outWidth, bounds.outHeight), MAX_SIDE) }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }?.let { decoded ->
                val orientation = runCatching {
                    resolver.openInputStream(uri)?.use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }
                }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL
                upright(decoded, orientation)
            }
        }
    } catch (e: IOException) {
        null
    } catch (e: SecurityException) {
        null
    }

    private fun upright(decoded: Bitmap, orientation: Int): Bitmap {
        val (width, height) = scaledSize(decoded.width, decoded.height, MAX_SIDE)
        val matrix = Matrix().apply {
            setScale(width / decoded.width.toFloat(), height / decoded.height.toFloat())
            when (orientation) {
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> postScale(-1f, 1f)
                ExifInterface.ORIENTATION_ROTATE_180 -> postRotate(180f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> postScale(1f, -1f)
                ExifInterface.ORIENTATION_TRANSPOSE -> {
                    postRotate(90f)
                    postScale(-1f, 1f)
                }
                ExifInterface.ORIENTATION_ROTATE_90 -> postRotate(90f)
                ExifInterface.ORIENTATION_TRANSVERSE -> {
                    postRotate(-90f)
                    postScale(-1f, 1f)
                }
                ExifInterface.ORIENTATION_ROTATE_270 -> postRotate(-90f)
            }
        }
        return Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
    }

    private fun save(id: String, bitmap: Bitmap): Boolean {
        val target = file(id)
        val written = try {
            dir.mkdirs()
            target.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
        } catch (e: IOException) {
            false
        }
        if (!written) target.delete()
        return written
    }

    companion object {
        private const val DIR = "background-images"
        private const val PREFIX = "image-"
        private const val SUFFIX = ".jpg"
        private const val MAX_SIDE = 1280
        private const val JPEG_QUALITY = 85
        private const val THUMBNAIL_SAMPLE_SIZE = 8

        /** Saved image ids from the file names in the images folder, oldest first. */
        fun ordered(fileNames: List<String>): List<String> =
            fileNames.filter { it.endsWith(SUFFIX) }.map { it.removeSuffix(SUFFIX) }.filter { number(it) != null }.sortedBy { number(it) }

        fun nextId(ids: List<String>): String = "$PREFIX${(ids.mapNotNull(::number).maxOrNull() ?: 0) + 1}"

        /** The largest power-of-two decode step that keeps the longest side at least [maxSide]. */
        fun sampleSize(longest: Int, maxSide: Int): Int {
            var size = 1
            while (longest / (size * 2) >= maxSide) size *= 2
            return size
        }

        /** [width] x [height] scaled down so the longest side is at most [maxSide]; never scaled up. */
        fun scaledSize(width: Int, height: Int, maxSide: Int): Pair<Int, Int> {
            val longest = max(width, height)
            if (longest <= maxSide) return width to height
            val scale = maxSide.toDouble() / longest
            return max(1, (width * scale).roundToInt()) to max(1, (height * scale).roundToInt())
        }

        private fun number(id: String): Int? = id.removePrefix(PREFIX).takeIf { id.startsWith(PREFIX) }?.toIntOrNull()
    }
}
