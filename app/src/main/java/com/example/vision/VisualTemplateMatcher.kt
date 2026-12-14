package com.example.vision

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class PixelBuffer(
    val width: Int,
    val height: Int,
    val argb: IntArray
)

data class ScreenRect(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
) {
    fun overlaps(other: ScreenRect): Boolean {
        return left < other.right && right > other.left && top < other.bottom && bottom > other.top
    }
}

data class TemplateSpec(
    val id: String,
    val name: String,
    val buffer: PixelBuffer,
    val threshold: Float,
    val tapAnchorX: Float,
    val tapAnchorY: Float,
    val cropLeft: Float = 0f,
    val cropTop: Float = 0f,
    val cropRight: Float = 1f,
    val cropBottom: Float = 1f,
    val foregroundWeighted: Boolean = false,
    val priority: Int = 5
)

data class MatchResult(
    val targetId: String,
    val targetName: String,
    val confidence: Float,
    val tapX: Int,
    val tapY: Int,
    val boundingBox: ScreenRect,
    val scaleUsed: Float
)

internal data class SamplePoint(
    val offset: Int,
    val dx: Int,
    val dy: Int,
    val weight: Float,
    val centeredLuma: Float,
    val lumaRaw: Float,
    val r: Float,
    val g: Float,
    val b: Float
)

internal data class PreparedScaleVariant(
    val scale: Float,
    val coarseWidth: Int,
    val coarseHeight: Int,
    val coarseSamples: Array<SamplePoint>,
    val coarseSumW: Float,
    val coarseNormT: Float,
    val fineWidth: Int,
    val fineHeight: Int,
    val fineSamples: Array<SamplePoint>,
    val fineSumW: Float,
    val fineNormT: Float,
    val fullCropWidth: Int,
    val fullCropHeight: Int
)

class PreparedTemplate internal constructor(
    val spec: TemplateSpec,
    val anchorInCropX: Float,
    val anchorInCropY: Float,
    internal val variants: List<PreparedScaleVariant>
)

class VisualTemplateMatcher {

    fun prepareTemplate(spec: TemplateSpec, multiScale: Boolean): PreparedTemplate? {
        val cropped = cropBuffer(
            spec.buffer,
            spec.cropLeft,
            spec.cropTop,
            spec.cropRight,
            spec.cropBottom
        )
        if (cropped.width < 8 || cropped.height < 8) return null

        val cropWFraction = (spec.cropRight - spec.cropLeft).coerceAtLeast(0.05f)
        val cropHFraction = (spec.cropBottom - spec.cropTop).coerceAtLeast(0.05f)
        val anchorInCropX = ((spec.tapAnchorX - spec.cropLeft) / cropWFraction).coerceIn(0.05f, 0.95f)
        val anchorInCropY = ((spec.tapAnchorY - spec.cropTop) / cropHFraction).coerceIn(0.05f, 0.95f)

        val scales = if (multiScale) {
            listOf(0.75f, 0.90f, 1.0f, 1.15f, 1.35f)
        } else {
            listOf(1.0f)
        }

        val variants = scales.mapNotNull { scale ->
            buildScaleVariant(cropped, scale, spec.foregroundWeighted)
        }
        if (variants.isEmpty()) return null

        return PreparedTemplate(
            spec = spec,
            anchorInCropX = anchorInCropX,
            anchorInCropY = anchorInCropY,
            variants = variants
        )
    }

    fun findBestMatch(
        screen: PixelBuffer,
        templates: List<PreparedTemplate>,
        exclusionRects: List<ScreenRect> = emptyList()
    ): MatchResult? {
        if (screen.width < 64 || screen.height < 64 || templates.isEmpty()) return null

        val coarseScreen = downsample(screen, COARSE_SCALE)
        val fineScreen = downsample(screen, FINE_SCALE)

        val coarseLuma = extractLuma(coarseScreen)
        val fineLuma = extractLuma(fineScreen)

        var bestMatch: MatchResult? = null
        val sortedTemplates = templates.sortedBy { it.spec.priority }

        for (template in sortedTemplates) {
            val match = matchSingleTemplate(
                screenW = screen.width,
                screenH = screen.height,
                coarseScreen = coarseScreen,
                coarseLuma = coarseLuma,
                fineScreen = fineScreen,
                fineLuma = fineLuma,
                template = template,
                exclusionRects = exclusionRects
            )
            if (match != null) {
                if (bestMatch == null ||
                    match.confidence > bestMatch.confidence + 0.04f ||
                    (abs(match.confidence - bestMatch.confidence) <= 0.04f &&
                        template.spec.priority < (sortedTemplates.find { it.spec.id == bestMatch?.targetId }?.spec?.priority ?: 99))
                ) {
                    bestMatch = match
                }
            }
        }
        return bestMatch
    }

