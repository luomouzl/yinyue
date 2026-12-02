package com.liuli.music.data

import androidx.annotation.DrawableRes
import com.liuli.music.R
import kotlin.math.abs

/** 风格推荐：每个风格配一张对应主题的封面图（res/drawable-nodpi/style_*.jpg） */
data class StyleDef(
    val id: String,
    val name: String,
    val slogan: String,
    val cat: String,
    @DrawableRes val cover: Int,
)

object Catalog {
    val styles = listOf(
        StyleDef("guofeng", "古风雅韵", "一曲琵琶 半城烟雨", "古风", R.drawable.style_guofeng),
        StyleDef("healing", "治愈时光", "温柔的歌 抱抱你", "治愈", R.drawable.style_healing),
        StyleDef("focus", "专注学习", "心无旁骛 沉浸心流", "学习", R.drawable.style_focus),
        StyleDef("night", "深夜心事", "晚风很温柔 适合想你", "伤感", R.drawable.style_night),
        StyleDef("sport", "燃脂运动", "BPM 拉满 跑起来", "运动", R.drawable.style_sport),
        StyleDef("electronic", "电子律动", "合成器与霓虹", "电子", R.drawable.style_electronic),
        StyleDef("folk", "民谣故事", "木吉他和远方", "民谣", R.drawable.style_folk),
        StyleDef("jazz", "慵懒爵士", "午后咖啡与萨克斯", "爵士", R.drawable.style_jazz),
        StyleDef("acg", "二次元", "番剧 OP / ED 精选", "ACG", R.drawable.style_acg),
        StyleDef("rap", "说唱态度", "押韵与 Flow", "说唱", R.drawable.style_rap),
        StyleDef("light", "轻音乐", "钢琴与雨声", "轻音乐", R.drawable.style_light),
        StyleDef("rock", "摇滚现场", "失真吉他 燃起来", "摇滚", R.drawable.style_rock),
    )

    fun style(id: String) = styles.firstOrNull { it.id == id }

    /** 歌单分类（网易云的分类标签） */
    val categoryGroups: List<Pair<String, List<String>>> = listOf(
        "语种" to listOf("华语", "欧美", "日语", "韩语", "粤语"),
        "风格" to listOf("流行", "摇滚", "民谣", "电子", "说唱", "轻音乐", "爵士", "古典", "R&B/Soul", "古风", "后摇", "金属", "乡村", "舞曲"),
        "场景" to listOf("清晨", "夜晚", "学习", "工作", "午休", "驾车", "运动", "旅行", "散步", "酒吧"),
        "情感" to listOf("怀旧", "清新", "浪漫", "伤感", "治愈", "放松", "孤独", "感动", "兴奋", "快乐", "安静", "思念"),
        "主题" to listOf("影视原声", "ACG", "游戏", "校园", "网络歌曲", "KTV", "经典", "翻唱", "吉他", "钢琴", "器乐", "00后", "90后", "80后"),
    )

    /** 首页“推荐歌单”的分类标签 */
    val homeCats = listOf("华语", "流行", "古风", "ACG", "民谣", "电子")

    /** 网易云几个官方榜单：热歌榜 / 飙升榜 / 新歌榜 */
    val hotToplists = listOf("3778678", "19723756", "3779629")

    /** 古风默认封面：封面加载失败或歌曲本身没封面时随机（按歌曲固定）取一张 */
    private val fallbackCovers = intArrayOf(
        R.drawable.cover_gf_1, R.drawable.cover_gf_2, R.drawable.cover_gf_3, R.drawable.cover_gf_4, R.drawable.cover_gf_5,
    )

    @DrawableRes
    fun fallbackCover(seed: String?): Int = fallbackCovers[abs((seed ?: "").hashCode() % fallbackCovers.size)]

    val banners = VisualAssets.allBanners
}
