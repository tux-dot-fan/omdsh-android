package com.omdsh.app.data.remote

import com.omdsh.app.data.model.UserCandidate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 用户候选搜索（@提及 / 私信选人）。
 *
 * ⚠️ 服务端没有用户搜索接口（实测 2026-12-06，详见 UserCandidate.kt 注释）。
 * 客户端只能用现有接口拼装候选：
 *
 *  1. GET /api/member/hot —— 热门用户，作为保底候选
 *  2. POST /api/post/list?key=xxx —— 帖子搜索结果里的 posts[].author，聚合去重
 *  3. POST /api/member/{username} —— 精确匹配用户名时直接命中
 *
 * 匹配策略：
 *  - 输入为空 → 返回热门用户
 *  - 输入非空 → 热门用户里做前缀/包含过滤 + 帖子作者聚合 + 精确查用户，
 *    三路合并去重后返回
 */
class UserSearchService(private val api: OmdshApi) {

    /**
     * 搜索候选用户。
     *
     * @param keyword 用户名关键词，空串表示只要热门用户
     */
    suspend fun search(keyword: String): List<UserCandidate> = withContext(Dispatchers.IO) {
        val kw = keyword.trim()
        val result = LinkedHashMap<String, UserCandidate>()

        // 1) 热门用户（保底候选）
        when (val hot = api.hotUsers()) {
            is ApiResult.Success -> {
                for (u in hot.data) {
                    if (u.username.isBlank()) continue
                    val match = kw.isEmpty() || u.username.contains(kw, ignoreCase = true)
                    if (match) {
                        result.putIfAbsent(
                            u.username.lowercase(),
                            UserCandidate(
                                uid = u.uid,
                                username = u.username,
                                avatarUrl = u.avatarUrl,
                                headImg = u.headImg,
                                points = u.points,
                            ),
                        )
                    }
                }
            }
            is ApiResult.Error -> Unit // 保底数据拿不到就靠后两路
        }

        if (kw.isEmpty()) {
            return@withContext result.values.toList()
        }

        // 2) 帖子搜索结果里的作者（能挖出热门列表之外的用户）
        when (val posts = api.postList(page = 1, size = 30, key = kw)) {
            is ApiResult.Success -> {
                for (p in posts.data.posts) {
                    val a = p.author
                    if (a.username.isBlank()) continue
                    if (!a.username.contains(kw, ignoreCase = true)) continue
                    result.putIfAbsent(
                        a.username.lowercase(),
                        UserCandidate(
                            uid = a.uid,
                            username = a.username,
                            avatarUrl = a.avatarUrl,
                            headImg = a.headImg,
                        ),
                    )
                }
            }
            is ApiResult.Error -> Unit
        }

        // 3) 精确查用户名（命中就直接放第一位）
        when (val exact = api.userProfile(kw)) {
            is ApiResult.Success -> {
                val u = exact.data
                if (u.username.isNotBlank()) {
                    result.remove(u.username.lowercase())
                    result[u.username.lowercase()] = UserCandidate(
                        uid = u.uid,
                        username = u.username,
                        avatarUrl = u.avatarUrl,
                        headImg = u.headImg,
                    )
                }
            }
            is ApiResult.Error -> Unit
        }

        result.values.toList()
    }
}
