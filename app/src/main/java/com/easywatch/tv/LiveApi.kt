package com.easywatch.tv

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * 实时地址解析:向重庆电信门户 API 请求当下有效的播放地址。
 * 令牌实时生成,不会过期;解析失败返回 null,播放器自动走静态清单。
 * 接口来源:公开的 fanmingming 直播源播放器使用的公开演示接口。
 */
object LiveApi {

    private const val HOST = "http://portal.centre.bo.cbnbn.cn/others/common/playUrlNoAuth"
    private const val APP_ID = "kdds-chongqingdemo"
    private const val SECRET = "aIErXY1rYjSpjQs7pq2Gp5P8k2W7P^Y"

    /** 解析频道播放地址;失败返回 null(应在后台线程调用) */
    fun resolve(playId: String): String? {
        return try {
            val ts = System.currentTimeMillis().toString()
            val signInput = SECRET + "@appId" + APP_ID + "cityId5A" + "playId" + playId +
                "relativeId" + playId + "timestamps" + ts + "type1"
            val sign = MessageDigest.getInstance("MD5").digest(signInput.toByteArray())
                .joinToString("") { "%02x".format(it) }
            val conn = URL("$HOST?cityId=5A&playId=$playId&relativeId=$playId&type=1")
                .openConnection() as HttpURLConnection
            conn.connectTimeout = 6000
            conn.readTimeout = 8000
            conn.requestMethod = "GET"
            conn.setRequestProperty("appId", APP_ID)
            conn.setRequestProperty("sign", sign)
            conn.setRequestProperty("timestamps", ts)
            if (conn.responseCode != 200) return null
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            val protocol = JSONObject(text)
                .getJSONObject("data").getJSONObject("result")
                .getJSONArray("protocol")
            protocol.getJSONObject(0).getJSONArray("transcode").getJSONObject(0)
                .getString("url")
        } catch (_: Exception) {
            null
        }
    }
}
