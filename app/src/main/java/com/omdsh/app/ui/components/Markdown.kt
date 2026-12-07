package com.omdsh.app.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.text.Spanned
import android.text.method.LinkMovementMethod
import android.text.style.URLSpan
import android.widget.TextView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.omdsh.app.core.Config
import io.noties.markwon.Markwon
import io.noties.markwon.ext.strikethrough.StrikethroughPlugin
import io.noties.markwon.html.HtmlPlugin
import io.noties.markwon.image.ImageItem
import io.noties.markwon.image.ImagesPlugin
import io.noties.markwon.image.SchemeHandler
import okhttp3.OkHttpClient
import com.omdsh.app.util.HtmlEntities
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * Markdown 渲染（规格 T9 / §7.7）。
 *
 * - Markwon core + html + ext-strikethrough + image（Markwon 4.x 使用 ImagesPlugin）
 * - 图片：自定义 http/https SchemeHandler，内部用 OkHttp 同步下载流，
 *   交给 Markwon 默认解码器解析成 Drawable
 *   （必须带 User-Agent，否则被 Cloudflare 403 拦截，规格 §2 事实 #6）
 * - 链接可点击：外部链接交给系统 Intent，站内路径回调给上层
 *
 * 安全：服务端允许用户注入 css/js（§7.7），客户端一律不渲染。
 */
object Markdown {

    @Volatile
    private var instance: Markwon? = null

    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    fun get(context: Context): Markwon =
        instance ?: synchronized(this) {
            instance ?: build(context.applicationContext).also { instance = it }
        }

    private fun build(context: Context): Markwon {
        val handler = object : SchemeHandler() {
            override fun handle(decoratee: String, uri: Uri): ImageItem {
                val request = Request.Builder()
                    .url(uri.toString())
                    .header("User-Agent", Config.USER_AGENT)
                    .header("Accept", "image/*")
                    .build()
                val item = runCatching {
                    http.newCall(request).execute().use { resp ->
                        if (!resp.isSuccessful) return@use null
                        val type = resp.body?.contentType()?.toString() ?: "image/jpeg"
                        val stream = resp.body?.byteStream() ?: return@use null
                        ImageItem.withDecodingNeeded(type, stream)
                    }
                }.getOrNull()
                // 失败时返回占位（透明 1x1），避免整段 Markdown 渲染崩溃
                return item ?: ImageItem.withDecodingNeeded(
                    "image/png",
                    java.io.ByteArrayInputStream(PLACEHOLDER_PNG),
                )
            }

            override fun supportedSchemes(): Collection<String> = listOf("http", "https")
        }

        return Markwon.builder(context)
            .usePlugin(HtmlPlugin.create())
            .usePlugin(StrikethroughPlugin.create())
            .usePlugin(ImagesPlugin.create().addSchemeHandler(handler))
            .build()
    }

    // 1x1 透明 PNG，图片加载失败时占位
    private val PLACEHOLDER_PNG = byteArrayOf(
        0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
        0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52,
        0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x01,
        0x08, 0x06, 0x00, 0x00, 0x00, 0x1F, 0x15, 0xC4.toByte(),
        0x89.toByte(), 0x00, 0x00, 0x00, 0x0A, 0x49, 0x44, 0x41,
        0x54, 0x78, 0x9C.toByte(), 0x63, 0x00, 0x01, 0x00, 0x00,
        0x05, 0x00, 0x01, 0x0D, 0x0A, 0x2D, 0xB4.toByte(), 0x00, 0x00,
        0x00, 0x00, 0x49, 0x45, 0x4E, 0x44, 0xAE.toByte(), 0x42,
        0x60, 0x82.toByte(),
    )
}

/**
 * 在 Compose 里渲染 Markdown 文本。
 */
@Composable
fun MarkdownText(
    markdown: String,
    modifier: Modifier = Modifier,
    onLinkClick: ((String) -> Unit)? = null,
) {
    val ctx = LocalContext.current
    val markwon = Markdown.get(ctx)

    // 性能：remember 住「已解码的 markdown 源」。
    // HtmlEntities.decode 每次都要扫一遍全文找 '&'，
    // 正文可能几千字，在长帖详情里重复解码纯属浪费。
    val decoded = remember(markdown) { HtmlEntities.decode(markdown) }

    AndroidView(
        modifier = modifier,
        factory = { c ->
            TextView(c).apply {
                setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 15f)
                setLineSpacing(4f, 1.1f)
                movementMethod = LinkMovementMethod.getInstance()
            }
        },
        update = { tv ->
            tv.setOnClickListener {
                val spanned = tv.text as? Spanned ?: return@setOnClickListener
                val link = spanned.getSpans(0, spanned.length, URLSpan::class.java).firstOrNull()
                    ?: return@setOnClickListener
                val url = link.url
                if (onLinkClick != null && !url.startsWith("http")) {
                    onLinkClick(url)
                } else {
                    try {
                        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    } catch (_: Exception) {
                        // 没有可用浏览器时忽略
                    }
                }
            }
            // 只在文本真正变化时重新渲染 Markdown（避免重组时重复解析 + 重新下载图片）
            if (tv.tag != decoded) {
                tv.tag = decoded
                markwon.setMarkdown(tv, decoded)
            }
        },
    )
}
