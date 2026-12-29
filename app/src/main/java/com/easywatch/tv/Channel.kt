package com.easywatch.tv

import java.io.Serializable

/**
 * 单个频道:名称 + 一组可用的播放地址(备选) + 可选的实时解析 ID。
 * 播放时优先用 api 现场解析新鲜地址,失败再依次尝试 urls。
 */
data class Channel(
    val name: String,
    val urls: ArrayList<String>,
    val api: String? = null
) : Serializable

/** 频道分组:如「央视频道」「凤凰卫视」 */
data class ChannelGroup(
    val name: String,
    val channels: ArrayList<Channel>
)
