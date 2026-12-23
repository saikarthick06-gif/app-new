package com.jarvis.app

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import java.nio.FloatBuffer

/** On-device "Hey Jarvis" detector using the openWakeWord models. */
class WakeWord(context: Context) {
    private val env = OrtEnvironment.getEnvironment()
    private fun load(c: Context, name: String) =
        env.createSession(c.assets.open(name).use { it.readBytes() })

    private val mel = load(context, "melspectrogram.onnx")
    private val emb = load(context, "embedding_model.onnx")
    private val cls = load(context, "hey_jarvis_v0.1.onnx")

    @Volatile private var running = false
    private var thread: Thread? = null

    private fun run(s: OrtSession, data: FloatArray, vararg shape: Long): FloatArray =
        OnnxTensor.createTensor(env, FloatBuffer.wrap(data), shape).use { input ->
            s.run(mapOf(s.inputNames.first() to input)).use { result ->
                val buffer = (result[0] as OnnxTensor).floatBuffer
                FloatArray(buffer.remaining()).also { buffer.get(it) }
            }
        }

    @SuppressLint("MissingPermission")
    fun start(onDetected: () -> Unit, onError: (String) -> Unit) {
        if (running) return
        running = true
        thread = Thread {
            var recorder: AudioRecord? = null
            var detected = false
            try {
                val min = AudioRecord.getMinBufferSize(
                    16000, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
                recorder = AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION, 16000,
                    AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
                    maxOf(min, 12800))
                recorder.startRecording()

                val chunk = ShortArray(1280)
                val audio = FloatArray(1760) // 480 samples of overlap + 1280 new
                val mels = ArrayDeque<FloatArray>()
                repeat(76) { mels.addLast(FloatArray(32) { 1f }) }
                val embeddings = ArrayDeque<FloatArray>()

                while (running && !detected) {
                    var read = 0
                    while (running && read < chunk.size) {
                        val n = recorder.read(chunk, read, chunk.size - read)
                        check(n >= 0) { "Microphone read failed ($n)" }
                        read += n
                    }
                    if (!running) break

                    audio.copyInto(audio, 0, 1280, 1760)
                    for (i in chunk.indices) audio[480 + i] = chunk[i].toFloat()

                    val spec = run(mel, audio, 1, 1760)
                    for (f in 0 until spec.size / 32) {
                        mels.addLast(FloatArray(32) { spec[f * 32 + it] / 10f + 2f })
                        mels.removeFirst()
                    }
                    val window = FloatArray(76 * 32)
                    mels.forEachIndexed { i, row -> row.copyInto(window, i * 32) }
                    embeddings.addLast(run(emb, window, 1, 76, 32, 1))
                    if (embeddings.size > 16) embeddings.removeFirst()

                    if (embeddings.size == 16) {
                        val features = FloatArray(16 * 96)
                        embeddings.forEachIndexed { i, row -> row.copyInto(features, i * 96) }
                        detected = run(cls, features, 1, 16, 96)[0] > 0.6f
                    }
                }
            } catch (e: Exception) {
                if (running) onError(e.message ?: "Microphone error")
            } finally {
                recorder?.release()
            }
            if (detected && running) onDetected()
        }.also { it.start() }
    }

    fun stop() {
        running = false
        thread?.join(1000)
        thread = null
    }
}
