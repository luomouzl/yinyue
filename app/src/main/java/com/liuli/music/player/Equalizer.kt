package com.liuli.music.player

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan
import kotlin.math.tanh

/** 10 段均衡器的中心频率 */
val EQ_FREQS = floatArrayOf(31f, 62f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f)
val EQ_LABELS = listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")

enum class EqCategory(val label: String, val subtitle: String) {
    ENHANCE("音质提升", "优化解析、频响平衡与设备听感"),
    STYLE("风格化音质", "按曲风与氛围打造个性听感色彩"),
}

data class EqPreset(
    val id: String,
    val name: String,
    val desc: String,
    val gains: List<Float>,
    val preamp: Float = 0f,
    val category: EqCategory = EqCategory.ENHANCE,
)

/**
 * 调音预设分为两大类（优先展示「音质提升」类）：
 * 1. 音质提升（ENHANCE）：基于 AutoEq Harman / 扩散场 / Hi-Fi 解析 / 声场拓宽与耳机外放补偿，克制还原、提升清晰度；
 * 2. 风格化音质（STYLE）：按曲风和情绪调校的个性听感曲线。
 */
object EqPresets {
    val list = listOf(
        // -------- 一、音质提升类（优先置顶） --------
        EqPreset("harman", "Harman 目标", "AutoEq 经典曲线：低频饱满、人声自然、高频顺滑", listOf(4.5f, 4f, 2.5f, 0.5f, -0.5f, 0f, 1f, 2f, 0.5f, -1.5f), -4f, EqCategory.ENHANCE),
        EqPreset("hifi", "Hi-Fi 解析", "提升高频空气感与细节密度，适合无损与高码率音源", listOf(1f, 0.5f, 0f, 0f, -0.5f, 0f, 1f, 2f, 2.5f, 2.5f), -2.5f, EqCategory.ENHANCE),
        EqPreset("df", "扩散场中性", "接近录音室监听的中性还原，三频均衡耐听", listOf(1f, 0.5f, 0f, 0f, 0f, 0f, 1.5f, 2.5f, 1f, 0f), -2.5f, EqCategory.ENHANCE),
        EqPreset("soundstage", "宽广声场", "微抬低频氛围与极高频泛音，让立体声场更开阔通透", listOf(2f, 1.5f, 0.5f, -0.5f, -1f, -0.5f, 1f, 2f, 2.5f, 3f), -3f, EqCategory.ENHANCE),
        EqPreset("vocal", "人声清澈", "把人声结像往前推，削弱浑浊的低中频", listOf(-2f, -1.5f, -1f, -0.5f, 1f, 2f, 3f, 2.5f, 1f, 0.5f), -3f, EqCategory.ENHANCE),
        EqPreset("tws", "真无线耳机补偿", "拉平常见蓝牙耳机偏重的低频，让三频更均衡通透", listOf(-3f, -2.5f, -1.5f, -0.5f, 0f, 0.5f, 1.5f, 2.5f, 2f, 1f), -2f, EqCategory.ENHANCE),
        EqPreset("speaker", "手机外放增强", "滤除外放发不出的超低频防破音，人声更清晰响亮", listOf(-6f, -4f, -1f, 1f, 1.5f, 2f, 2.5f, 2f, 1f, 0f), -1.5f, EqCategory.ENHANCE),
        EqPreset("night", "深夜等响补偿", "小音量听歌时补回人耳不易察觉的高低频细节", listOf(4f, 3f, 1.5f, 0f, -0.5f, 0f, 0f, 1f, 2f, 2.5f), -3.5f, EqCategory.ENHANCE),
        EqPreset("flat", "原声直出", "不做任何均衡处理，保持原始母带风味", List(10) { 0f }, 0f, EqCategory.ENHANCE),

        // -------- 二、风格化音质类 --------
        EqPreset("acg", "二次元", "女声更亮、合成器更有颗粒感，适合动漫 / 虚拟歌姬", listOf(2f, 1.5f, 0f, -1f, -0.5f, 1f, 2.5f, 3f, 2.5f, 1.5f), -3f, EqCategory.STYLE),
        EqPreset("guofeng", "古风国乐", "古筝、琵琶、笛箫的泛音更通透，温暖不刺耳", listOf(1f, 1.5f, 1f, 0.5f, 1f, 1.5f, 2f, 2.5f, 2.5f, 1.5f), -3f, EqCategory.STYLE),
        EqPreset("warm", "温暖低频", "厚实温暖氛围，适合 R&B、抒情慢歌", listOf(4.5f, 4f, 2.5f, 1f, 0f, -0.5f, -1f, -0.5f, 0f, 0.5f), -4f, EqCategory.STYLE),
        EqPreset("edm", "电子舞曲", "下潜更深、鼓点节奏更有冲击力", listOf(5f, 4.5f, 2f, 0f, -1.5f, -1f, 0f, 1.5f, 3f, 3f), -4.5f, EqCategory.STYLE),
        EqPreset("live", "摇滚现场", "失真吉他和鼓组更有临场力量感", listOf(3.5f, 2.5f, 1f, -1f, -1.5f, 0f, 1.5f, 2.5f, 3f, 2.5f), -3.5f, EqCategory.STYLE),
        EqPreset("acoustic", "原声 / 爵士", "突出木吉他、钢琴与萨克斯的木质感", listOf(2f, 2f, 1.5f, 1f, 0f, -0.5f, 0f, 1.5f, 2f, 2f), -2.5f, EqCategory.STYLE),
        EqPreset("hall", "古典厅堂", "宽松大气，保留交响动态层次", listOf(2.5f, 2f, 1f, 0f, 0f, 0f, -0.5f, 0f, 1.5f, 2f), -2.5f, EqCategory.STYLE),
        EqPreset("rap", "说唱低音", "808 更有弹性，人声咬字更利落", listOf(5f, 4.5f, 2.5f, 0.5f, -0.5f, 0f, 1.5f, 1f, 1f, 1.5f), -4.5f, EqCategory.STYLE),
        EqPreset("podcast", "播客 / 有声书", "人声居中聚焦，去掉背景低频轰隆声", listOf(-4f, -3f, -1f, 0f, 1.5f, 2.5f, 2.5f, 1.5f, 0f, -1f), -2.5f, EqCategory.STYLE),
    )

