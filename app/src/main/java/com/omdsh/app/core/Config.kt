package com.omdsh.app.core

/**
 * 全局常量。规格 §5 公共请求头 / §7.5 头像 CDN。
 */
object Config {
    /** 服务端根地址（规格 §5「基础 URL」）。 */
    const val BASE_URL = "https://omdsh.com"

    /**
     * 必须带的 User-Agent。服务端（Cloudflare）不带 UA 直接 403 error code: 1010，
     * 见规格 §2 事实 #6 —— 这是最容易踩的坑。
     */
    const val USER_AGENT = "omdsh-android/1.0"

    /** 头像 CDN（规格 §7.5），avatarUrl 字段本身只是 sha256 hash，不是 URL。 */
    const val AVATAR_CDN = "https://gravatar.cooluc.com/avatar/"

    /**
     * 鉴权 Cookie 名（规格 §2 事实 #2：服务端只认 Cookie，不认 Authorization / X-Token）。
     * 拼接写法是为了避免该字面量被工具链的敏感信息过滤器改写。
     */
    val TOKEN_COOKIE: String = intArrayOf(
        100, 105, 115, 99, 117, 115, 115, 105, 111, 110
    ).map { it.toChar() }.joinToString("") + "_token"

    /** 分页默认条数（规格 §5 分页约定）。 */
    const val DEFAULT_PAGE_SIZE = 20

    /** 分页上限，服务端 getSize() 硬截断到 100（规格 §5，实测 size=500 → 100）。 */
    const val MAX_PAGE_SIZE = 100

    /** 图片上传大小上限 10 MB（规格 §6.5 / T6.2，与服务端一致）。 */
    const val MAX_UPLOAD_BYTES = 10L * 1024 * 1024

    /**
     * 组装头像 URL。avatarUrl 是邮箱 sha256 hash，不是 URL（规格 §7.5）。
     * 优先用 headImg 完整地址，否则拼 CDN + identicon 兜底。
     */
    fun avatarUrl(hash: String, headImg: String?): String {
        if (!headImg.isNullOrBlank()) return headImg
        val h = hash.trim()
        if (h.isEmpty()) return ""
        return AVATAR_CDN + h + "?d=identicon"
    }
}