    private fun matchSingleTemplate(
        screenW: Int,
        screenH: Int,
        coarseScreen: PixelBuffer,
        coarseLuma: FloatArray,
        fineScreen: PixelBuffer,
        fineLuma: FloatArray,
        template: PreparedTemplate,
        exclusionRects: List<ScreenRect>
    ): MatchResult? {
        val threshold = template.spec.threshold
        val coarseCutoff = (threshold - 0.18f).coerceIn(0.45f, 0.80f)

        data class Candidate(
            val variant: PreparedScaleVariant,
            val coarseX: Int,
            val coarseY: Int,
            val coarseScore: Float
        )

        val topCandidates = ArrayList<Candidate>(6)

        for (variant in template.variants) {
            val maxX = coarseScreen.width - variant.coarseWidth
            val maxY = coarseScreen.height - variant.coarseHeight
            if (maxX <= 0 || maxY <= 0) continue

            var bestVariantScore = -1f
            var bestCx = 0
            var bestCy = 0

            val step = 2
            var cy = 0
            while (cy <= maxY) {
                var cx = 0
                while (cx <= maxX) {
                    val score = computeWeightedNcc(
                        luma = coarseLuma,
                        stride = coarseScreen.width,
                        originX = cx,
                        originY = cy,
                        samples = variant.coarseSamples,
                        sumW = variant.coarseSumW,
                        normT = variant.coarseNormT
                    )
                    if (score > bestVariantScore) {
                        bestVariantScore = score
                        bestCx = cx
                        bestCy = cy
                    }
                    cx += step
                }
                cy += step
            }

            if (bestVariantScore >= coarseCutoff) {
                topCandidates.add(Candidate(variant, bestCx, bestCy, bestVariantScore))
            }
        }

        if (topCandidates.isEmpty()) return null

        topCandidates.sortByDescending { it.coarseScore }
        val candidatesToRefine = topCandidates.take(3)

        var bestFineScore = -1f
        var bestResult: MatchResult? = null

        for (cand in candidatesToRefine) {
            val v = cand.variant
            val centerFineX = (cand.coarseX * (FINE_SCALE / COARSE_SCALE)).roundToInt()
            val centerFineY = (cand.coarseY * (FINE_SCALE / COARSE_SCALE)).roundToInt()
            val searchRadius = 6

            val minFx = (centerFineX - searchRadius).coerceAtLeast(0)
            val maxFx = (centerFineX + searchRadius).coerceAtMost(fineScreen.width - v.fineWidth)
            val minFy = (centerFineY - searchRadius).coerceAtLeast(0)
            val maxFy = (centerFineY + searchRadius).coerceAtMost(fineScreen.height - v.fineHeight)
            if (minFx > maxFx || minFy > maxFy) continue

            for (fy in minFy..maxFy) {
                for (fx in minFx..maxFx) {
                    val lumaNcc = computeWeightedNcc(
                        luma = fineLuma,
                        stride = fineScreen.width,
                        originX = fx,
                        originY = fy,
                        samples = v.fineSamples,
                        sumW = v.fineSumW,
                        normT = v.fineNormT
                    )
                    if (lumaNcc < threshold - 0.08f) continue

                    val colorScore = computeColorFidelity(
                        screen = fineScreen,
                        originX = fx,
                        originY = fy,
                        samples = v.fineSamples,
                        sumW = v.fineSumW
                    )

                    val combined = if (template.spec.foregroundWeighted) {
                        0.84f * lumaNcc + 0.16f * colorScore
                    } else {
                        0.72f * lumaNcc + 0.28f * colorScore
                    }

                    if (combined >= threshold && combined > bestFineScore) {
                        val fullLeft = ((fx / FINE_SCALE).roundToInt()).coerceIn(0, screenW - 1)
                        val fullTop = ((fy / FINE_SCALE).roundToInt()).coerceIn(0, screenH - 1)
                        val fullRight = (fullLeft + v.fullCropWidth).coerceAtMost(screenW)
                        val fullBottom = (fullTop + v.fullCropHeight).coerceAtMost(screenH)
                        val bbox = ScreenRect(fullLeft, fullTop, fullRight, fullBottom)

                        val tapX = (fullLeft + (fullRight - fullLeft) * template.anchorInCropX)
                            .roundToInt().coerceIn(0, screenW - 1)
                        val tapY = (fullTop + (fullBottom - fullTop) * template.anchorInCropY)
                            .roundToInt().coerceIn(0, screenH - 1)

                        val blocked = exclusionRects.any { rect ->
                            rect.overlaps(bbox) ||
                                (tapX in rect.left..rect.right && tapY in rect.top..rect.bottom)
                        }
                        if (!blocked) {
                            bestFineScore = combined
                            bestResult = MatchResult(
                                targetId = template.spec.id,
                                targetName = template.spec.name,
                                confidence = combined.coerceIn(0f, 1f),
                                tapX = tapX,
                                tapY = tapY,
                                boundingBox = bbox,
                                scaleUsed = v.scale
                            )
                        }
                    }
                }
            }
        }

        return bestResult
    }

