package com.omdsh.app.data.remote

import com.omdsh.app.core.Config
import com.omdsh.app.data.model.Comment
import com.omdsh.app.data.model.HotUser
import com.omdsh.app.data.model.InviteCode
import com.omdsh.app.data.model.MessageDTO
import com.omdsh.app.data.model.PointHistory
import com.omdsh.app.data.model.Post
import com.omdsh.app.data.model.SiteConfig
import com.omdsh.app.data.model.Tag
import com.omdsh.app.data.model.UserBrief
import com.omdsh.app.data.model.UserDetail
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File

/**
 * 全部服务端接口封装。路径 / 方法 / 字段均按规格 §5 并以线上实测为准。
 *
 * §7.3：login / reg / post/new / comment/new / sendMsg 这 5 个接口服务端
 * 预留了 body.token（Turnstile），当前 turnstile.enable=false 时传空串即可。
 */
class OmdshApi(private val client: ApiClient) {

    private val json = client.json

    // ==================== 公开接口 ====================

    /** GET /api/version */
    suspend fun version(): ApiResult<String> =
        client.get("/api/version", emptyMap(), VersionResponse.serializer()).let { r ->
            when (r) {
                is ApiResult.Success -> ApiResult.Success(r.data.version)
                is ApiResult.Error -> r
            }
        }

    /** GET /api/config —— 站点配置 + Turnstile 开关（§7.3） */
    suspend fun config(): ApiResult<SiteConfig> =
        client.get("/api/config", emptyMap(), ConfigResponse.serializer()).let { r ->
            when (r) {
                is ApiResult.Success -> ApiResult.Success(r.data.data)
                is ApiResult.Error -> r
            }
        }

    /** GET /api/go/list —— 标签列表 */
    suspend fun tags(): ApiResult<List<Tag>> =
        client.get("/api/go/list", emptyMap(), TagsResponse.serializer()).let { r ->
            when (r) {
                is ApiResult.Success -> ApiResult.Success(r.data.tags)
                is ApiResult.Error -> r
            }
        }

    /** GET /api/member/hot —— 热门用户，返回裸数组 */
    suspend fun hotUsers(): ApiResult<List<HotUser>> =
        client.getList("/api/member/hot", emptyMap(), HotUser.serializer())

    /** POST /api/post/list —— 帖子列表 */
    suspend fun postList(
        page: Int = 1,
        size: Int = Config.DEFAULT_PAGE_SIZE,
        tag: String? = null,
        tagId: Int? = null,
        key: String? = null,
        uid: String? = null,
    ): ApiResult<PostsResponse> {
        val body = buildJsonObject {
            put("page", page)
            put("size", size)
            if (!tag.isNullOrBlank()) put("tag", tag)
            if (tagId != null) put("tagId", tagId)
            if (!key.isNullOrBlank()) put("key", key)
            if (!uid.isNullOrBlank()) put("uid", uid)
        }
        return client.post("/api/post/list", body, PostsResponse.serializer())
    }

    /** POST /api/post/{pid} —— 帖子详情（GET 会 404，必须 POST） */
    suspend fun postDetail(
        pid: String,
        page: Int = 1,
        size: Int = Config.DEFAULT_PAGE_SIZE,
    ): ApiResult<PostResponse> {
        val body = buildJsonObject {
            put("page", page)
            put("size", size)
            put("count", true)
        }
        return client.post("/api/post/$pid", body, PostResponse.serializer())
    }

    /** POST /api/comment/detail/{cid} —— 单条评论详情 */
    suspend fun commentDetail(cid: String): ApiResult<CommentResponse> =
        client.post("/api/comment/detail/$cid", buildJsonObject { put("cid", cid) }, CommentResponse.serializer())

    // ==================== 认证 ====================

    /** POST /api/member/login —— token 在顶层 */
    suspend fun login(username: String, password: String): ApiResult<AuthResponse> {
        val body = buildJsonObject {
            put("username", username)
            put("password", password)
            put("token", "") // §7.3 Turnstile 预留
        }
        return client.post("/api/member/login", body, AuthResponse.serializer())
    }

