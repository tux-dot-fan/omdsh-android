package com.omdsh.app.data.remote

import com.omdsh.app.core.Config
import com.omdsh.app.data.SessionStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.decodeFromJsonElement
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * 统一请求结果（规格 T1.2）。
 */
sealed class ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>()
    data class Error(val message: String, val httpCode: Int = 0) : ApiResult<Nothing>()
}

/** 成功时转换数据，失败原样透传。缓存层用它把裸列表包成可缓存的响应对象。 */
inline fun <T, R> ApiResult<T>.mapData(transform: (T) -> R): ApiResult<R> =
    when (this) {
        is ApiResult.Success -> ApiResult.Success(transform(data))
        is ApiResult.Error -> this
    }

/**
 * 网络层（规格 T1.1 / T1.3 / T1.4）。
 *
 * 关键点：
 *  - 恒带 User-Agent，否则 Cloudflare 直接 403（规格 §2 事实 #6）
 *  - token 走 Cookie 注入，服务端不认 Authorization / X-Token（§2 事实 #2）
 *  - 响应可能是 {success:...} 包装，也可能裸数组 / 裸对象，必须都支持（§6.5 / T1.4）
 */
class ApiClient(
    private val session: SessionStore,
    /** 复用全局 OkHttpClient，共享连接池（性能）。 */
    private val sharedClient: OkHttpClient? = null,
) {

    companion object {
        val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    }

    val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        explicitNulls = false
    }

    /**
     * OkHttpClient。
     *
     * 优先用 Application 提供的共享实例（共享连接池）；
     * 没有则自己建一个。
     */
    private val client: OkHttpClient = (sharedClient ?: OkHttpClient.Builder().build())
        .newBuilder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        // 响应 gzip 解压交给 OkHttp，减少传输量
        .addInterceptor { chain ->
            val builder = chain.request().newBuilder()
                .header("User-Agent", Config.USER_AGENT)
                .header("Accept", "application/json")
                // 不要手动设置 Accept-Encoding: gzip ——
                // OkHttp 只有在「自己」添加该头时才会透明解压响应体，
                // 手动设置会导致 body 保持 gzip 压缩字节，解析必然失败。
                session.cookieHeader()?.let { builder.header("Cookie", it) }
            chain.proceed(builder.build())
        }
        .build()

    /** 供 multipart 上传复用同一 OkHttp 实例（含 UA / Cookie 拦截器）。 */
    fun okhttp(): OkHttpClient = client

    // ---------- 核心请求方法 ----------

    suspend fun <T> get(path: String, query: Map<String, Any?> = emptyMap(), serializer: KSerializer<T>): ApiResult<T> =
        execute(path, "GET", query = query, body = null, serializer = serializer)

    suspend fun <T> post(path: String, body: Any? = null, serializer: KSerializer<T>): ApiResult<T> =
        execute(path, "POST", query = emptyMap(), body = body, serializer = serializer)

    suspend fun <T> post(
        path: String,
        body: Any?,
        query: Map<String, Any?>,
        serializer: KSerializer<T>,
    ): ApiResult<T> = execute(path, "POST", query = query, body = body, serializer = serializer)

    /**
     * 执行一次请求并解析。
     *
     * 解析策略（T1.4）：
     *  1. 先按目标类型反序列化
     *  2. 失败则尝试 {success,message} 包装，取 message 当错误
     *  3. 再失败则当裸值处理
     */
    private suspend fun <T> execute(
        path: String,
        method: String,
        query: Map<String, Any?>,
        body: Any?,
        serializer: KSerializer<T>,
    ): ApiResult<T> = withContext(Dispatchers.IO) {
        val url = buildString {
            append(Config.BASE_URL)
            if (!path.startsWith("/")) append("/")
            append(path)
            if (query.isNotEmpty()) {
                append("?")
                append(
                    query.entries
                        .filter { it.value != null }
                        .joinToString("&") { (k, v) ->
                            "$k=" + java.net.URLEncoder.encode(v.toString(), "UTF-8")
                        }
                )
            }
        }

        // GET / HEAD 不允许带 body（OkHttp HttpMethod.permitsRequestBody 为 false，
        // 带 body 会直接抛 IllegalArgumentException）。这里必须传 null。
        val reqBody = when {
            method.equals("GET", true) || method.equals("HEAD", true) -> null
            body == null -> "{}".toRequestBody(JSON_MEDIA)
            body is String -> body.toRequestBody(JSON_MEDIA)
            else -> json.encodeToString(kotlinx.serialization.json.JsonElement.serializer(), body.toJsonElement())
                .toRequestBody(JSON_MEDIA)
        }

        val request = try {
            Request.Builder()
                .url(url)
                .header("User-Agent", Config.USER_AGENT)
                .method(method, reqBody)
                .build()
        } catch (e: Exception) {
            return@withContext ApiResult.Error(e.message ?: "请求构造失败")
        }

        try {
            client.newCall(request).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                parse(text, resp.code, serializer)
            }
        } catch (e: IOException) {
            ApiResult.Error("网络连接失败，请检查网络后重试")
        } catch (e: Exception) {
            ApiResult.Error(e.message ?: "未知错误")
        }
    }

    private fun <T> parse(text: String, httpCode: Int, serializer: KSerializer<T>): ApiResult<T> {
        if (text.isBlank()) {
            return ApiResult.Error("服务器返回空响应", httpCode)
        }

        val root = runCatching { json.parseToJsonElement(text) }.getOrNull()
            ?: return ApiResult.Error("响应解析失败", httpCode)

        // 1) 业务失败优先判断 —— 服务端大量接口 HTTP 仍是 200 但 success=false。
        //    必须在反序列化之前拦下，否则 success=false 会被当成"成功的数据对象"。
        if (root is JsonObject) {
            val success = (root["success"] as? JsonPrimitive)?.content?.toBooleanStrictOrNull()
            if (success == false) {
                val message = (root["message"] as? JsonPrimitive)?.content
                return ApiResult.Error(message ?: "操作失败", httpCode)
            }
        }

        // 2) 正常反序列化
        runCatching { json.decodeFromString(serializer, text) }
            .onFailure { e ->
                android.util.Log.w("OmdshApi", "解析失败: ${e.message}")
            }
            .getOrNull()?.let {
            return ApiResult.Success(it)
        }

        // 3) 兜底错误
        return ApiResult.Error("响应解析失败", httpCode)
    }

    /** 任意对象转 JsonElement（用于统一序列化 body）。 */
    private fun Any.toJsonElement(): JsonElement = when (this) {
        is JsonElement -> this
        is String -> JsonPrimitive(this)
        is Int -> JsonPrimitive(this)
        is Long -> JsonPrimitive(this)
        is Boolean -> JsonPrimitive(this)
        is Double -> JsonPrimitive(this)
        is Map<*, *> -> buildJsonObject {
            for ((k, v) in this@toJsonElement) {
                if (k is String && v != null) put(k, v.toJsonElement())
            }
        }
        is List<*> -> kotlinx.serialization.json.buildJsonArray {
            for (v in this@toJsonElement) if (v != null) add(v.toJsonElement())
        }
        else -> JsonPrimitive(toString())
    }


    /**
     * 拉取「可能是裸数组」的列表接口（§6.5 / T1.4）。
     *
     * 实测 /api/member/hot 返回裸数组，而 /api/go/list 返回 {success,list} 包装。
     * 这里先按裸数组解析，失败再退到 {list:[...]} 包装。
     */
    suspend fun <T> getList(
        path: String,
        query: Map<String, Any?> = emptyMap(),
        elementSerializer: KSerializer<T>,
    ): ApiResult<List<T>> = withContext(Dispatchers.IO) {
        val url = buildString {
            append(Config.BASE_URL)
            if (!path.startsWith("/")) append("/")
            append(path)
            if (query.isNotEmpty()) {
                append("?")
                append(
                    query.entries.filter { it.value != null }
                        .joinToString("&") { (k, v) ->
                            "$k=" + java.net.URLEncoder.encode(v.toString(), "UTF-8")
                        }
                )
            }
        }
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", Config.USER_AGENT)
            .header("Accept", "application/json")
            .get()
            .build()
        try {
            client.newCall(request).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                parseList(text, resp.code, elementSerializer)
            }
        } catch (e: IOException) {
            ApiResult.Error("网络连接失败，请检查网络后重试")
        } catch (e: Exception) {
            ApiResult.Error(e.message ?: "未知错误")
        }
    }

    private fun <T> parseList(text: String, httpCode: Int, elementSerializer: KSerializer<T>): ApiResult<List<T>> {
        if (text.isBlank()) return ApiResult.Error("服务器返回空响应", httpCode)
        // 1) 裸数组
        runCatching {
            json.decodeFromString(ListSerializer(elementSerializer), text)
        }.getOrNull()?.let { return ApiResult.Success(it) }
        // 2) {list:[...]} 包装
        runCatching {
            val el = json.parseToJsonElement(text)
            if (el is JsonObject) {
                val success = (el["success"] as? JsonPrimitive)?.jsonPrimitive?.content?.toBooleanStrictOrNull()
                val message = (el["message"] as? JsonPrimitive)?.jsonPrimitive?.content
                val listEl = el["list"]
                if (listEl != null && listEl !is JsonNull) {
                    val arr = json.decodeFromJsonElement(ListSerializer(elementSerializer), listEl)
                    return ApiResult.Success(arr)
                }
                if (success == false) return ApiResult.Error(message ?: "操作失败", httpCode)
            }
        }
        return ApiResult.Error("响应解析失败", httpCode)
    }

    /** 构造 JSON body 的便捷方法。 */
    fun jsonBody(vararg pairs: Pair<String, Any?>): JsonObject =
        buildJsonObject {
            for ((k, v) in pairs) if (v != null) put(k, v.toJsonElement())
        }
}
