package com.omdsh.app.util

import android.text.Html

/**
 * HTML 实体解码。
 *
 * 服务端返回的标题/正文里，emoji 和特殊字符被转义成实体：
 *   "&#128025; DSH 速报"  →  "📰 DSH 速报"
 *   "&amp;"                →  "&"
 *
 * 不解码的话，界面上会直接显示 `&#128025;` 这种乱码。
 *
 * 注意：不能直接用 Html.fromHtml，因为它会把 <br> 之类转成换行，
 * 也会吞掉未知标签。标题场景只需要实体解码，用 fromHtml 反而
 * 会把 `<` 开头的内容当标签处理掉。这里手工处理常见实体，
 * 覆盖 emoji（十进制）、常见命名实体、以及 < > & " '。
 */
object HtmlEntities {

    /** 解码 HTML 实体；非实体内容原样返回。 */
    fun decode(raw: String?): String {
        if (raw.isNullOrEmpty()) return ""
        if (!raw.contains('&')) return raw

        val out = StringBuilder(raw.length)
        var i = 0
        while (i < raw.length) {
            val c = raw[i]
            if (c != '&') {
                out.append(c)
                i++
                continue
            }
            // 实体最长到 &xxxxx; (十进制) 或 &xxxxx; (十六进制)
            val semi = raw.indexOf(';', i + 1)
            if (semi < 0 || semi - i > 12) {
                out.append(c)
                i++
                continue
            }
            val body = raw.substring(i + 1, semi)
            val decoded = decodeEntity(body)
            if (decoded != null) {
                out.append(decoded)
                i = semi + 1
            } else {
                out.append(c)
                i++
            }
        }
        return out.toString()
    }

    /** 解析单个实体内容（不含 & 和 ;），返回 null 表示不是已知实体。 */
    private fun decodeEntity(body: String): String? {
        if (body.isEmpty()) return null
        // 数字实体：&#128025; 或 &#x1F4F0;
        if (body[0] == '#') {
            val code = if (body.length > 1 && (body[1] == 'x' || body[1] == 'X')) {
                body.substring(2).toIntOrNull(16)
            } else {
                body.substring(1).toIntOrNull()
            } ?: return null
            if (code <= 0 || code > 0x10FFFF) return null
            return String(Character.toChars(code))
        }
        // 命名实体
        return NAMED[body]
    }

    private val NAMED = mapOf(
        "amp" to "&",
        "lt" to "<",
        "gt" to ">",
        "quot" to "\"",
        "apos" to "'",
        "nbsp" to " ",
        "hellip" to "…",
        "mdash" to "—",
        "ndash" to "–",
        "lsquo" to "‘",
        "rsquo" to "’",
        "ldquo" to "“",
        "rdquo" to "”",
        "middot" to "·",
        "laquo" to "«",
        "raquo" to "»",
        "copy" to "©",
        "reg" to "®",
        "trade" to "™",
        "deg" to "°",
        "times" to "×",
        "divide" to "÷",
        "euro" to "€",
        "pound" to "£",
        "yen" to "¥",
        "sect" to "§",
        "para" to "¶",
        "bull" to "•",
        "dagger" to "†",
        "permil" to "‰",
        "lsaquo" to "‹",
        "rsaquo" to "›",
        "prime" to "′",
        "Prime" to "″",
        "alpha" to "α",
        "beta" to "β",
        "gamma" to "γ",
        "delta" to "δ",
        "pi" to "π",
        "sigma" to "σ",
        "omega" to "ω",
        "mu" to "μ",
        "lambda" to "λ",
        "theta" to "θ",
        "phi" to "φ",
        "psi" to "ψ",
    )

    /**
     * 剥掉 HTML 标签并解码实体（用于通知 content 这种混合内容）。
     */
    fun stripTags(raw: String?): String {
        if (raw.isNullOrEmpty()) return ""
        return runCatching {
            Html.fromHtml(raw, Html.FROM_HTML_MODE_LEGACY).toString()
        }.getOrDefault(decode(raw))
    }
}