    /**
     * POST /api/member/reg —— 注册。成功后不返回 token，需再调 login。
     * @param inviteCode config.invite=true 时必填
     */
    suspend fun register(
        username: String,
        password: String,
        repeatPassword: String,
        email: String,
        emailCode: String,
        emailCodeKey: String,
        inviteCode: String? = null,
    ): ApiResult<SimpleResponse> {
        val body = buildJsonObject {
            put("username", username)
            put("password", password)
            put("repeatPassword", repeatPassword)
            put("email", email)
            put("emailCode", emailCode)
            put("emailCodeKey", emailCodeKey)
            if (!inviteCode.isNullOrBlank()) put("inviteCode", inviteCode)
            put("token", "")
        }
        return client.post("/api/member/reg", body, SimpleResponse.serializer())
    }

    /** POST /api/member/sendEmail —— 注册验证码 */
    suspend fun sendEmail(email: String): ApiResult<EmailCodeResponse> {
        val body = buildJsonObject {
            put("email", email)
            put("scene", "REGISTER")
        }
        return client.post("/api/member/sendEmail", body, EmailCodeResponse.serializer())
    }

    /** POST /api/member/sendForgotPasswordEmail —— 找回密码验证码 */
    suspend fun sendForgotPasswordEmail(identify: String): ApiResult<EmailCodeResponse> {
        val body = buildJsonObject { put("identify", identify) }
        return client.post("/api/member/sendForgotPasswordEmail", body, EmailCodeResponse.serializer())
    }

    /** POST /api/member/resetPwd */
    suspend fun resetPassword(
        identify: String,
        emailCode: String,
        emailCodeKey: String,
        password: String,
        repeatPassword: String,
    ): ApiResult<SimpleResponse> {
        val body = buildJsonObject {
            put("identify", identify)
            put("emailCode", emailCode)
            put("emailCodeKey", emailCodeKey)
            put("password", password)
            put("repeatPassword", repeatPassword)
        }
        return client.post("/api/member/resetPwd", body, SimpleResponse.serializer())
    }

    // ==================== 用户 ====================

    /** POST /api/member/profile —— 当前登录用户资料（裸对象） */
    suspend fun profile(): ApiResult<UserDetail> =
        client.post("/api/member/profile", buildJsonObject { }, UserDetail.serializer())

    /** POST /api/member/{username} —— 用户主页裸对象；用户不存在返回 {} */
    suspend fun userProfile(username: String): ApiResult<UserDetail> =
        client.post("/api/member/$username", buildJsonObject { }, UserDetail.serializer())

    /** POST /api/member/post —— 用户发帖列表 */
    suspend fun userPosts(username: String): ApiResult<UserPostsResponse> {
        val body = buildJsonObject { put("username", username) }
        return client.post("/api/member/post", body, UserPostsResponse.serializer())
    }

    /** POST /api/member/comment —— 用户评论列表 */
    suspend fun userComments(username: String): ApiResult<UserCommentsResponse> {
        val body = buildJsonObject { put("username", username) }
        return client.post("/api/member/comment", body, UserCommentsResponse.serializer())
    }

    /** POST /api/member/fav —— 收藏列表 */
    suspend fun userFavorites(username: String): ApiResult<UserPostsResponse> {
        val body = buildJsonObject { put("username", username) }
        return client.post("/api/member/fav", body, UserPostsResponse.serializer())
    }

    /** POST /api/member/point —— 积分流水 */
    suspend fun points(username: String): ApiResult<PointsResponse> {
        val body = buildJsonObject { put("username", username) }
        return client.post("/api/member/point", body, PointsResponse.serializer())
    }

    /** POST /api/member/signIn —— 每日签到 */
    suspend fun signIn(): ApiResult<SimpleResponse> =
        client.post("/api/member/signIn", buildJsonObject { }, SimpleResponse.serializer())

    /** POST /api/member/saveSettings —— 改邮箱/头像/签名/密码 */
    suspend fun saveSettings(
        email: String? = null,
        headImg: String? = null,
        signature: String? = null,
        password: String? = null,
    ): ApiResult<SimpleResponse> {
        val body = buildJsonObject {
            if (email != null) put("email", email)
            if (headImg != null) put("headImg", headImg)
            if (signature != null) put("signature", signature)
            if (password != null) put("password", password)
        }
        return client.post("/api/member/saveSettings", body, SimpleResponse.serializer())
    }

