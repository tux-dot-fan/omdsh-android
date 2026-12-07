# omdsh Android UI 视觉审查报告

> 审查方式：vision_analyze 因区域限制（403 "This model is not available in your region"）无法看图，
> 因此本报告基于**实际渲染源码**（Theme.kt / Common.kt / PostListScreen / TagsScreen /
> MessagesHomeScreen / NotificationScreen / ProfileScreen / NavGraph）逐条反推，
> 每条都带文件 + 行号 + 可直接落地的 Compose 改法。

---

## 全局问题（跨页面，影响面最大）

### G1. 字号层级断裂：标题 16sp 与正文 16sp 同号
- 位置：`Theme.kt:174-197`（titleMedium=16sp、bodyLarge=16sp）、`PostListScreen.kt:285`（标题用 titleMedium）
- 问题：帖子标题用 `titleMedium`(16sp) + `bodyLarge`(16sp) 是同一字号，标题只有靠 SemiBold 区分，
  视觉上「标题」和「正文」同重，字号层级形同虚设，一屏扫读时没有视觉锚点。
- 改法：
  - 帖子标题用 `MaterialTheme.typography.titleLarge`（20sp/SemiBold/行高 26），
    `maxLines = 2`，`lineHeight = 26.sp`；或新增 `OmdshTypography` 自定义 `postTitle`
    （17.sp / SemiBold / lineHeight 24.sp / letterSpacing 0.sp）。
  - 列表摘要用 `bodyMedium`(14sp)，元数据用 `labelMedium`(12sp) —— 现在元数据 12sp、
    作者 12sp SemiBold 三者字号太近，需要拉开：`labelSmall` 11sp 只给时间，12sp 给浏览量。

### G2. 主色出现三套，页面之间不统一
- 位置：`Theme.kt:52-60`（primary #0369A1、secondary #4FC9C5、tertiary #0C4A6E）
  + `NavGraph.kt:143-149`（selectedIconColor = onPrimaryContainer、indicatorColor = primaryContainer）
  + `Common.kt:126`（AvatarFallback 纯灰）
- 问题：
  - 底部导航选中态用的是 `onPrimaryContainer`（深藏青 #0C4A6E）而不是 `primary`(#0369A1)，
    和 FAB、按钮的蓝不是一个色相，看起来像两套设计。
  - secondary = #4FC9C5 青绿，Material3 里 secondary 用于「选中/强调」语义，
    但代码里只用在置顶图标和 Whatshot 图标上，色彩资产浪费。
- 改法：
  - 统一为「一个主蓝 + 一个青绿点缀」：
    `primary = #0369A1`、`secondary = #0E7490`(深青) 或保留 #4FC9C5 但只用于图标点缀，
    绝不用作背景/文字色（#4FC9C5 在白底上对比度仅 ~2.0:1，文字不可用）。
  - NavGraph 选中态改为 `selectedIconColor = MaterialTheme.colorScheme.primary`、
    `selectedTextColor = MaterialTheme.colorScheme.primary`，
    `indicatorColor = primaryContainer` 保留（浅青底 + 蓝图标最协调）。

### G3. 全局留白偏小、行高偏紧，中文长文本容易糊成一片
- 位置：`PostListScreen.kt:242`（padding 16/12）、`ProfileScreen.kt:369`（16/10）
- 问题：行内 padding 10-12dp，正文 lineHeight 20sp 对中文偏挤；一屏只能看到 4-5 条列表，密度感强但可读性差。
- 改法：
  - 列表行 `padding(horizontal = 16.dp, vertical = 14.dp)`；头像 40→44dp，`Spacer` 12→14dp。
  - `bodyMedium` lineHeight 20→22sp，`bodySmall` 18→20sp。

### G4. 分隔线太弱、且没有内缩
- 位置：`PostListScreen.kt:205-208`（`HorizontalDivider(thickness = 0.5.dp)`，从 x=0 通铺）
- 问题：0.5dp 在 2x/3x 屏上会渲染成 1px 甚至消失；而且分隔线通铺全宽、紧贴屏幕左右边缘，
  没有 16dp 内缩，与「16dp 内容边距」的栅格冲突，视觉上像网页 table border。