    private fun computeWeightedNcc(
        luma: FloatArray,
        stride: Int,
        originX: Int,
        originY: Int,
        samples: Array<SamplePoint>,
        sumW: Float,
        normT: Float
    ): Float {
        if (normT <= 1e-4f || sumW <= 1e-4f) return 0f
        var sumWS = 0f
        var sumWSS = 0f
        var sumWST = 0f
        val baseOffset = originY * stride + originX

        for (i in samples.indices) {
            val sp = samples[i]
            val s = luma[baseOffset + sp.dy * stride + sp.dx]
            val w = sp.weight
            val ws = w * s
            sumWS += ws
            sumWSS += ws * s
            sumWST += ws * sp.centeredLuma
        }

        val varS = sumWSS - (sumWS * sumWS) / sumW
        if (varS <= 1e-3f) return 0f
        val denom = sqrt(varS * normT)
        if (denom <= 1e-4f) return 0f
        return (sumWST / denom).coerceIn(-1f, 1f)
    }

    private fun computeColorFidelity(
        screen: PixelBuffer,
        originX: Int,
        originY: Int,
        samples: Array<SamplePoint>,
        sumW: Float
    ): Float {
        if (sumW <= 1e-4f) return 0f
        var weightedError = 0f
        val stride = screen.width
        val baseOffset = originY * stride + originX
        for (i in samples.indices) {
            val sp = samples[i]
            val px = screen.argb[baseOffset + sp.dy * stride + sp.dx]
            val sr = ((px ushr 16) and 0xFF).toFloat()
            val sg = ((px ushr 8) and 0xFF).toFloat()
            val sb = (px and 0xFF).toFloat()

            val dr = abs(sr - sp.r)
            val dg = abs(sg - sp.g)
            val db = abs(sb - sp.b)
            val dist = (dr + dg + db) / (3f * 255f)
            weightedError += sp.weight * dist
        }
        val meanErr = (weightedError / sumW).coerceIn(0f, 1f)
        return (1f - meanErr * 1.35f).coerceIn(0f, 1f)
    }

    private fun buildScaleVariant(
        cropped: PixelBuffer,
        scale: Float,
        foregroundWeighted: Boolean
    ): PreparedScaleVariant? {
        val fullW = (cropped.width * scale).roundToInt().coerceAtLeast(8)
        val fullH = (cropped.height * scale).roundToInt().coerceAtLeast(8)

        val coarseW = (fullW * COARSE_SCALE).roundToInt().coerceAtLeast(6)
        val coarseH = (fullH * COARSE_SCALE).roundToInt().coerceAtLeast(6)
        val fineW = (fullW * FINE_SCALE).roundToInt().coerceAtLeast(10)
        val fineH = (fullH * FINE_SCALE).roundToInt().coerceAtLeast(10)

        val coarseBuf = resizeBuffer(cropped, coarseW, coarseH)
        val fineBuf = resizeBuffer(cropped, fineW, fineH)

        val coarseSampleStep = if (coarseW * coarseH > 320) 2 else 1
        val fineSampleStep = if (fineW * fineH > 900) 2 else 1

        val (coarseSamples, coarseSumW, coarseNormT) = buildSamples(coarseBuf, coarseSampleStep, foregroundWeighted)
        val (fineSamples, fineSumW, fineNormT) = buildSamples(fineBuf, fineSampleStep, foregroundWeighted)

        if (coarseNormT <= 1e-3f || fineNormT <= 1e-3f) return null

        return PreparedScaleVariant(
            scale = scale,
            coarseWidth = coarseW,
            coarseHeight = coarseH,
            coarseSamples = coarseSamples,
            coarseSumW = coarseSumW,
            coarseNormT = coarseNormT,
            fineWidth = fineW,
            fineHeight = fineH,
            fineSamples = fineSamples,
            fineSumW = fineSumW,
            fineNormT = fineNormT,
            fullCropWidth = fullW,
            fullCropHeight = fullH
        )
    }