    /** POST /api/member/inviteCodeList —— 邀请码列表（§5.4） */
    suspend fun inviteCodeList(): ApiResult<List<InviteCode>> =
        client.post("/api/member/inviteCodeList", buildJsonObject { }, InviteCodeListResponse.serializer())
            .let { r ->
                when (r) {
                    is ApiResult.Success -> ApiResult.Success(r.data.list)
                    is ApiResult.Error -> r
                }
            }

    /** POST /api/member/createInviteCode —— 生成邀请码（消耗积分） */
    suspend fun createInviteCode(): ApiResult<String> =
        client.post("/api/member/createInviteCode", buildJsonObject { }, InviteCodeResponse.serializer())
            .let { r ->
                when (r) {
                    is ApiResult.Success ->
                        if (r.data.success) {
                            ApiResult.Success(r.data.data.orEmpty())
                        } else {
                            ApiResult.Error(r.data.message ?: "生成邀请码失败")
                        }
                    is ApiResult.Error -> r
                }
            }

    // ==================== 帖子 / 评论 ====================

    /**
     * POST /api/post/new —— 发帖 / 编辑（带 pid 即编辑）。
     * @param tagId 必须是 /api/go/list 里存在的标签 id
     */
    suspend fun newPost(
        title: String,
        content: String,
        tagId: Int,
        pid: String? = null,
        readRole: Int = 0,
        hide: Boolean = false,
        hideContent: String? = null,
        payPoint: Int = 0,
    ): ApiResult<ContentResponse> {
        val body = buildJsonObject {
            put("title", title)
            put("content", content)
            put("tagId", tagId)
            put("readRole", readRole)
            put("token", "")
            if (pid != null) put("pid", pid)
            if (hide) put("hide", true)
            if (hideContent != null) put("hideContent", hideContent)
            if (payPoint > 0) put("payPoint", payPoint)
        }
        return client.post("/api/post/new", body, ContentResponse.serializer())
    }

    /** POST /api/comment/new —— 发评论 / 编辑评论（带 cid 即编辑） */
    suspend fun newComment(pid: String, content: String, cid: String? = null): ApiResult<CommentResponse> {
        val body = buildJsonObject {
            put("pid", pid)
            put("content", content)
            if (cid != null) put("cid", cid)
            put("token", "")
        }
        return client.post("/api/comment/new", body, CommentResponse.serializer())
    }

    /** POST /api/post/support?pid= —— 顶帖（toggle） */
    suspend fun support(pid: String): ApiResult<SimpleResponse> =
        client.post("/api/post/support", buildJsonObject { }, mapOf("pid" to pid), SimpleResponse.serializer())

    /** POST /api/post/fav?pid= —— 收藏（toggle） */
    suspend fun favorite(pid: String): ApiResult<SimpleResponse> =
        client.post("/api/post/fav", buildJsonObject { }, mapOf("pid" to pid), SimpleResponse.serializer())

    /** POST /api/comment/like?cid= —— 评论点赞（toggle，消耗积分） */
    suspend fun likeComment(cid: String): ApiResult<SimpleResponse> =
        client.post("/api/comment/like", buildJsonObject { }, mapOf("cid" to cid), SimpleResponse.serializer())

    /** POST /api/comment/dislike?cid= —— 评论点踩（toggle） */
    suspend fun dislikeComment(cid: String): ApiResult<SimpleResponse> =
        client.post("/api/comment/dislike", buildJsonObject { }, mapOf("cid" to cid), SimpleResponse.serializer())

    /** POST /api/post/pay —— 解锁付费隐藏段落（真实扣积分） */
    suspend fun payPost(pid: String): ApiResult<ContentResponse> {
        val body = buildJsonObject { put("pid", pid) }
        return client.post("/api/post/pay", body, ContentResponse.serializer())
    }

    // ==================== 通知与私信 ====================