- 改法：
  ```kotlin
  HorizontalDivider(
      thickness = 1.dp,
      color = MaterialTheme.colorScheme.outlineVariant, // #EBEEF2
      modifier = Modifier.padding(start = 16.dp, end = 16.dp),
  )
  ```
  或直接用 `ListItem` 的 `HorizontalDivider` 规范：`DividerDefaults.Thickness`。

### G5. Avatar fallback 是纯灰，与品牌色无关
- 位置：`Common.kt:75-80`、`Theme.kt:129-130`（AvatarFallback #E2E8F0 / text #64748B）
- 问题：全站头像底色是中性灰，一屏几十个灰圆点，品牌青蓝完全缺席；这是「很丑」观感的主要来源之一。
- 改法：按 username 哈希从品牌色盘取色（不是随机色，是**从固定品牌色盘**里稳定取）：
  ```kotlin
  private val BrandAvatarBg = listOf(
      Color(0xFFE0F2FE), Color(0xFFCCFBF1), Color(0xFFDBEAFE),
      Color(0xFFE0E7FF), Color(0xFFFEF3C7),
  )
  val bg = BrandAvatarBg[(username.hashCode().absoluteValue) % BrandAvatarBg.size]
  ```
  文字色用对应的深色（#0C4A6E / #115E59），保证 4.5:1 对比。

### G6. TagChip 太小太素，几乎看不见
- 位置：`Common.kt:116-134`（padding h6/v2，labelMedium 12sp，圆角 6dp，bg #F1F5F9，text #4B5563）
- 问题：12sp + 2dp 垂直内边距 = 视觉高度仅 ~18dp，低于 Material 最小可点击 48dp/2 的舒适值，
  且 #F1F5F9 底 vs #F8FAFC 页面背景几乎同色，chip 边界看不清。
- 改法：
  - 改为 `Surface(shape = RoundedCornerShape(6.dp), color = primaryContainer)` 或保留灰底但把底色改深一档 `#E2E8F0`、文字改 `#334155`。
  - 内边距 `horizontal = 8.dp, vertical = 3.dp`，字号 labelMedium 12sp → 保留，但加 `border = BorderStroke(0.5.dp, outline)`。
  - 用 M3 原生 `AssistChip`/`SuggestionChip`（自带 32dp 最小高度和描边）替换手写 chip。

### G7. 底部导航选中态是"色块"而非"线"
- 位置：`NavGraph.kt:143-149`
- 问题：`indicatorColor = primaryContainer` 会画一个 64x32 的浅色圆角矩形，选中时下方大色块，
  和上方扁平列表风格冲突，四个 tab 视觉噪音大。
- 改法：
  ```kotlin
  NavigationBar(tonalElevation = 0.dp, containerColor = MaterialTheme.colorScheme.surface)
  NavigationBarItemDefaults.colors(
      indicatorColor = Color.Transparent,          // 去掉大色块
      selectedIconColor = MaterialTheme.colorScheme.primary,
      selectedTextColor = MaterialTheme.colorScheme.primary,
      unselectedIconColor = OmdshExtraColors.current.MetaFaint,
  )
  ```
  并给 NavigationBar 加 `Modifier.drawBehind { drawLine(primary, top = 0f, ...) }` 或 `HorizontalDivider` 做顶部 1dp 描边。

---

## 01 首页帖子列表（PostListScreen.kt）

