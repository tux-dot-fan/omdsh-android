package com.omdsh.app.data.model

import kotlinx.serialization.Serializable

/**
 * 用户候选（用于 @提及 和 私信选人）。
 *
 * ⚠️ 服务端没有用户搜索接口（实测 2026-12-06）：
 *  - POST /api/member/search 会被动态路由 /api/member/{username} 吞掉，返回 {}
 *  - 全量 JS chunk 里的 member 接口只有 hot / login / profile / post /
 *    comment / message / privateMsg / sendMsg 等，没有任何 suggest/autocomplete
 *  - 唯一能按用户名筛选的是 POST /api/manage/userList，但需要管理员权限
 *
 * 所以客户端候选来源只有两条真实可用的路径：
 *  1. GET /api/member/hot —— 热门用户（有限但真实存在）
 *  2. GET /api/post/list?key=xxx —— 帖子搜索结果里的 posts[].author（可聚合去重）
 *
 * 精确查询某人用 POST /api/member/{username}，不存在返回 {}。
 */
@Serializable
data class UserCandidate(
    val uid: String = "",
    val username: String = "",
    val avatarUrl: String = "",
    val headImg: String? = null,
    /** 来自热门用户接口时是积分；来自帖子作者时没有 */
    val points: Int = 0,
) {
    /** 有真实头像 URL 才显示图，否则走 fallback 首字母。 */
    fun avatarOrEmpty(): String = headImg.orEmpty()
}
