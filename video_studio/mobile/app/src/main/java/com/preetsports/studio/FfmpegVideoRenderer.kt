package com.preetsports.studio

import android.content.Context
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.ReturnCode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class SlideFrame(val image: File, val seconds: Double = 8.0)

class FfmpegVideoRenderer(private val context: Context) {
    /**
     * Builds a 16:9 MP4 from rendered PNG slides and a narration WAV.
     * The optional music bed is mixed quietly beneath the narration.
     */
    suspend fun render(
        slides: List<SlideFrame>,
        narrationWav: File,
        outputMp4: File,
        backgroundMusic: File? = null,
        onProgress: (String) -> Unit = {}
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            require(slides.isNotEmpty()) { "No rendered slides were supplied." }
            require(slides.all { it.image.isFile }) { "One or more slide PNG files are missing." }
            require(narrationWav.isFile) { "Narration WAV is missing." }
            require(slides.all { it.seconds > 0.0 }) { "Slide duration must be positive." }

            val workDir = File(context.cacheDir, "preet-video").apply { mkdirs() }
            val concat = File(workDir, "slides.txt")
            concat.writeText(buildString {
                slides.forEach { slide ->
                    appendLine("file '${escapeConcatPath(slide.image.absolutePath)}'")
                    appendLine("duration ${slide.seconds}")
                }
                // concat demuxer needs the final image repeated for its duration to be honored.
                appendLine("file '${escapeConcatPath(slides.last().image.absolutePath)}'")
            })

            outputMp4.parentFile?.mkdirs()
            val args = mutableListOf(
                "-y", "-f", "concat", "-safe", "0", "-i", quote(concat.absolutePath),
                "-i", quote(narrationWav.absolutePath)
            )
            if (backgroundMusic?.isFile == true) {
                args += listOf("-stream_loop", "-1", "-i", quote(backgroundMusic.absolutePath))
            }
            val filter = if (backgroundMusic?.isFile == true) {
                "-filter_complex \"[1:a]aresample=48000[voice];[2:a]volume=0.12,aresample=48000[music];[voice][music]amix=inputs=2:duration=first:dropout_transition=2[a]\" -map 0:v -map \"[a]\""
            } else {
                "-map 0:v -map 1:a"
            }
            val command = (args.joinToString(" ") +
                " $filter -vf fps=30,scale=1920:1080:force_original_aspect_ratio=decrease,pad=1920:1080:(ow-iw)/2:(oh-ih)/2,format=yuv420p" +
                " -r 30 -c:v h264_mediacodec -b:v 8M -c:a aac -b:a 192k -shortest -movflags +faststart " +
                quote(outputMp4.absolutePath))
            onProgress("Rendering MP4 on this Android device…")
            var session = FFmpegKit.execute(command)
            if (!ReturnCode.isSuccess(session.returnCode)) {
                // Some devices do not expose the MediaCodec encoder through FFmpeg.
                // Fall back to the broadly available MPEG-4 Part 2 encoder.
                val fallback = command.replace("-c:v h264_mediacodec -b:v 8M", "-c:v mpeg4 -q:v 3")
                session = FFmpegKit.execute(fallback)
            }
            if (!ReturnCode.isSuccess(session.returnCode)) {
                error("FFmpeg failed: ${session.failStackTrace ?: session.allLogsAsString}")
            }
            require(outputMp4.isFile && outputMp4.length() > 0L) { "FFmpeg completed without an output file." }
            outputMp4
        }
    }

    private fun quote(path: String): String = "\"" + path.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
    private fun escapeConcatPath(path: String): String = path.replace("'", "'\\''")
}
