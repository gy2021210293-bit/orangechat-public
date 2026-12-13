<div align="center">

<img src="docs/icon.png" alt="橘瓣" width="112" />

# 橘瓣 OrangeChat

**在原有 OrangeChat 基础上继续扩展的 Android AI 助手**

把记忆、主动交互、日常记录、插件和共同活动带进聊天。

简体中文 · [English](README_EN.md)

</div>

---

## 项目简介

本仓库基于 [OrangeChat](https://github.com/sue1231513/orangechat) 继续开发。OrangeChat 本身承接了 [RikkaHub](https://github.com/rikkahub/rikkahub) 的 Android AI 客户端基础；本分支保留多模型聊天和原有生活工具，并重点扩展本地记忆、图片记忆、陪伴上下文、健康与饮食记录、AI 电台、共同活动、插件运行时与自动化工作流。

## 相对原版 OrangeChat 的改动

### 1. 助手欲望状态与主动交互

- 扩展主动消息机制，加入独立的欲望状态、调度策略、后台唤醒和活动记录。
- 支持在聊天中管理助手的自主事项与接续念头；事项管理与后台唤醒调度分开处理。
- 主动消息、后台工具和插件能力提供相应的设置与授权控制。

### 2. 独立的本地记忆 V1 与图片记忆

- 新增本地记忆卡片、语义召回、时间线与关系视图、经历记录和每日整理能力；支持检查记忆来源与演变，并由用户审核整理提议。
- **图片记忆支持**：聊天与相关记录中的图片按内容建立统一索引，支持合批识别与语义召回，并在「图片记忆管理」中查看识别状态与管理索引。
- 本地记忆作为独立能力加入，与既有对话记忆及外部记忆配置并存。

### 3. 陪伴上下文与 StackChan 联动

- **动态环境感知与陪伴上下文**：支持按需开关前台应用与停留时长、屏幕亮灭与锁屏状态、耳机与媒体播放、手环健康数据、网络状态、位置、通知，以及系统日历近期日程。
- **日程节奏与事项配档**：可为系统日历事项配置回复节奏与关键词规则，以日程上下文的形式后置注入，并支持在设置页实时预览与诊断实际注入内容。
- **Stack-chan（CoreS3）桌面机器人联动**：可配置局域网设备地址与通信密钥，同步助手表情，并在开启「桌面观察」后拉取设备活动上下文。

### 4. 健康数据、生理周期与食记

- **健康数据**：在 Gadgetbridge 手环心率、步数、血氧、压力、睡眠统计之上，接入生理周期概览入口。
- **生理周期**：记录经期起止以及每日经量、痛经、身体症状、分泌物、情绪、性行为与备注；支持按历史记录自动或手动推算下次经期与排卵窗口、经前定时提醒、可选将周期摘要注入对话上下文，并提供 `get_period_data`、`record_period_data` 工具供助手查询和记录。
- **食记**：记录每日餐食及热量、蛋白质、碳水、脂肪、膳食纤维，结合个人身体参数与手环活动消耗自动计算每日 BMR/TDEE 营养目标并追踪进度；支持拍照或引用当天聊天图片交由后台 AI 识别记餐，支持 5 星餐馆与餐食口感评分，并提供 `record_diet`、`get_diet_records`、`delete_diet_record`、`query_food_ratings` 工具。

### 5. AI 电台与灵动乐坊（Studio）

- 助手可自主选题、写稿，并通过 `generate_radio_audio` 提交节目，由后台任务（`RadioRecordingWorker`）合成语音并录制；聊天中以录音卡片展示进度与成品。
- `query_radio_history` 可跨栏目查询已录节目和听众评价，用于避免重复选题；`search_radio_music` 可搜索网易云歌曲，为节目挑选配乐。
- 脚本支持在正文中引用图片，由 `RadioScriptImageParser` 解析并随节目展示。
- **灵动乐坊**：助手用 ABC 记谱法创作乐谱并保存到本地曲库，可看谱、后台演奏并导出 WAV 音频；内置 `pocket-melody`、`sleep-audio` 插件，采样音源见插件目录下的 `SOUND_SOURCES.md` 与 `licenses/`。
- 新增 Fish Audio TTS 提供方。
- 电台与灵动乐坊现均为 Jetpack Compose 原生页面，可从 Studio 页或聊天抽屉进入（其中灵动乐坊正面的五线谱渲染与离线音频合成为内嵌 WebView）。

### 6. 共同听歌、一起刷小红书与分享内容读取

- **网易云音乐共听与每日推荐**：可在应用内管理播放会话、查看歌单与每日推荐歌曲，并向聊天提供当前播放信息。
- **一起刷小红书与任意分享链接解析**：支持在应用内与 AI 一起刷小红书，以及解析并发送任意外部分享链接（含网页、小红书笔记等），提取正文与图片等内容供助手理解。
- 分享图片按当前模型的输入能力处理；不支持图片的模型仍可使用文本内容。

### 7. 聊天发图与 UI 磨砂玻璃美化

- **AI 发送图片**：助手可通过 `send_image` 工具把小红书浏览或记忆库中已有的图片发送到聊天中展示。
- **磨砂玻璃与界面美化**：引入基于 Haze 的实时背景模糊与磨砂玻璃材质（聊天界面的毛玻璃卡片、顶部折叠栏、壁纸模糊背景与页面骨架），优化图片裁剪与本地表情包目录，聊天抽屉应用宫格支持拖拽排序。

### 8. 朝暮笺、书桌日历与 AISay

- **朝暮笺**：习惯打卡、待办与生活足迹（如洗头、换床单）及连续打卡统计，助手可通过 `get_daily_checkin` 只读查询，不能代为修改。
- **书桌日历**：按日查看事件与日记，支持日历笔记；`DeskCalendarDiaryGenerator` 可生成当日日记。创意灵感来自早期的手账页，现有代码为独立实现。
- **AISay 与跳屏**：新增 AISay 论坛轮询唤醒设置页与系统通知；对话中支持 `[JUMP]` 标签返回聊天界面。

### 9. 见闻池

- 按设置的关键词和主动反馈，定期采集并筛选搜索结果，整理成附带事实依据的见闻，在聊天中以事项形式展示，点击打开见闻池。
- 带来源、批次与时间记录，支持去重、轮换探索方向和过期清理；采集用独立配置的筛选模型。
- 真机后台行为与真实模型效果仍以设备验收为准。

### 10. 插件运行时与宿主协作

- 完善 QuickJS 插件沙箱、插件工具注册、配置项、权限声明与生命周期管理。
- 扩展声明式原生 UI 和 WebView 页面能力，支持插件定时任务、通知及 AI 唤醒等宿主动作。
- 加强插件与当前聊天会话的衔接；支持符合模型能力的图片附件输入。

### 11. 自动化工作流与工作区增强

- **自动化工作流**：增加可配置触发器、后台执行与唤醒流程，支持按计划或设备事件触发，并加入执行去重、状态记录和恢复处理。
- **工作区增强**：工作区终端会话管理、后台命令、存储挂载、HTML 预览、文本编辑器与后台任务面板；聊天内增加工作区代理卡片，以及按忽略规则补全文件路径。

### 12. 模型兼容性与基础体验

- 持续修正 OpenAI、Google、Anthropic 等接口的流式响应、多模态内容、思考签名与工具调用兼容性。
- 改进 MCP 工具调用时的 OAuth 令牌刷新与连接恢复。
- 新增按请求记录 token 用量与统计、本地备份与事务恢复（`LocalBackup` / `LocalRestoreTransaction`），数据库迁移推进到 v64 并保留各版本 schema。

### 13. 提示词前缀缓存（Prefix Cache）深度优化

为了充分利用主流大模型服务商（如 Anthropic Claude、DeepSeek、OpenAI、Google Gemini 等）的**前缀缓存（Prefix Caching）**机制，大幅降低 API 调用费用并显著降低响应延迟，本项目对提示词的组装架构进行了彻底重构，遵循**“稳定的内容放在前面，容易变化的放在后面”**的核心原则。

#### 1. 纯净稳定前缀（System Prompt）
- 抽离出统一的 `SystemPromptBuilder`，将助手人设（Persona）、代码块规则、工具声明、静态插件能力以及系统交互策略（跳过回复、屏幕跳转、分气泡、心声等）统一收敛。
- 普通聊天、主动消息触发与工作流唤醒 100% 共享完全一致的稳定 System Prompt 前缀，确保前缀 Token 字节级完全一致，最大化跨场景与跨轮次复用。

#### 2. 动态记忆与环境上下文彻底后置（Tail Injection）
在原版橘瓣中，向量记忆召回和动态环境信息被直接混入 System Prompt，导致每轮对话的 System Prompt 文本频繁变动，彻底破坏了前缀缓存。

本项目将所有动态、易变内容全部**移出 System Prompt**，统一设计为**后置插入在所有历史对话之后、当前用户消息之前**：
- **自研本地记忆 V1 动态检索召回（Local Memory Recall）**：随用户当前发言动态召回的相关记忆卡片与稳定自我画像，后置注入在当前轮次前端；
- **系统工具动态环境与陪伴上下文（Dynamic Context）**：当前设备状态、前台应用变化、耳机媒体、系统日历配档及桌面观察等；
- **时间间隔提醒与插件动态上下文**：超过设定间隔的时效标记与插件实时数据。

> **💡 核心收益**：即使动态记忆卡片和设备环境每轮都在变化，也**绝不会破坏前面成千上万 Token 的 System Prompt 与多轮历史对话缓存**！庞大的前序上下文始终稳稳命中缓存，动态变化仅影响末尾极少数 Token，以极小代价完美兼顾了“时效感知、动态记忆”与“超高缓存命中”。

#### 3. 完整 Prompt 组装结构图

```text
┌────────────────────────────────────────────────────────┐
│ 1. [System] 纯净且绝对稳定的前缀 (System Prompt Prefix) │  <- 跨轮次、跨场景 100% 稳定命中
│    - 角色人设 (Persona)                                │
│    - 代码块规则与工具定义 (Tools)                      │
│    - 静态插件能力与交互策略 (Policies)                 │
│    - 本地记忆 V1 策略规范 (视角、命名等固定规则)        │
├────────────────────────────────────────────────────────┤
│ 2. [History] 递增的纯净对话历史序列                    │  <- 随多轮对话自然追加，前序轮次全部命中
│    - [User 1] -> [Assistant 1]                         │
│    - [User 2] -> [Assistant 2]                         │
│    - ...                                               │
├────────────────────────────────────────────────────────┤
│ 3. [Tail] 当前轮次动态注入区 (后置于历史之后、当前发言之前) │  <- 仅影响末尾极少数 Token
│    ★ 本地记忆 V1 检索召回 (按当前话题动态检索的卡片)    │
│    - 系统工具动态环境 / 日程与桌面观察                 │
│    - 插件动态上下文 / 助手心境与后台唤醒进展            │
│    - 时间间隔提醒标记 (Time Reminder)                  │
├────────────────────────────────────────────────────────┤
│ 4. [Current User] 当前轮次用户输入                     │
│    - 当前用户最新发送的一句话/多模态输入                │
└────────────────────────────────────────────────────────┘
```

#### 4. 关键注意事项
- **严禁开启原版自带的向量缓存 / 向量记忆**：
  原版自带的向量记忆会在每轮生成时根据输入去检索向量库，并**直接拼在最前面的 System Prompt 中**，导致提示词前缀每轮都发生剧烈跳变，**前缀缓存命中率直接归零**。请使用本项目自研的本地记忆 V1 架构，切勿开启原版自带的向量缓存。
- **避免在人设或模板中使用动态时间/日期占位符**：
  如在提示词模板中使用了 `{{cur_time}}`、`{{cur_datetime}}` 等占位符，每次点击发送时所有历史消息都会被重新用当前时间改写一遍，从而破坏前缀连续性。

## 开源项目与移植来源

部分功能参考或移植自其他开源项目。下表区分了实际移植与设计参考；这不表示整套项目直接复制。

| 项目 | 在橘瓣中的用途 | 采用方式与许可 |
|------|----------------|----------------|
| [LMC-5](https://github.com/wuxuyun0606-collab/lmc-5) | 本地记忆 V1 的 XYZEM 架构思路及经历记忆 | 部分算法与数据契约移植并改写为 Kotlin / Room；相关部分为 AGPL-3.0-or-later。参考版本与文件映射见 [移植登记](docs/third-party/lmc-5-e-axis-port.md)。 |
| [AstrBot Desire System](https://github.com/Yussica1026/AstrBot-Desire-System-) | 助手欲望状态、演化与主动发送策略 | 相关逻辑按 Android、Room 和多助手场景改写；上游为 MIT，固定参考版本见 [来源映射](docs/third-party/astrbot-desire-system.md)。 |
| [ncm-listen-together](https://github.com/wuxiandudang-hash/ncm-listen-together) | 网易云「一起听」房间邀请与状态协议参考 | 仅参考房间协议；橘瓣的播放器、播放会话和 Android 媒体服务由本项目原生实现，上游项目为 MIT。 |
| Salamander Grand Piano、PipaSet 等采样 | `pocket-melody` 插件内置的钢琴、琵琶等音色 | 分别为 CC-BY 3.0 / CC-BY 4.0，署名与许可文本见插件目录下的 `SOUND_SOURCES.md` 与 `licenses/`。 |

### 其他来源与设计参考

| 项目 / 作者 | 用途 | 方式与许可 |
|------|------|------------|
| [TangfanOVO/tongye](https://github.com/TangfanOVO/tongye)（同页） | 书桌日历的创意灵感（早期曾接入其手账页面） | 仅作灵感来源。现在的书桌日历为独立实现，不包含其代码或素材；早期的接入代码已从公开版移除。 |
| [abcjs](https://github.com/paulrosen/abcjs) | 内置灵动乐坊插件的乐谱渲染与播放 | 以压缩文件随插件分发，许可为 MIT。 |
| [心潮念 xinchao-nian](https://github.com/tianyupaipai-cmd/xinchao-nian) | 自主唤醒里的「念头」、状态转折、冷却与来源衰减等思路 | 仅作设计参考与调研，没有整体引入其代码；具体采用的部分以橘瓣源码为准。 |
| 留灯（Stack-chan 陪伴状态示例页） | Stack-chan 联动中「已递状态」与上下文去重的思路 | 仅作灵感来源；没有公开仓库可链接，也没有引入其代码。 |
| [iurteaga/menstrual_cycle_analysis](https://github.com/iurteaga/menstrual_cycle_analysis) | 周期预测方法的调研参考（分层生成式概率模型） | 仅作调研参考；周期预测不展示公式或样本。 |
| [Immich](https://github.com/immich-app/immich)、[Memos](https://github.com/usememos/memos)、[Ente](https://github.com/ente-io/ente) | 图片记忆的检索与附件关联设计原则 | 仅作设计参考，没有引入其代码。 |
| [RikkaHub](https://github.com/rikkahub/rikkahub) 后续版本 | 应用内图片裁剪（3.1.1）、OpenAI 兼容流式工具调用归并（2.4.8）、工作区与 PRoot 相关能力（2.4.3 至 3.3.0）、Gemini 思考签名兼容等 | 按需局部移植并适配橘瓣的数据库与会话模型；上游为 AGPL-3.0。 |

上述模块保留各自的上游来源与许可证说明。使用或再分发时，请同时查看对应上游许可证、仓库内的移植登记和源码声明；本节不替代这些文件。

## 沿用的 OrangeChat 能力

本分支继续保留并迭代原版已有的能力，包括：

- OpenAI、Google、Anthropic 等模型供应商及自定义接口配置
- MCP、联网搜索、消息分支、助手配置和富文本消息展示
- 图片、文档等多模态输入，以及 PDF、DOCX、PPTX 文档处理
- 原有的位置与附近搜索、Gadgetbridge 基础健康接入、应用使用信息等生活工具
- 原有的同步与插件生态

以上列表用于说明项目继承关系；具体能力会受模型接口、服务配置、系统权限及设备支持影响。

## 技术栈

- **Android / Kotlin**：应用与业务逻辑
- **Jetpack Compose / Material 3 / Haze**：原生界面与磨砂玻璃动效
- **Room / DataStore**：本地数据与偏好设置
- **QuickJS**：插件 JavaScript 运行时
- **Ktor**：内嵌 Web 服务
- **Media3**：音频播放
- **Gradle 多模块**：AI、搜索、文档、语音、工作区等功能模块

## 项目结构

```text
app/          Android 应用、聊天、记忆、健康、食记、工作流、Studio 电台和插件宿主
ai/           模型供应商与消息协议
search/       搜索能力
document/     文档解析
speech/       语音能力（含 Fish Audio 等 TTS）
workspace/    工作区、终端与后台命令
highlight/    代码高亮
material3/    Material 3 组件
common/       通用组件
web/          内嵌 Web 服务
web-ui/       Web 前端
docs/         第三方移植登记
```

> 说明：公开仓库只包含构建橘瓣 APK 所需的最小源码，不含测试、设计方案文档和个人工具。部分仅在私人版本中使用的功能未包含在公开版中。

## 构建

### 环境要求

- Android Studio
- JDK 17
- Android SDK；项目当前使用 `compileSdk 37`，最低支持 `minSdk 26`

### 命令

```bash
git clone --recurse-submodules https://github.com/gy2021210293-bit/orangechat-public
./gradlew :app:assembleDebug
```

## 源码与致谢

- 本仓库：[gy2021210293-bit/orangechat-public](https://github.com/gy2021210293-bit/orangechat-public)
- 上游 OrangeChat：[sue1231513/orangechat](https://github.com/sue1231513/orangechat)
- RikkaHub：[rikkahub/rikkahub](https://github.com/rikkahub/rikkahub)

## 许可证

本项目基于 [OrangeChat](https://github.com/sue1231513/orangechat)，而 OrangeChat 又基于 [RikkaHub](https://github.com/rikkahub/rikkahub)。RikkaHub 标注为 AGPL-3.0；本仓库保留 OrangeChat 的分段双重许可文本，两者不能视为相同许可证。

- **非商业 / 个人 / 教育 / 研究**，或**用户总数不超过 10 人**的组织：原许可文本列明可遵循 [GNU AGPL v3](https://www.gnu.org/licenses/agpl-3.0.html)，并承担相应义务。
- 商业用途、用户超过 10 人，或希望免除 AGPL v3 义务：原许可文本要求另行取得商业授权；本仓库维护者不能代表上游授予该授权。

详见 [LICENSE](LICENSE)。此处仅用于说明仓库现有许可文本，不表示不同上游条款之间的兼容问题已得到解决。