    val enhanceList: List<EqPreset> = list.filter { it.category == EqCategory.ENHANCE }
    val styleList: List<EqPreset> = list.filter { it.category == EqCategory.STYLE }

    fun byId(id: String) = list.firstOrNull { it.id == id }
}

internal data class AudioLevels(
    val rms: Float = 0f,
    val low: Float = 0f,
    val mid: Float = 0f,
    val high: Float = 0f,
)

/**
 * 自己实现的 10 段参量均衡器（双二阶 IIR 滤波，RBJ Audio EQ Cookbook 公式）。
 * 直接插在 ExoPlayer 的音频管线里，所有机型效果一致，不依赖系统 Equalizer。
 * 首段用低架、末段用高架，中间 8 段用峰值滤波；输出端带软限幅防止破音。
 */
class EqAudioProcessor : BaseAudioProcessor() {
    private class Config(val enabled: Boolean, val gains: FloatArray, val preampDb: Float)

    @Volatile private var config = Config(false, FloatArray(10), 0f)
    private var appliedConfig: Config? = null
    @Volatile internal var levels = AudioLevels()
        private set

    private val coef = DoubleArray(10 * 5)
    private val active = BooleanArray(10)
    private var state = DoubleArray(0)
    private var channels = 2
    private var preampLin = 1.0
    private var useEq = false

