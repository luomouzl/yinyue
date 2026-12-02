package com.liuli.music.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.navigation.NavHostController
import com.liuli.music.AppGraph
import com.liuli.music.data.Song

/** 跟随主题变化的全局浮层提示消息 */
data class ToastMessage(val id: Long, val text: String)

/** 全局弹层请求 */
sealed interface SheetReq {
    data class SongMenu(val song: Song, val playlistId: String? = null) : SheetReq
    data class AddToPlaylist(val songs: List<Song>) : SheetReq
    data class Download(val songs: List<Song>) : SheetReq
    data object Speed : SheetReq
    data object Volume : SheetReq
    data object Sleep : SheetReq
    data object Equalizer : SheetReq
    data object PlayerStyle : SheetReq
    data object Queue : SheetReq
    data object Lyrics : SheetReq
    data object Quality : SheetReq
    data object Accounts : SheetReq
    data object UiSwitcher : SheetReq
    data object VisualSwitcher : SheetReq
}

class UiState(val nav: NavHostController) {
    var sheet by mutableStateOf<SheetReq?>(null)
    var showPlayer by mutableStateOf(false)
    private var toastSeq = 0L
    var toastMessage by mutableStateOf<ToastMessage?>(null)
        private set

    fun open(req: SheetReq) {
        sheet = req
    }

    fun close() {
        sheet = null
    }

    /** 下载入口：设置了“每次询问音质”就弹选择，否则直接用默认音质 */
    fun download(songs: List<Song>) {
        if (songs.isEmpty()) return
        val s = AppGraph.settings.value
        if (s.askQualityOnDownload) open(SheetReq.Download(songs)) else {
            val n = AppGraph.downloads.enqueue(songs, s.downloadQuality)
            toast(if (n == 0) "已经下载过啦" else "已加入下载：$n 首（${s.downloadQuality.label}）")
        }
    }

    fun toast(msg: String) {
        if (msg.isBlank()) return
        toastMessage = ToastMessage(++toastSeq, msg)
    }

    fun clearToast(id: Long) {
        if (toastMessage?.id == id) toastMessage = null
    }

    fun navigate(route: String) {
        showPlayer = false
        nav.navigate(route) { launchSingleTop = true }
    }
}

val LocalUi = staticCompositionLocalOf<UiState> { error("UiState not provided") }

object Routes {
    const val HOME = "home"
    const val CATEGORY = "category"
    const val MINE = "mine"
    const val SEARCH = "search"
    const val SETTINGS = "settings"
    const val IMPORT = "import"
    const val DOWNLOADS = "downloads"
    const val APPEARANCE = "appearance"

    /** kind: user / netease / daily / style / downloads / recent */
    fun playlist(kind: String, id: String) = "playlist/$kind/${android.net.Uri.encode(id)}"
    fun catList(cat: String) = "catlist/${android.net.Uri.encode(cat)}"
    fun importRoute(link: String = "") ="import?link=${android.net.Uri.encode(link)}"
}