| # | 缺陷 | 位置 | Compose 改法 |
|---|------|------|-------------|
| 1.1 | 搜索框是 M3 OutlinedTextField 直角边框 + "搜索"文字按钮挤在 trailingIcon 里，和 M3 默认 56dp 高度一起占掉 ~72dp 垂直空间，列表首屏被推下去 | `PostListScreen.kt:133-159` | 换成 M3 `SearchBar`/`SearchBarField`（DockedSearchBar），高度 48dp，`shape = RoundedCornerShape(24.dp)`；或保留 OutlinedTextField 但设 `shape = RoundedCornerShape(24.dp)`、去掉 trailingIcon 文字改用 IconButton |
| 1.2 | 搜索框有边框，下面 ScrollableTabRow 又有 1dp 指示线，两条横线叠在一起，页面顶部出现"双横线" | `:133` + `:163-181` | 搜索框改为 `filled` 样式无边框（`OutlinedTextFieldDefaults` 设 `unfocusedBorderColor = Color.Transparent`, `focusedBorderColor = primary`），或直接用 `SearchBar` 无底框；并给 TabRow `containerColor = background` 已做，还需 `divider = {}` |
| 1.3 | TabRow 的 tab 用 `labelLarge`(14sp) 无区分度，选中态只有一条 2dp 指示线，中文标签多时挤 | `:169-181` | Tab 文字：选中 `titleSmall`(14sp/SemiBold)+`primary`，未选中 `labelLarge`+`onSurfaceVariant`；`edgePadding` 12→16dp 保持和内容边距一致 |
| 1.4 | 帖子标题 16sp 与正文同号（见 G1）；`maxLines=2` 但没有 `lineHeight` 收紧，中文两行标题撑高列表 | `:283-292` | `style = MaterialTheme.typography.titleLarge.copy(lineHeight = 26.sp)` 或自建 17sp/24sp |
| 1.5 | 置顶/锁图标用 `Box(size 18dp)` + `Icon(size 13dp)`，图标在 18dp 槽里 `ContentAlignment.CenterStart`，视觉上贴左边且偏小，不像"徽标" | `:260-279` | 改用 `Modifier.size(16.dp)` + `Icon(14.dp)` + `Center`，或换成 12dp 的 `Icons.Filled.PushPin`；pin 图标 tint 用 `secondary`，lock 用 `onSurfaceVariant` |
| 1.6 | 元数据行用 `FlowRow`，导致不同帖子元数据项换行位置不同，行高在 1 行/2 行之间跳动，列表参差不齐 | `:298-318` | 列表场景放弃 FlowRow，改用固定 `Row`：`CategoryChip` + 作者 + `·` + 浏览量 + `·` + 时间，用 `Text` 拼成一段（中文社区网站就是这么做的），`maxLines=1, overflow=Ellipsis`；或把浏览量/时间移到底部第二行固定位置 |
| 1.7 | 元数据项之间没有分隔符，chip / 作者 / 👁123 / 时间 全靠 8dp 间距区分，一眼看是一坨 | `:298-318` | 在 chip 与作者之间插入 `Text("·", color = MetaFaint)`，或者整体改 `Row(horizontalArrangement = spacedBy(6.dp))` 且每个 MetaItem 内 icon 改 12dp |
| 1.8 | 右侧 `CountBadge` 是灰底圆角块，且**只有回复数 > 0 才显示**，列表右侧会随机出现/消失一个块，右侧边缘参差 | `:322-328` | 始终渲染（0 也显示，用 `MetaFaint` 色）以保证右列对齐；样式改为纯文字 + 图标（无底色）：`Icon(14dp, MetaFaint) + Text("12", labelMedium, MetaText)` |
| 1.9 | FAB 用 M3 默认 `FloatingActionButton`（16dp 圆角 + elevation 3dp 阴影），在扁平列表上很突兀，且被搜索框/Tab 挤住 | `:118-128` | 换成 `SmallFloatingActionButton` 或 `ExtendedFloatingActionButton`，`shape = RoundedCornerShape(16.dp)`，`containerColor = primary`，`elevation = FloatingActionButtonDefaults.elevation(0.dp,0.dp,0.dp,0.dp)`（扁平化）；`Modifier.padding(bottom = 8.dp)` |
| 1.10 | 顶栏标题 "Oh My DSH" 用 M3 默认 `titleLarge`(20sp/Bold)，但 `TopAppBar` 默认容器色被覆盖成 `background`（#F8FAFC），和页面同色 = 没有顶栏感 | `:112-115` | `containerColor = MaterialTheme.colorScheme.surface`，底栏再加 `HorizontalDivider(1.dp, outlineVariant)`，让顶栏有边界 |
| 1.11 | 列表刷新时 `LinearProgressIndicator` 直接贴在 TabRow 下方，无高度约束会占 4dp，突兀 | `:196-201` | 改成顶部 2dp 细线 `LinearProgressIndicator(height = 2.dp)`，并 `Modifier.padding(horizontal = 16.dp)`；或用 `pullToRefresh` 的 M3 API |

---

## 02 标签页（TagsScreen.kt）