    /** POST /api/member/message —— 通知列表 */
    suspend fun messages(page: Int = 1, size: Int = 50): ApiResult<MessagesResponse> {
        val body = buildJsonObject {
            put("page", page)
            put("size", size)
        }
        return client.post("/api/member/message", body, MessagesResponse.serializer())
    }

    /** POST /api/member/readMessage —— 标记已读（不带 messageId = 全部已读） */
    suspend fun readMessages(messageId: Int? = null): ApiResult<SimpleResponse> {
        val body = buildJsonObject { if (messageId != null) put("messageId", messageId) }
        return client.post("/api/member/readMessage", body, SimpleResponse.serializer())
    }

    /**
     * POST /api/member/privateMsg —— 我的私信列表（表格页）。
     *
     * ⚠️ 线上实测（2026-12-06）：网站 /member/{username}/privateMsg 页面调的是
     * POST /api/member/privateMsg，body 只有 { page, size }，返回自己的全部私信。
     *
     * 注意：客户端之前把 privateMsg 和 privateMsgList 两个接口用反了 ——
     * privateMsgList 是"某个人的会话"，需要 fromUsername；
     * 用 page/size 去调它必然返回「用户不存在」。
     */
    suspend fun privateMsgList(page: Int = 1, size: Int = 50): ApiResult<PrivateMsgResponse> {
        val body = buildJsonObject {
            put("page", page)
            put("size", size)
        }
        return client.post("/api/member/privateMsg", body, PrivateMsgResponse.serializer())
    }

    /**
     * POST /api/member/privateMsgList —— 与某个人的会话记录。
     *
     * body.fromUsername，最多 50 条，时间升序（网站 XPrivateMsgList 组件实测）。
     */
    suspend fun privateMessages(fromUsername: String): ApiResult<PrivateMsgResponse> {
        val body = buildJsonObject { put("fromUsername", fromUsername) }
        return client.post("/api/member/privateMsgList", body, PrivateMsgResponse.serializer())
    }

    /**
     * POST /api/member/sendMsg —— 发私信。
     *
     * ⚠️ 线上实测（2026-12-06）：网站发送私信的 body 字段是 toUser，
     * 不是 toUsername。之前用 toUsername 导致服务端拿不到目标用户，
     * 提示「用户不存在」。这里两个字段都带上，兼容不同版本服务端。
     */
    suspend fun sendMessage(toUsername: String, content: String): ApiResult<SimpleResponse> {
        val body = buildJsonObject {
            put("toUser", toUsername)
            put("toUsername", toUsername)
            put("content", content)
            put("token", "")
        }
        return client.post("/api/member/sendMsg", body, SimpleResponse.serializer())
    }

    // ==================== 上传 ====================

    /**
     * POST /api/imgs/upload —— multipart 上传，字段名 file。
     *
     * 服务端限制：MIME 必须以 image/ 开头，大小 <= 10 MB（§6.5 / T6.2）。
     */
    suspend fun uploadImage(
        bytes: ByteArray,
        fileName: String,
        mimeType: String = "image/jpeg",
    ): ApiResult<String> {
        if (mimeType.startsWith("image/") != true) {
            return ApiResult.Error("只支持上传图片文件")
        }
        if (bytes.size > Config.MAX_UPLOAD_BYTES) {
            return ApiResult.Error("图片不能超过 10 MB")
        }
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("file", fileName, bytes.toRequestBody(mimeType.toMediaType()))
            .build()
        val request = Request.Builder()
            .url(Config.BASE_URL + "/api/imgs/upload")
            .header("User-Agent", Config.USER_AGENT)
            .post(body)
            .build()
        return try {
            client.okhttp().newCall(request).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                runCatching { json.decodeFromString(UploadResponse.serializer(), text) }
                    .fold(
                        onSuccess = { r ->
                            when {
                                !r.success -> ApiResult.Error(r.message ?: "上传失败")
                                r.filename.isNullOrBlank() -> ApiResult.Error("上传失败：服务端未返回图片地址")
                                else -> ApiResult.Success(r.filename)
                            }
                        },
                        onFailure = { ApiResult.Error("上传失败，请稍后重试", resp.code) },
                    )
            }
        } catch (e: Exception) {
            ApiResult.Error(e.message ?: "上传失败")
        }
    }
}
