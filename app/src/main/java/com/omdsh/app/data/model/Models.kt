package com.omdsh.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * 数据模型 —— 字段全部以线上实测为准（2026-12-05 对 omdsh.com 逐接口核对）。
 *
 * 服务端「不统一」的地方：
 *  - PostCount.commentLike / commentDisLike 服务端恒为 0，真实数字在 comments[].likeCount
 *  - PostCount.PostSupport 首字母大写
 *  - UserDetail._count 前缀下划线
 *  - UserCount.ReceiveMessage 首字母大写
 */

@Serializable
data class UserTitle(
    val id: Int = 0,
    val title: String = "",
    val style: String = "primary",
    val status: Boolean = true,
)

@Serializable
data class UserBrief(
    val uid: String = "",
    val username: String = "",
    /** 邮箱 sha256 hash，不是 URL（§7.5） */
    val avatarUrl: String = "",
    /** 完整头像 URL，可能为 null */
    val headImg: String? = null,
    val role: String = "USER",
    val signature: String? = null,
    val titles: List<UserTitle> = emptyList(),
)

@Serializable
data class UserCount(
    val fav: Int = 0,
    val comments: Int = 0,
    val posts: Int = 0,
    val ReceiveMessage: Int = 0,
)

@Serializable
data class UserDetail(
    val id: Int = 0,
    val uid: String = "",
    val username: String = "",
    val email: String = "",
    val avatarUrl: String = "",
    val headImg: String? = null,
    val point: Int = 0,
    val postCount: Int = 0,
    val commentCount: Int = 0,
    val role: String = "USER",
    val status: String = "NORMAL",
    val level: Int = 1,
    val bannedEnd: String? = null,
    val createdAt: String = "",
    val updatedAt: String = "",
    val lastLogin: String? = null,
    val lastActive: String? = null,
    val signature: String? = null,
    /** 用户自定义 CSS —— 客户端一律不渲染（§7.7 安全） */
    val css: String? = null,
    /** 用户自定义 JS —— 客户端一律不渲染（§7.7 安全） */
    val js: String? = null,
    val titles: List<UserTitle> = emptyList(),
    val unRead: Int = 0,
    val secretKey: String? = null,
    val tgChatID: String? = null,
    val privateMsgCount: Int = 0,
    val unreadMessageCount: Int = 0,
    val unreadPrivateMessageCount: Int = 0,
    @SerialName("_count") val count: UserCount = UserCount(),
)

@Serializable
data class Tag(
    val id: Int = 0,
    val name: String = "",
    val enName: String = "",
    val desc: String = "",
    val count: Int = 0,
    val hot: Boolean = false,
)

@Serializable
data class PostRef(
    val pid: String = "",
    val title: String = "",
    val createdAt: String = "",
)

@Serializable
data class CommentRef(
    val cid: String = "",
    val pid: String = "",
)

@Serializable
data class CommentPostRef(
    val pid: String = "",
    val title: String = "",
    val createdAt: String = "",
)

@Serializable
data class Comment(
    val content: String = "",
    val cid: String = "",
    val createdAt: String = "",
    val updatedAt: String = "",
    val mentioned: List<String> = emptyList(),
    val author: UserBrief = UserBrief(),
    val likeCount: Int = 0,
    val dislikeCount: Int = 0,
    val like: Boolean = false,
    val dislike: Boolean = false,
    val post: CommentPostRef? = null,
    val floor: Int = 1,
)

@Serializable
data class PostCount(
    val comments: Int = 0,
    /** 服务端恒为 0 */
    val commentLike: Int = 0,
    /** 服务端恒为 0 */
    val commentDisLike: Int = 0,
    /** 顶帖数，注意首字母大写 */
    val PostSupport: Int = 0,
)

/**
 * 帖子。列表项与详情主体共用同一结构（线上实测字段完全一致），
 * 详情接口额外带 content / comments / canViewHidden / support。
 */