| # | 缺陷 | 位置 | Compose 改法 |
|---|------|------|-------------|
| 2.1 | **只有 2 个内容项的页面却用了整屏 TopAppBar + 分组标题**，留白巨大、密度极低，看起来像"没加载出来" | `:83-89` | 去掉 TopAppBar，改用 `LargeTopAppBar` 或直接把 `SectionHeader("全部分类")` 放在列表顶部做标题（`item { Text("标签", headlineSmall, bold, padding 16/12) }`），省下 56dp |
| 2.2 | 标签行没有图标色块（对比消息页有 40dp 图标底板），两页风格不一致 | `:132-182` | 给 TagRow 加 36dp `Surface(shape = RoundedCornerShape(10.dp), color = primaryContainer)` 放 `Icons.Outlined.Label`(18dp, onPrimaryContainer)，右对齐补上 |
| 2.3 | 标签名 `"#" + tag.name.ifBlank { tag.enName }` 优先级是对的（`ifBlank` 绑定更紧），但语义易错：当 `tag.name` 非空却**含空白字符**时（如 `" "`），会显示成孤零零的 `#`；且中文名与 `enName` 混用，同一标签在不同接口下显示不同 | `:144` | 提取成函数 `fun tagLabel(t: Tag) = "#" + t.name.trim().ifBlank { t.enName.trim() }`，全 App 统一调用 |
| 2.4 | 标签计数 `${tag.count}` 是裸数字，没有单位（"12" 是什么意思？帖子数？），且用 `labelMedium` 12sp `MetaFaint` 太弱 | `:169-173` | `Text("${tag.count} 帖", labelMedium, MetaText)`；或做成 `CountBadge` 小徽标 |
| 2.5 | 箭头图标用 `Modifier.height(18.dp)` 而非 `size(18.dp)`，宽度没约束 → 箭头按 24dp 默认宽度撑开，右侧留白不均 | `:175-180` | 改成 `Modifier.size(18.dp)` |
| 2.6 | 热门用户行的积分 `"${u.points} 积分"` 与用户名之间靠 weight 撑开，但没有分隔线区分两个分组，分组之间只有 20dp 空白 | `:115-124` | 在「热门用户」SectionHeader 上方加 `HorizontalDivider(1.dp, outlineVariant, padding(horizontal=16.dp))`，让分组结构清晰 |
| 2.7 | 热门用户与标签行垂直内边距不一致（12dp vs 8dp），列表节奏不齐 | `:138` vs `:192` | 统一 10dp；头像 36dp 与列表页 40dp 不一致 → 统一 40dp |
| 2.8 | 用户名用 `bodyLarge`(16sp)，标签名用 `titleSmall`(14sp)，"用户名比分类名更重"，主次颠倒 | `:203` | 用户名用 `titleSmall`+SemiBold；或标签名提到 `titleMedium` |
| 2.9 | Whatshot 图标用 `Modifier.height(14.dp)`（同 2.5 问题），且 tint 用 `secondary`=#4FC9C5 青绿，白底上几乎看不见 | `:150-155` | `Modifier.size(14.dp)`，tint 改 `error`(#DC2626) 或 `Warning`(#F9A825)，保持"热门=暖色"语义 |

---

## 03 消息/通知页（MessagesHomeScreen.kt / NotificationScreen.kt）

