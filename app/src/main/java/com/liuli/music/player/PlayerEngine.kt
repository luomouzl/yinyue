package com.liuli.music.player

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.util.Base64
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy.LoadErrorInfo
import com.liuli.music.data.AppJson
import com.liuli.music.data.Catalog
import com.liuli.music.data.LibraryRepo
import com.liuli.music.data.Quality
import com.liuli.music.data.Song
import com.liuli.music.data.UA_PC
import com.liuli.music.data.sizedCover
import com.liuli.music.data.source.SourceManager
import kotlinx.coroutines.runBlocking
import java.io.IOException

internal class NoPlayableUrlException(song: Song) : IOException("《${song.title}》暂无可用音源")

internal fun Throwable.isNoPlayableUrl(): Boolean =
    generateSequence(this) { it.cause }.any { it is NoPlayableUrlException }

/** 在线歌曲用自定义 URI 描述，真正的播放地址在开始缓冲时才解析（地址会过期，提前解析没意义） */
object SongUri {
    const val SCHEME = "lmusic"

    fun build(song: Song, quality: Quality): Uri {
        val json = AppJson.encodeToString(Song.serializer(), song)
        val d = Base64.encodeToString(json.toByteArray(), Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        return Uri.Builder().scheme(SCHEME).authority("song").appendQueryParameter("q", quality.name)
            .appendQueryParameter("d", d).build()
    }

    fun parse(uri: Uri): Pair<Song, Quality>? = runCatching {
        val d = uri.getQueryParameter("d") ?: return null
        val json = String(Base64.decode(d, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING))
        val q = uri.getQueryParameter("q")?.let { Quality.valueOf(it) } ?: Quality.HIRES
        AppJson.decodeFromString(Song.serializer(), json) to q
    }.getOrNull()
}

/** 整个 App 唯一的 ExoPlayer。PlaybackService（通知栏 / 锁屏 / 耳机按键）和 UI 共用它 */
class PlayerEngine(
    private val context: Context,
    private val sources: SourceManager,
    private val library: LibraryRepo,
    val audioCache: AudioCache,
) {
    val eq = EqAudioProcessor()
    internal val audioLevels: AudioLevels get() = eq.levels

    private val httpFactory = DefaultHttpDataSource.Factory()
        .setUserAgent(UA_PC)
        .setAllowCrossProtocolRedirects(true)
        .setConnectTimeoutMs(10_000)
        .setReadTimeoutMs(15_000)

    private val resolver = ResolvingDataSource.Resolver { spec: DataSpec ->
        if (spec.uri.scheme != SongUri.SCHEME) return@Resolver spec
        val (song, quality) = SongUri.parse(spec.uri) ?: throw IOException("歌曲信息损坏")
        // 运行在加载线程上，可以阻塞
        val r = runBlocking { sources.resolve(song, quality) }
            ?: throw NoPlayableUrlException(song)
        val headers = if (r.from == com.liuli.music.data.Source.BILIBILI &&
            spec.position == 0L && spec.length == C.LENGTH_UNSET.toLong()
        ) {
            r.headers + ("Range" to "bytes=0-")
        } else {
            r.headers
        }
        if (headers.isEmpty()) {
            spec.withUri(Uri.parse(r.url))
        } else {
            spec.buildUpon().setUri(Uri.parse(r.url)).setHttpRequestHeaders(headers).build()
        }
    }

    private val cacheFactory = CacheDataSource.Factory()
        .setCache(audioCache.cache)
        .setUpstreamDataSourceFactory(ResolvingDataSource.Factory(httpFactory, resolver))
        .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)

    private val routing = RoutingDataSourceFactory(cacheFactory, DefaultDataSource.Factory(context, httpFactory))

    private val renderers = object : DefaultRenderersFactory(context) {
        override fun buildAudioSink(
            context: Context,
            enableFloatOutput: Boolean,
            enableAudioTrackPlaybackParams: Boolean,
        ): AudioSink = DefaultAudioSink.Builder(context)
            .setAudioProcessors(arrayOf(eq))
            .setEnableFloatOutput(false)
            .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
            .build()
    }

    val player: ExoPlayer = ExoPlayer.Builder(context, renderers)
        .setMediaSourceFactory(
            DefaultMediaSourceFactory(routing).setLoadErrorHandlingPolicy(object : DefaultLoadErrorHandlingPolicy() {
                override fun getRetryDelayMsFor(loadErrorInfo: LoadErrorInfo): Long =
                    if (loadErrorInfo.exception.isNoPlayableUrl()) C.TIME_UNSET
                    else super.getRetryDelayMsFor(loadErrorInfo)
            }),
        )
        .setAudioAttributes(
            AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),
            /* handleAudioFocus = */ true,
        )
        .setHandleAudioBecomingNoisy(true)
        .setWakeMode(C.WAKE_MODE_NETWORK)
        .build()

    fun mediaItem(song: Song, quality: Quality): MediaItem {
        val local = library.download(song.key)
        val uri = local?.uri?.let(Uri::parse) ?: SongUri.build(song, quality)
        val art = sizedCover(song.coverUrl, 500)?.let(Uri::parse)
            ?: Uri.parse("${ContentResolver.SCHEME_ANDROID_RESOURCE}://${context.packageName}/${Catalog.fallbackCover(song.key)}")
        val extras = Bundle().apply { putString("song", AppJson.encodeToString(Song.serializer(), song)) }
        val meta = MediaMetadata.Builder()
            .setTitle(song.title)
            .setArtist(song.artist)
            .setAlbumTitle(song.album)
            .setArtworkUri(art)
            .setExtras(extras)
            .build()
        return MediaItem.Builder()
            .setMediaId(song.key)
            .setUri(uri)
            .setCustomCacheKey(if (local == null) "${song.key}|${quality.name}" else null)
            .setMediaMetadata(meta)
            .build()
    }

    /** 预缓存下一首的开头 1.5MB，切歌时几乎秒开 */
    fun prefetch(item: MediaItem) {
        val uri = item.localConfiguration?.uri ?: return
        if (uri.scheme != SongUri.SCHEME) return
        val spec = DataSpec.Builder().setUri(uri).setKey(item.localConfiguration?.customCacheKey)
            .setLength(1_500_000).build()
        runCatching { CacheWriter(cacheFactory.createDataSource(), spec, null, null).cache() }
    }
}

fun MediaItem.song(): Song? =
    mediaMetadata.extras?.getString("song")?.let { runCatching { AppJson.decodeFromString(Song.serializer(), it) }.getOrNull() }
