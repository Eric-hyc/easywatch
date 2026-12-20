package com.easywatch.tv

import java.io.Serializable

/**
 * 单个频道:名称 + 一组可用的播放地址。
 * 播放时按顺序逐个尝试,前面的失效自动用后面的。
 */
data class Channel(
    val name: String,
    val urls: ArrayList<String>
) : Serializable

/** 频道分组:如「央视频道」「凤凰卫视」 */
data class ChannelGroup(
    val name: String,
    val channels: ArrayList<Channel>
)