| # | 缺陷 | 位置 | Compose 改法 |
|---|------|------|-------------|
| 3.1 | 消息入口页只有 2 行内容，却占用整个 TopAppBar(56dp) + 状态栏 inset(24dp)，首屏有效内容 < 30% | `MessagesHomeScreen.kt:59-65` | 去掉 TopAppBar，用列表内 `Text("消息", headlineSmall/Bold, padding(start=16,top=16,bottom=8))`；或把两个入口做成 `ListItem` + `SectionHeader` |
| 3.2 | 两个入口行之间**没有分隔线**，两块内容糊在一起 | `:93-106` | 中间插 `HorizontalDivider(1.dp, outlineVariant, modifier = Modifier.padding(start = 70.dp))` —— start=16+40+14，正好对齐文字左边界（这是 Material 的标准做法） |
| 3.3 | 图标底板 `Surface(size 40dp, RoundedCornerShape(12dp), primaryContainer)` 是唯一有圆角色块的元素，与全站扁平风格割裂 | `:126-139` | 保持但圆角改 10dp、色改 `secondaryContainer`(#CCFBF1) 配 `onSecondaryContainer`，形成"青绿点缀"；或改成 36dp 圆 CircleShape |
| 3.4 | 标题 `titleMedium`(16sp) / 副标题 `bodySmall`(13sp)，字号差只有 3sp，主次层级弱 | `:142-152` | 标题 `titleSmall`(14sp/SemiBold)，副标题 `bodyMedium`(14sp) 用 MetaText —— 层级更清晰；或标题 16sp + 副标题 12sp 拉开到 4sp 差 |
| 3.5 | 登录提示卡用 `primaryContainer` 整块浅青 + `shapes.medium`(12dp)，与页面其它元素都不圆角一致，且没有图标 | `MessagesHomeScreen.kt:71-92` | 加 40dp 图标底板（`Icons.Outlined.Person`）；圆角改 `shapes.large`(16dp)；文案改为"登录以接收通知与私信" |
| 3.6 | 通知行（NotificationScreen）头像 36dp，与消息页 40dp、首页 40dp 不统一 | `NotificationScreen.kt:140-144` | 统一 40dp |
| 3.7 | 通知行**没有分隔线**，多条通知之间完全靠空白分隔，长列表难扫读 | `NotificationScreen.kt:113-117` | items 之间加 `HorizontalDivider(1.dp, outlineVariant, start = 62.dp)`（16+36+10） |
| 3.8 | "未读"标签用 `primaryContainer` 底 + 深藏青字，且**有未读的消息没有视觉突出**（整行不加粗/不加圆点） | `:168-181` | 未读整行用 `surfaceVariant`(#F1F5F9) 背景 + 左侧 3dp `primary` 竖条（`Modifier.drawBehind`），比小标签有效；标签文字改 "新" 或直接去掉 |
| 3.9 | 通知行时间用 `labelSmall`(11sp) `onSurfaceVariant`，而正文 `bodyMedium`(14sp)，字号差过大且时间颜色偏淡 | `:154-158` | 时间改 `labelMedium`(12sp) + `MetaFaint` |
| 3.10 | 通知内容 `stripHtml` 后用纯文本，用户名和正文混在一起，没有"谁说了什么"的结构感 | `:161-167` | 内容拆成 `Text("评论了你的帖子：", bodyMedium, onSurfaceVariant)` + `Text(msg.content, bodyMedium, onSurface)` 两行 |

---

## 04 我的页面（ProfileScreen.kt）

| # | 缺陷 | 位置 | Compose 改法 |
|---|------|------|-------------|
| 4.1 | 头像 60dp、用户名 `titleMedium`(16sp) —— 个人主页最大元素（头像）应该配更大的名字（20-22sp），现在 60dp 头像配 16sp 字，头重字轻 | `:171-182` | 用户名用 `titleLarge`(20sp/Bold)；副标题 `bodySmall` → `bodyMedium`(14sp, onSurfaceVariant)；签名 `bodySmall` → `bodyMedium` |
| 4.2 | "Lv1 · USER" 直接把内部枚举 `USER` 暴露给用户，且和签名同为 `bodySmall` 13sp，颜色不同但权重相同，看不出主次 | `:183-196` | 角色映射中文："Lv1 · 管理员/用户"；等级用 `primary` 色 + `bodyMedium`，签名用 `bodySmall`+`onSurfaceVariant`，并加 `maxLines = 1` |
| 4.3 | 统计条 `clip(shapes.medium) + background(surface)` —— 白底卡片浮在 #F8FAFC 背景上但**没有边框**，边界靠 1px 色差，几乎看不见；且圆角 12dp 与其它地方不一致 | `:203-215` | 加 `border = BorderStroke(1.dp, outlineVariant)`；或改成 4 列等宽 `Row(horizontalArrangement = SpaceEvenly)` 但每列之间加 1dp 竖分隔线（`VerticalDivider`）；padding vertical 12→14dp |
| 4.4 | 统计数字 `titleMedium`(16sp) SemiBold + 标签 `labelSmall`(11sp)，字号偏小，扫不出"我的数据" | `:339-352` | 数字用 `headlineSmall`(22sp/Bold)，标签 `labelMedium`(12sp)；数字下方 4dp 间距 |
| 4.5 | "每日签到"按钮是**满宽填充式**大按钮，和下方 Tab 内容挤在一起，且是页面最重的视觉元素（本应是次要操作） | `:237-252` | 改成 `OutlinedButton` + `Modifier.fillMaxWidth().height(44.dp)`，或做成小尺寸 `FilledTonalButton` 放在积分统计旁边；签到成功状态用 Success 色 chip |
| 4.6 | 满宽 `Button` 默认高度 40dp + 图标 18dp + `Spacer(8.dp)`，图标和文字基线不齐（Button 内部 Row 默认 CenterVertically 但视觉偏上） | `:239-251` | `Icon(Modifier.size(18.dp))` + `Spacer(Modifier.width(8.dp))` 保持，但按钮改 `shape = RoundedCornerShape(10.dp)`、`height = 44.dp` |
| 4.7 | `ScrollableTabRow` 放在统计卡下面，**没有 divider**，和统计白卡片边缘叠在一起，结构断裂 | `:256-269` | TabRow 上方加 `HorizontalDivider(1.dp, outlineVariant)`；`containerColor = background`（现在没设，默认 surface 白，和上方白卡连成一片） |
| 4.8 | Tab 只有 4 个却用 `ScrollableTabRow`（可滚动）—— 不必要，且指示条会因滚动位置错位 | `:257-258` | 换 `PrimaryTabRow` / `TabRow`（不可滚动），`edgePadding = 0.dp`，`divider = {}`，indicator 改 `TabIndicatorDefaults.primaryIndicator` 高度 2dp |
| 4.9 | 个人主页帖子行 `SimplePostRow` 无头像、无标签 chip、无分隔线，纯文字两行 —— 和首页 PostRow 视觉完全不同，同一 App 两套列表样式 | `:356-389` | 复用 `PostRow`（带头像 + chip），或至少加 `HorizontalDivider` + 左侧缩进 |
| 4.10 | 编辑按钮 `IconButton(Icons.Filled.Edit)` 24dp 默认图标、48dp 触控区，在行末形成一条密集的图标列，且没有分隔 | `:383-387` | 换成 `IconButton(modifier = Modifier.size(32.dp), contentPadding = 6.dp)` + `Icon(16.dp)`，tint `MetaFaint`；hover 才变 primary |
| 4.11 | 积分记录行的 +N 用 `primary` 蓝色（#0369A1），负数用 error 红 —— 但"积分增加"应该是成功绿 | `:319-327` | 正数用 `OmdshExtraColors.current.Success`(#2E7D32)，负数用 error |
| 4.12 | 积分记录的时间用 `labelSmall`(11sp)，比 reason 的 `bodyMedium`(14sp) 小 3sp 且颜色淡，信息几乎不可读 | `:313-317` | 时间改 `labelMedium`(12sp) + `MetaText` |
| 4.13 | 整个页面 profile header 与列表之间**没有分隔线**，白头像区直接过渡到 Tab | `:167-269` | header 底部加 `HorizontalDivider(1.dp, outlineVariant)` |
| 4.14 | `Arrangement.SpaceEvenly` 分隔 4 个统计格，但格子宽度不等（"积分"数字多位数时会挤压左边） | `:203-215` | 改成 `Row(Modifier.fillMaxWidth())` + 每个 StatCell `Modifier.weight(1f)`，保证四等分 |

---

## TOP 5 优先级改进清单

### 🥇 P0-1 · 建立统一的字号层级与间距规范（全局）
- 现状：标题 16sp = 正文 16sp，三级信息全挤在 11-13sp。
- 动作：
  1. `Theme.kt` 新增 `postTitle = TextStyle(17.sp, SemiBold, lineHeight 24.sp)`、
     `sectionTitle = TextStyle(13.sp, Medium, letterSpacing 0.6.sp)`（全大写/中文加字距做分组标签）。
  2. 全局正文 `bodyMedium` lineHeight 20→22sp；`bodySmall` 18→20sp。
  3. 列表行 padding vertical 12→14dp，列表项间加 `HorizontalDivider(1.dp, outlineVariant, start=16.dp)`。
- 收益：所有页面立刻从"糊成一片"变成"有节奏"，改动量最小、视觉提升最大。

### 🥈 P0-2 · 统一品牌色用法 + 修掉选中态配色错位
- 动作：
  1. `NavGraph.kt:144` `selectedIconColor` → `primary`，`selectedTextColor` → `primary`，
     `indicatorColor = Color.Transparent`（去掉大色块）。
  2. 底栏加顶部 1dp `HorizontalDivider`。
  3. `#4FC9C5` 只做图标点缀（如热门🔥、置顶📌），绝不作为文字色（对比度不足）；
     页面级强调统一用 `primary #0369A1` / `primaryContainer #E0F2FE`。
  4. 顶栏 `containerColor` 改 `surface`（白），与 `background`（灰白）区分，加底部分隔线。
- 收益：解决"不像一套 App"和"颜色很脏"。

### 🥉 P1-3 · 头像 fallback 品牌化（一次性改动，全站生效）
- 动作：`Common.kt` Avatar fallback 底色从纯灰 `#E2E8F0` 改为**从固定品牌色盘按 username 哈希稳定取色**
  （5 色：#E0F2FE/#CCFBF1/#DBEAFE/#E0E7FF/#FEF3C7），文字用对应深色。
  顺带把 `fontSize = size.value * 0.38f` 改为 40dp→16sp / 36dp→14sp 的稳定映射，避免 60dp 头像出 22.8sp 的奇怪字号。
- 收益：一屏几十个灰圆点 → 一屏有节奏的品牌色点，感知提升极强。

### 🏅 P1-4 · 首页列表行重构（元数据行 + 右侧计数）
- 动作：
  1. `MetaFlowRow` → 固定 `Row`，元数据用 `·` 分隔：`#标签 · 作者 · 123 次浏览 · 3小时前`，
     单行 ellipsis；不再换行，行高整齐。
  2. `CountBadge` 去掉灰底块，改为纯 `Icon(14dp)+Text`；**始终显示**（0 也显示）保证右列对齐。
  3. 标题 16→17/20sp，`maxLines=2`，`lineHeight=24.sp`。
  4. FAB 改 `SmallFloatingActionButton` + 0 elevation + 16dp 圆角。
  5. 搜索框改 `SearchBar`（48dp 高，24dp 全圆角），去掉边框双横线。
- 收益：首页密度感、扫读效率、视觉现代感一起提升。

### 🏅 P1-5 · 补齐"页面骨架"：分隔线 / 分组线 / 留白节奏
- 动作：
  1. 统一封装 `OmdshDivider()`：`1.dp` + `outlineVariant` + `start = 16.dp`（列表）/ `start = 70.dp`（带头像的入口列表）。
  2. TagsScreen / MessagesHomeScreen 去掉冗余 TopAppBar，改用列表内大标题（省 56dp），提密度。
  3. Notification 行加未读高亮（左侧 3dp primary 竖条 + surfaceVariant 底）。
  4. ProfileScreen：统计卡加 1dp 描边 + 四等分 + 数字 22sp；签到按钮改 OutlinedButton；
     TabRow 上方加 divider；编辑 IconButton 缩小到 32dp；积分正数改 Success 绿。
- 收益：所有页面从"内容漂浮"变成"有结构的应用界面"。

---

## 附：建议的最小改动文件清单

| 文件 | 关键改动 |
|---|---|
| `ui/theme/Theme.kt` | 新增 postTitle/sectionTitle 排版；lineHeight 调整；ExtraColors 增 AvatarBg 色盘 |
| `ui/components/Common.kt` | Avatar 品牌色 fallback；TagChip 改 8dp/3dp + 描边；新增 OmdshDivider；CountBadge 改无底样式 |
| `ui/screens/PostListScreen.kt` | 标题字号、MetaFlowRow→Row、CountBadge 常显、FAB 扁平化、搜索框改 SearchBar、Divider 内缩 |
| `ui/screens/TagsScreen.kt` | 去 TopAppBar、加图标底板、修 `"#" + tag.name.ifBlank` bug、Arrow 用 size()、计数加"帖" |
| `ui/screens/MessagesHomeScreen.kt` | 去 TopAppBar、加 Divider、图标底板改 secondaryContainer、字号层级 |
| `ui/screens/NotificationScreen.kt` | 加 Divider、未读高亮竖条、时间字号、头像 40dp |
| `ui/screens/ProfileScreen.kt` | 统计卡描边 + weight 等分 + 22sp 数字、签到改 Outlined、TabRow 加 divider、改用 TabRow、编辑按钮缩小、积分绿色 |
| `ui/NavGraph.kt` | 底部导航选中色改 primary、indicator 透明、底栏顶部 divider |
