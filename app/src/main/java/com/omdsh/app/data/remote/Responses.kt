package com.omdsh.app.data.remote

import kotlinx.serialization.Serializable

/**
 * 各接口的响应包装类。
 *
 * 规格 §6.5：data 字段名不统一（posts / post / comments / comment / list / messages /
 * tags / points / data ...），所以每个接口写各自的包装类，不强行泛型化。
 * 全部字段名已按线上实测校对。
 */

@Serializable
data class PostsResponse(
    val success: Boolean = false,
    val message: String? = null,
    val total: Int? = null,
    val posts: List<com.omdsh.app.data.model.Post> = emptyList(),
)

@Serializable
data class PostResponse(
    val success: Boolean = false,
    val message: String? = null,
    val post: com.omdsh.app.data.model.Post? = null,
)

@Serializable
data class CommentResponse(
    val success: Boolean = false,
    val message: String? = null,
    val comment: com.omdsh.app.data.model.Comment? = null,
)

/** GET /api/go/list —— 字段名是 tags（实测） */
@Serializable
data class TagsResponse(
    val success: Boolean = false,
    val message: String? = null,
    val tags: List<com.omdsh.app.data.model.Tag> = emptyList(),
)

/** POST /api/member/message —— 字段名是 messages（实测） */
@Serializable
data class MessagesResponse(
    val success: Boolean = false,
    val message: String? = null,
    val total: Int? = null,
    val messages: List<com.omdsh.app.data.model.MessageDTO> = emptyList(),
)

/** POST /api/member/privateMsgList / privateMsg —— 字段名是 list（实测） */
@Serializable
data class PrivateMsgResponse(
    val success: Boolean = false,
    val message: String? = null,
    val total: Int? = null,
    val list: List<com.omdsh.app.data.model.MessageDTO> = emptyList(),
)

@Serializable
data class PointsResponse(
    val success: Boolean = false,
    val message: String? = null,
    val total: Int? = null,
    val points: List<com.omdsh.app.data.model.PointHistory> = emptyList(),
)

@Serializable
data class ConfigResponse(
    val success: Boolean = false,
    val message: String? = null,
    val data: com.omdsh.app.data.model.SiteConfig = com.omdsh.app.data.model.SiteConfig(),
)

/**
 * 登录 / 注册返回，token 在顶层（规格 §5.4 / T2.1）。
 * 注册成功不返回 token，需再调一次 login。
 */
@Serializable
data class AuthResponse(
    val success: Boolean = false,
    val message: String? = null,
    val token: String? = null,
    val tokenKey: String? = null,
)

/** 验证码接口：返回 emailCodeKey */
@Serializable
data class EmailCodeResponse(
    val success: Boolean = false,
    val message: String? = null,
    val emailCodeKey: String? = null,
)

/** 纯 success/message 包装：签到、点赞、顶帖、收藏、已读等 */
@Serializable
data class SimpleResponse(
    val success: Boolean = false,
    val message: String? = null,
)

/** 发帖 / 解锁付费内容 */
@Serializable
data class ContentResponse(
    val success: Boolean = false,
    val message: String? = null,
    val content: String? = null,
    val pid: String? = null,
)

/** 用户发帖 / 收藏列表 */
@Serializable
data class UserPostsResponse(
    val success: Boolean = false,
    val message: String? = null,
    val total: Int? = null,
    val posts: List<com.omdsh.app.data.model.Post> = emptyList(),
)

/** 用户评论列表 */
@Serializable
data class UserCommentsResponse(
    val success: Boolean = false,
    val message: String? = null,
    val total: Int? = null,
    val comments: List<com.omdsh.app.data.model.CommentWithPost> = emptyList(),
)

/** 图片上传返回 filename（完整 URL） */
@Serializable
data class UploadResponse(
    val success: Boolean = false,
    val message: String? = null,
    val filename: String? = null,
)

/** GET /api/version */
@Serializable
data class VersionResponse(
    val success: Boolean = false,
    val version: String = "",
)

/** POST /api/member/inviteCodeList */
@Serializable
data class InviteCodeListResponse(
    val success: Boolean = false,
    val message: String? = null,
    val total: Int? = null,
    val list: List<com.omdsh.app.data.model.InviteCode> = emptyList(),
)

/** POST /api/member/createInviteCode —— data 是邀请码字符串 */
@Serializable
data class InviteCodeResponse(
    val success: Boolean = false,
    val message: String? = null,
    val data: String? = null,
)