@Serializable
data class Post(
    val title: String = "",
    val content: String? = null,
    val pid: String = "",
    val uid: String = "",
    val createdAt: String = "",
    val updatedAt: String = "",
    val viewCount: Int = 0,
    val replyCount: Int = 0,
    val likeCount: Int = 0,
    val disLikeCount: Int = 0,
    val minLevel: Int = 1,
    val author: UserBrief = UserBrief(),
    val tagId: Int = 0,
    /** 0=公开 1..6=等级可见 999=私有 */
    val readRole: Int = 0,
    val tag: Tag = Tag(),
    /** 置顶帖标记 */
    val pinned: Boolean = false,
    val lastCommentTime: String? = null,
    val lastCommentUid: String? = null,
    val lastCommentUser: UserBrief? = null,
    /** 热度分，注意是 Double */
    val point: Double = 0.0,
    val hide: Boolean = false,
    val payPoint: Int = 0,
    /** 当前用户是否已收藏 */
    val fav: Boolean = false,
    @SerialName("_count") val count: PostCount = PostCount(),
    /** 详情接口才有 */
    val canViewHidden: Boolean = false,
    /** 详情接口才有：顶帖状态 */
    val support: Boolean = false,
    /** 详情接口才有：评论数组嵌套在 post 内 */
    val comments: List<Comment> = emptyList(),
)

@Serializable
data class CommentWithPost(
    val content: String = "",
    val cid: String = "",
    val createdAt: String = "",
    val updatedAt: String = "",
    val mentioned: List<String> = emptyList(),
    val floor: Int = 1,
    val author: UserBrief = UserBrief(),
    val post: PostRef? = null,
)

@Serializable
data class MessageDTO(
    val id: Int = 0,
    val from: UserBrief? = null,
    val to: UserBrief? = null,
    val content: String = "",
    val read: Boolean = false,
    val createdAt: String = "",
    /** COMMENT / MENTIONED / LIKE / DISLIKE / PRIVATE_MSG */
    val type: String = "",
)

@Serializable
data class PointHistory(
    val createdAt: String = "",
    val pid: String? = null,
    val cid: String? = null,
    val reason: String = "",
    val point: Int = 0,
    val remark: String? = null,
    val post: PostRef? = null,
    val comment: CommentRef? = null,
)

/** 站点配置，来自 GET /api/config */
@Serializable
data class SiteConfig(
    val websiteName: String = "",
    val websiteUrl: String = "",
    val websiteKeywords: String = "",
    val websiteDescription: String = "",
    val favicon: String = "",
    val websiteAnnouncement: String = "",
    val pointPerPost: Int = 0,
    val pointPerPostByDay: Int = 0,
    val pointPerComment: Int = 0,
    val pointPerCommentByDay: Int = 0,
    val pointPerLikeOrDislike: Int = 0,
    val pointPerDaySignInMin: Int = 0,
    val pointPerDaySignInMax: Int = 0,
    val invite: Boolean = false,
    val createInviteCodePoint: Int = 0,
    val regWithEmailCodeVerify: Boolean = true,
    val turnstile: TurnstileConfig = TurnstileConfig(),
)

@Serializable
data class TurnstileConfig(
    val siteKey: String = "",
    val secretKey: String = "",
    val enable: Boolean = false,
)

/** 热门用户（GET /api/member/hot 裸数组） */
@Serializable
data class HotUser(
    val uid: String = "",
    val username: String = "",
    val avatarUrl: String = "",
    val headImg: String? = null,
    val points: Int = 0,
)

/** 邀请码记录（POST /api/member/inviteCodeList） */
@Serializable
data class InviteCode(
    val id: Int = 0,
    val createdAt: String = "",
    val endAt: String? = null,
    val fromUid: String = "",
    val toUid: String = "",
    val content: String = "",
    val toUser: UserBrief? = null,
)
