package com.omdsh.app.data.model

/**
 * 私信会话（由扁平私信列表聚合而成）。
 *
 * 服务端只提供扁平的私信列表（POST /api/member/privateMsg），
 * 没有"会话"概念，所以客户端按对方用户名聚合成会话列表。
 */
data class Conversation(
    val peer: String,
    val avatarUrl: String = "",
    val headImg: String? = null,
    val lastContent: String = "",
    val lastAt: String = "",
    /** 未读消息数（对方发来且未读） */
    val unread: Int = 0,
)
