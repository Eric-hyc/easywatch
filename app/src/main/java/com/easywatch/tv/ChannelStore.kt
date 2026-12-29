package com.easywatch.tv

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * 频道仓库:
 * 1. 启动时先读取 App 内置的 channels.json(assets),保证没有网络也能用;
 * 2. 同时在后台尝试从 GitHub 仓库拉取最新 channels.json,直播源失效时
 *    只需更新仓库里的清单,无需重新安装 App。
 */
object ChannelStore {

    /** 远程清单地址:多个备用通道,依次尝试(国内 jsDelivr 主域名不稳定,多备几路) */
    private val REMOTE_URLS = arrayOf(
        "https://cdn.jsdelivr.net/gh/Eric-hyc/easywatch@main/channels.json",
        "https://testingcf.jsdelivr.net/gh/Eric-hyc/easywatch@main/channels.json",
        "https://gcore.jsdelivr.net/gh/Eric-hyc/easywatch@main/channels.json",
        "https://ghproxy.net/https://raw.githubusercontent.com/Eric-hyc/easywatch/main/channels.json",
        "https://gh-proxy.com/https://raw.githubusercontent.com/Eric-hyc/easywatch/main/channels.json",
        "https://raw.githubusercontent.com/Eric-hyc/easywatch/main/channels.json"
    )

    /** 读取内置清单 */
    fun loadBundled(context: Context): List<ChannelGroup> =
        context.assets.open("channels.json").bufferedReader().use { parseJson(it.readText()) }

    /** 联网拉取最新清单;全部失败返回 null */
    fun loadRemote(): List<ChannelGroup>? {
        for (url in REMOTE_URLS) {
            try {
                val conn = URL(url).openConnection() as HttpURLConnection
                conn.connectTimeout = 8000
                conn.readTimeout = 12000
                conn.instanceFollowRedirects = true
                if (conn.responseCode == 200) {
                    val text = conn.inputStream.bufferedReader().use { it.readText() }
                    val groups = parseJson(text)
                    if (groups.isNotEmpty()) return groups
                }
                conn.disconnect()
            } catch (_: Exception) {
                // 换下一个地址
            }
        }
        return null
    }

    private fun parseJson(text: String): List<ChannelGroup> {
        val root = JSONObject(text)
        val groupArr = root.getJSONArray("groups")
        val groups = ArrayList<ChannelGroup>()
        for (i in 0 until groupArr.length()) {
            val g = groupArr.getJSONObject(i)
            val chans = g.getJSONArray("channels")
            val list = ArrayList<Channel>()
            for (j in 0 until chans.length()) {
                val c = chans.getJSONObject(j)
                val urlArr = c.getJSONArray("urls")
                val urls = ArrayList<String>()
                for (k in 0 until urlArr.length()) {
                    val u = urlArr.getString(k).trim()
                    if (u.isNotEmpty()) urls.add(u)
                }
                if (urls.isNotEmpty()) {
                    val api = if (c.has("api")) c.optString("api").takeIf { it.isNotEmpty() } else null
                    list.add(Channel(c.getString("name").trim(), urls, api))
                }
            }
            if (list.isNotEmpty()) groups.add(ChannelGroup(g.getString("name").trim(), list))
        }
        return groups
    }
}