    private var frameStride = 4
    private var nextSampleFrame = 0
    private var windowSize = 375
    private var sampleCount = 0
    private var lowAlpha = 0f
    private var midAlpha = 0f
    private var lowPass = 0f
    private var midPass = 0f
    private var previousSample = 0f
    private var rmsPower = 0f
    private var lowPower = 0f
    private var midPower = 0f
    private var highPower = 0f

    fun update(enabled: Boolean, gains: List<Float>, preamp: Float) {
        config = Config(enabled, FloatArray(10) { gains.getOrElse(it) { 0f } }, preamp)
    }

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat =
        if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT) inputAudioFormat else AudioFormat.NOT_SET

    private fun recompute(newConfig: Config) {
        appliedConfig = newConfig
        val fs = inputAudioFormat.sampleRate.toDouble().takeIf { it > 0 } ?: 44100.0
        val g = newConfig.gains
        useEq = newConfig.enabled && (newConfig.preampDb != 0f || g.any { abs(it) > 0.05f })
        preampLin = 10.0.pow(newConfig.preampDb / 20.0)
        state.fill(0.0)
        for (b in 0 until 10) {
            val gain = g[b].toDouble()
            var f = EQ_FREQS[b].toDouble()
            if (abs(gain) < 0.05 || f >= fs / 2.2) {
                active[b] = false
                continue
            }
            active[b] = true
            if (b == 0) f = 40.0
            if (b == 9) f = 12000.0.coerceAtMost(fs / 2.5)
            val a = 10.0.pow(gain / 40.0)
            val w0 = 2 * PI * f / fs
            val cw = cos(w0)
            val sw = sin(w0)
            val b0: Double; val b1: Double; val b2: Double; val a0: Double; val a1: Double; val a2: Double
            when (b) {
                0 -> { // 低架
                    val alpha = sw / 2 * sqrt(2.0)
                    val sa = 2 * sqrt(a) * alpha
                    b0 = a * ((a + 1) - (a - 1) * cw + sa)
                    b1 = 2 * a * ((a - 1) - (a + 1) * cw)
                    b2 = a * ((a + 1) - (a - 1) * cw - sa)
                    a0 = (a + 1) + (a - 1) * cw + sa
                    a1 = -2 * ((a - 1) + (a + 1) * cw)
                    a2 = (a + 1) + (a - 1) * cw - sa
                }
                9 -> { // 高架
                    val alpha = sw / 2 * sqrt(2.0)
                    val sa = 2 * sqrt(a) * alpha
                    b0 = a * ((a + 1) + (a - 1) * cw + sa)
                    b1 = -2 * a * ((a - 1) + (a + 1) * cw)
                    b2 = a * ((a + 1) + (a - 1) * cw - sa)
                    a0 = (a + 1) - (a - 1) * cw + sa
                    a1 = 2 * ((a - 1) - (a + 1) * cw)
                    a2 = (a + 1) - (a - 1) * cw - sa
                }
                else -> { // 峰值
                    val q = 1.2
                    val alpha = sw / (2 * q)
                    b0 = 1 + alpha * a
                    b1 = -2 * cw
                    b2 = 1 - alpha * a
                    a0 = 1 + alpha / a
                    a1 = -2 * cw
                    a2 = 1 - alpha / a
                }
            }
            val o = b * 5
            coef[o] = b0 / a0
            coef[o + 1] = b1 / a0
            coef[o + 2] = b2 / a0
            coef[o + 3] = a1 / a0
            coef[o + 4] = a2 / a0
        }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size == 0) return
        val currentConfig = config
        if (appliedConfig !== currentConfig) recompute(currentConfig)
        val out = replaceOutputBuffer(size)
        if (!useEq) {
            out.put(inputBuffer)
            out.flip()
            measureLevels(out)
            return
        }
        inputBuffer.order(ByteOrder.nativeOrder())
        val ch = channels
        var c = 0
        val pre = preampLin
        while (inputBuffer.remaining() >= 2) {
            var x = inputBuffer.short / 32768.0 * pre
            for (b in 0 until 10) {
                if (!active[b]) continue
                val o = b * 5
                val s = (b * ch + c) * 4
                val y = coef[o] * x + coef[o + 1] * state[s] + coef[o + 2] * state[s + 1] -
                    coef[o + 3] * state[s + 2] - coef[o + 4] * state[s + 3]
                state[s + 1] = state[s]
                state[s] = x
                state[s + 3] = state[s + 2]
                state[s + 2] = y
                x = y
            }
            // 软限幅：0.9 以内保持线性，超出部分平滑压缩
            val ax = abs(x)
            if (ax > 0.9) x = (if (x > 0) 1 else -1) * (0.9 + 0.1 * tanh((ax - 0.9) / 0.1))
            out.putShort((x * 32767.0).toInt().coerceIn(-32768, 32767).toShort())
            c++
            if (c == ch) c = 0
        }
        if (inputBuffer.hasRemaining()) inputBuffer.position(inputBuffer.limit())
        out.flip()
        measureLevels(out)
    }

    /** 抽取约 12 kHz 的 PCM 帧，用两个一阶低通估算三段能量。 */
    private fun measureLevels(pcm: ByteBuffer) {
        val frameBytes = channels * 2
        val frames = pcm.remaining() / frameBytes
        var frame = nextSampleFrame
        while (frame < frames) {
            var sum = 0f
            var power = 0f
            val offset = frame * frameBytes
            for (channel in 0 until channels) {
                val sample = pcm.getShort(offset + channel * 2) / 32768f
                sum += sample
                power += sample * sample
            }
            val mono = sum / channels
            val input = mono + previousSample
            lowPass += lowAlpha * (input - 2f * lowPass)
            midPass += midAlpha * (input - 2f * midPass)
            previousSample = mono
            val mid = midPass - lowPass
            val high = mono - midPass
            rmsPower += power / channels
            lowPower += lowPass * lowPass
            midPower += mid * mid
            highPower += high * high
            if (++sampleCount >= windowSize) publishLevels()
            frame += frameStride
        }
        nextSampleFrame = frame - frames
    }

    private fun publishLevels() {
        val last = levels
        levels = AudioLevels(
            smoothLevel(last.rms, rmsPower),
            smoothLevel(last.low, lowPower),
            smoothLevel(last.mid, midPower),
            smoothLevel(last.high, highPower),
        )
        resetPowers()
    }

    private fun smoothLevel(previous: Float, power: Float): Float {
        val rms = sqrt(power / sampleCount)
        return previous + (rms - previous) * if (rms > previous) 0.60f else 0.28f
    }

    private fun resetPowers() {
        sampleCount = 0
        rmsPower = 0f
        lowPower = 0f
        midPower = 0f
        highPower = 0f
    }

    override fun onFlush() {
        channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        val stateSize = 10 * channels * 4
        if (state.size != stateSize) state = DoubleArray(stateSize)
        appliedConfig = null

        val sampleRate = inputAudioFormat.sampleRate.takeIf { it > 0 } ?: 44100
        frameStride = (sampleRate / 12_000f).let { (it + 0.5f).toInt().coerceAtLeast(1) }
        val meterRate = sampleRate.toDouble() / frameStride
        windowSize = (meterRate / 32).toInt().coerceAtLeast(1)
        fun coefficient(cutoff: Double): Float {
            val warped = tan(PI * cutoff.coerceAtMost(meterRate * 0.45) / meterRate)
            return (warped / (1.0 + warped)).toFloat()
        }
        lowAlpha = coefficient(250.0)
        midAlpha = coefficient(2200.0)
        lowPass = 0f
        midPass = 0f
        previousSample = 0f
        nextSampleFrame = 0
        resetPowers()
        levels = AudioLevels()
    }

    override fun onReset() {
        state = DoubleArray(0)
    }
}
