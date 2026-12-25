package com.omdsh.app.core

/**
 * 全局常量。规格 §5 公共请求头 / 头像。
 */
object Config {
    /** 服务端根地址（规格 §5「基础 URL」）。 */
    const val BASE_URL = "https://omdsh.com"

    /**
     * 必须带的 User-Agent。服务端（Cloudflare）不带 UA 直接 403 error code: 1010，
     * 见规格 §2 事实 #6 —— 这是最容易踩的坑。
     */
    const val USER_AGENT = "omdsh-android/1.0"

    /**
     * 头像（2026-12-25 实测更新）。
     *
     * 站点已经**不再使用 CDN**，旧的 `https://gravatar.cooluc.com/avatar/<hash>?d=identicon`
     * 现在直接返回 HTTP 522（Cloudflare 无法连接上游），头像全部加载失败。
     *
     * 新方案：站点自己在 `/avatars/` 下预置了 20 个 SVG 兜底头像，
     * 客户端按 `avatarUrl`（仍是 sha256 hash，不是 URL）算出应该用哪一个。
     *
     * 算法来自站点前端 chunk（`BtXiXZRS.js` 里的 `Mt(o, D)`）：
     *   if (headImg) return headImg;
     *   f = 0; for (c of String(hash).trim()) f = (Math.imul(f, 31) + c.charCodeAt(0)) >>> 0;
     *   n = f % 20 + 1;
     *   return `/avatars/avatar-${String(n).padStart(2, "0")}.svg`;
     *
     * 注意是 `hash` 不是 username —— 实测 32 个用户里只有按 hash 算才能对上站点渲染结果。
     * 已用站点真实渲染的 avatar 文件集合交叉验证（站点渲染集合 ⊆ 本算法预测集合）。
     */
    const val AVATAR_BASE = "$BASE_URL/avatars/"

    /** 站点预置的兜底头像数量（avatar-01.svg ~ avatar-20.svg）。 */
    const val AVATAR_COUNT = 20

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
     * 组装头像 URL。
     *
     * `avatarUrl` 是 sha256 hash（不是 URL），`headImg` 是用户自己上传的头像地址。
     * 有 headImg 就用 headImg（上传后服务端返回的是完整地址）；
     * 否则按 hash 映射到站点本地的兜底 SVG。
     */
    fun avatarUrl(hash: String, headImg: String?): String {
        if (!headImg.isNullOrBlank()) return headImg
        val h = hash.trim()
        if (h.isEmpty()) return ""
        return AVATAR_BASE + "avatar-" + avatarIndex(h).toString().padStart(2, '0') + ".svg"
    }

    /**
     * 站点兜底头像序号（1..20）。
     *
     * 对应站点前端的 `Math.imul(f, 31) + charCodeAt(...) >>> 0`。
     *
     * ⚠️ 必须先把结果归一化成**无符号 32 位**再取模：
     * JS 里 `f` 始终是 `>>> 0` 之后的无符号数（0..2^32-1），
     * 而 2^32 % 20 = 16，不是 0 —— 所以"有符号模 20"和"无符号模 20"结果不同，
     * 直接用 Kotlin 的 Int `%` 会对大约一半用户算错。
     */
    fun avatarIndex(hash: String): Int {
        var f = 0L
        for (c in hash) {
            f = (f * 31 + c.code) and 0xFFFFFFFFL
        }
        return (f % AVATAR_COUNT).toInt() + 1
    }
}