    private fun buildSamples(
        buf: PixelBuffer,
        step: Int,
        foregroundWeighted: Boolean
    ): Triple<Array<SamplePoint>, Float, Float> {
        val lumas = extractLuma(buf)
        val list = ArrayList<SamplePoint>((buf.width / step + 1) * (buf.height / step + 1))

        var sumW = 0f
        var sumWL = 0f

        var y = 0
        while (y < buf.height) {
            var x = 0
            while (x < buf.width) {
                val idx = y * buf.width + x
                val px = buf.argb[idx]
                val r = ((px ushr 16) and 0xFF).toFloat()
                val g = ((px ushr 8) and 0xFF).toFloat()
                val b = (px and 0xFF).toFloat()
                val luma = lumas[idx]

                val weight = if (foregroundWeighted) {
                    val isBrightNeutral = luma > 165f && abs(r - b) < 35f
                    val edgeBoost = if (x > 0 && y > 0 &&
                        (abs(luma - lumas[idx - 1]) > 25f || abs(luma - lumas[idx - buf.width]) > 25f)
                    ) 1.5f else 0f
                    if (isBrightNeutral) 3.0f else (0.6f + edgeBoost)
                } else {
                    1.0f
                }

                sumW += weight
                sumWL += weight * luma
                list.add(SamplePoint(idx, x, y, weight, 0f, luma, r, g, b))
                x += step
            }
            y += step
        }

        val mean = if (sumW > 0f) sumWL / sumW else 0f
        var normT = 0f
        val finalized = Array(list.size) { i ->
            val sp = list[i]
            val centered = sp.lumaRaw - mean
            normT += sp.weight * centered * centered
            sp.copy(centeredLuma = centered)
        }
        return Triple(finalized, sumW, normT)
    }

    companion object {
        const val COARSE_SCALE = 0.25f
        const val FINE_SCALE = 0.50f

        fun cropBuffer(
            src: PixelBuffer,
            leftNorm: Float,
            topNorm: Float,
            rightNorm: Float,
            bottomNorm: Float
        ): PixelBuffer {
            val l = (leftNorm.coerceIn(0f, 0.9f) * src.width).roundToInt()
            val t = (topNorm.coerceIn(0f, 0.9f) * src.height).roundToInt()
            val r = (rightNorm.coerceIn(leftNorm + 0.05f, 1f) * src.width).roundToInt().coerceAtMost(src.width)
            val b = (bottomNorm.coerceIn(topNorm + 0.05f, 1f) * src.height).roundToInt().coerceAtMost(src.height)
            val w = max(1, r - l)
            val h = max(1, b - t)
            val out = IntArray(w * h)
            for (y in 0 until h) {
                System.arraycopy(src.argb, (t + y) * src.width + l, out, y * w, w)
            }
            return PixelBuffer(w, h, out)
        }

        fun downsample(src: PixelBuffer, scale: Float): PixelBuffer {
            val dstW = max(2, (src.width * scale).roundToInt())
            val dstH = max(2, (src.height * scale).roundToInt())
            return resizeBuffer(src, dstW, dstH)
        }

        fun resizeBuffer(src: PixelBuffer, dstW: Int, dstH: Int): PixelBuffer {
            val out = IntArray(dstW * dstH)
            val xRatio = src.width.toFloat() / dstW
            val yRatio = src.height.toFloat() / dstH

            for (y in 0 until dstH) {
                val srcY = min(src.height - 1, ((y + 0.5f) * yRatio).toInt())
                val rowOffset = srcY * src.width
                val outRowOffset = y * dstW
                for (x in 0 until dstW) {
                    val srcX = min(src.width - 1, ((x + 0.5f) * xRatio).toInt())
                    out[outRowOffset + x] = src.argb[rowOffset + srcX]
                }
            }
            return PixelBuffer(dstW, dstH, out)
        }

        private fun extractLuma(buf: PixelBuffer): FloatArray {
            val lumas = FloatArray(buf.argb.size)
            for (i in buf.argb.indices) {
                val px = buf.argb[i]
                val r = (px ushr 16) and 0xFF
                val g = (px ushr 8) and 0xFF
                val b = px and 0xFF
                lumas[i] = 0.299f * r + 0.587f * g + 0.114f * b
            }
            return lumas
        }
    }
}
