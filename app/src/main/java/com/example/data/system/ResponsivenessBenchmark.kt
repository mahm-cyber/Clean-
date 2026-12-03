package com.example.data.system

import android.view.Choreographer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.math.roundToInt

/**
 * Runs a real UI frame-timing responsiveness check using Android's Choreographer
 * to measure actual FPS, p95 frame duration, and janky frame percentage (> 18ms).
 */
class ResponsivenessBenchmark {

    suspend fun runFrameBenchmark(durationMs: Long = 2200L): BenchmarkResult =
        withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { continuation ->
                val choreographer = Choreographer.getInstance()
                val frameDeltasMs = mutableListOf<Float>()
                var startNanos = -1L
                var lastNanos = -1L
                var finished = false

                val callback = object : Choreographer.FrameCallback {
                    override fun doFrame(frameTimeNanos: Long) {
                        if (finished) return
                        if (startNanos < 0L) {
                            startNanos = frameTimeNanos
                            lastNanos = frameTimeNanos
                            choreographer.postFrameCallback(this)
                            return
                        }

                        val deltaMs = (frameTimeNanos - lastNanos) / 1_000_000f
                        lastNanos = frameTimeNanos
                        if (deltaMs in 2f..250f) {
                            frameDeltasMs.add(deltaMs)
                        }

                        val elapsedMs = (frameTimeNanos - startNanos) / 1_000_000L
                        if (elapsedMs >= durationMs || frameDeltasMs.size >= 240) {
                            finished = true
                            val result = computeResult(frameDeltasMs)
                            if (continuation.isActive) {
                                continuation.resume(result)
                            }
                        } else {
                            choreographer.postFrameCallback(this)
                        }
                    }
                }

                continuation.invokeOnCancellation {
                    finished = true
                    choreographer.removeFrameCallback(callback)
                }
                choreographer.postFrameCallback(callback)
            }
        }

    private fun computeResult(deltas: List<Float>): BenchmarkResult {
        if (deltas.isEmpty()) {
            return BenchmarkResult(
                avgFps = 60f,
                jankyFramePercent = 0f,
                p95FrameMs = 16.6f,
                sampledFrames = 0,
                score = 88
            )
        }

        val avgMs = deltas.average().toFloat().coerceAtLeast(1f)
        val avgFps = (1000f / avgMs).coerceIn(15f, 120f)
        val jankyCount = deltas.count { it > 18.5f }
        val jankyPct = (jankyCount * 100f) / deltas.size
        val sorted = deltas.sorted()
        val p95Idx = ((sorted.size - 1) * 0.95f).roundToInt().coerceIn(0, sorted.lastIndex)
        val p95Ms = sorted[p95Idx]

        // Score weights smoothness (low jank) and steady frame rate (>= 55fps ideal)
        val fpsPoints = ((avgFps / 60f).coerceAtMost(1f) * 55f)
        val smoothnessPoints = ((100f - (jankyPct * 2.5f)).coerceIn(0f, 100f) * 0.45f)
        val totalScore = (fpsPoints + smoothnessPoints).roundToInt().coerceIn(20, 100)

        return BenchmarkResult(
            avgFps = (avgFps * 10f).roundToInt() / 10f,
            jankyFramePercent = (jankyPct * 10f).roundToInt() / 10f,
            p95FrameMs = (p95Ms * 10f).roundToInt() / 10f,
            sampledFrames = deltas.size,
            score = totalScore
        )
    }
}
