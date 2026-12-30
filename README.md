<a name="top"></a>
<p align="center">
  <img src="src/main/resources/shop-cover.png" width="112" alt="提瓦特乐事-神化商店 · Teyvat Apoth Shop">
</p>

<h1 align="center">提瓦特乐事-神化商店 · Teyvat Apoth Shop</h1>

<p align="center">
  <strong>Minecraft Java 1.21.1 · NeoForge · 1.4.1</strong><br>
  <a href="#简体中文"><kbd>　简体中文　</kbd></a> &nbsp; <a href="#english"><kbd>　English　</kbd></a>
</p>

<p align="center">
  <a href="https://github.com/CIR-Server/Teyvat-Delight-Apotheosis-Shop/releases/latest"><strong>下载最新正式版 / Latest release</strong></a> ·
  <a href="https://github.com/CIR-Server/Teyvat-Delight-Apotheosis-Shop/releases">历史版本 / All releases</a> ·
  <a href="https://www.curseforge.com/minecraft/mc-mods/teyvat-delight-apotheosis-shop">CurseForge</a> ·
  <a href="CHANGELOG.md">更新日志 / Changelog</a> ·
  <a href="https://github.com/CIR-Server/Teyvat-Delight-Apotheosis-Shop/issues">反馈 / Issues</a>
</p>

**1.4.1 · 领奖修复**　服务端必须更新，已安装 1.4.0 的多人游戏客户端无需更新。[查看更新日志](CHANGELOG.md)

**1.4.0 · 寻宝罗盘**　地表采集特产，深入洞穴寻找宝箱和珍矿。完成 5 次有效搜索，罗盘自动升级，冷却减半。

在冒险家协会找凯瑟琳接委托，派两支队伍去采集特产，或追踪神化入侵者。攒下的原石与摩拉，可以用来换神化宝石和神话装备。

**1.4.1 · Reward claim fix**　Servers must update. Multiplayer clients on 1.4.0 do not need to update. [Read the changelog](CHANGELOG.md)

**1.4.0 · Treasure Compass**　Find specialties on the surface or hunt for buried treasure underground. Five successful searches upgrade your compass and halve its cooldown.

**Teyvat Apoth Shop** connects Teyvat’s Delight with Apotheosis. Visit Katheryne to pick up commissions, send out two expedition teams or track an invader. Spend the Primogems and Mora you earn on gems and Mythic gear.

[![凯瑟琳的协会对话与七个选项 / Katheryne’s guild dialogue with seven choices](docs/screenshots/guild.png)](docs/screenshots/guild.png)

| [![每日委托刷新次数提示 / Daily commission reroll limits](docs/screenshots/commissions.png)](docs/screenshots/commissions.png) | [![探索派遣的六条路线和两支队伍 / Six routes and two expedition teams](docs/screenshots/expeditions.png)](docs/screenshots/expeditions.png) |
| :---: | :---: |
| **每日委托 · Daily commissions**<br>每天可换两条委托，每条限一次。<br>Reroll up to two rows per shop day. | **探索派遣 · Expeditions**<br>采集需 12 小时，特产需 20 小时，离线也计时。<br>Choose a 12 h gathering route or a 20 h specialty route. |

<p align="center"><em>游戏实拍，点击查看原图 · Click a screenshot to view it at full size.</em></p>

## 简体中文

<a href="#english"><kbd>　English ↓　</kbd></a> &nbsp; [安装](#install) · [玩法](#guide) · [每周任务](#weekly) · [商店价格](#offers) · [服主须知](#server)

<a name="install"></a>
### 安装与升级

**服务端必须更新至 1.4.1。** 正常停服后，用 `teyvat_shop-1.4.1.jar` 替换旧版商店文件，再启动服务器。移除旧名 `cir_daily_shop` 和测试版，确保只保留一个商店 JAR。

已安装 **1.4.0** 的多人游戏客户端无需更新。首次安装和单人游戏请使用 **1.4.1**。

| 必需项 | 版本 |
| --- | --- |
| Minecraft Java 版 | 1.21.1，使用 Java 21 |
| NeoForge | 21.1 系列，最低 21.1.267 |
| [提瓦特乐事](https://www.curseforge.com/minecraft/mc-mods/teyvats-delight/files/10050362) | 指定 **1.2.1**，另需农夫乐事 1.3.2 或更高版本 |
| [神化](https://www.curseforge.com/minecraft/mc-mods/apotheosis) | 8.x 系列，最低 8.9.0，另需安装其前置模组 |

**可选联动**　机械动力、应用能源 2（AE2）、ExtendedAE、ExtendedAE Plus、KubeJS、Curios、暮色森林<br>
**游戏语言**　简体中文、繁体中文、英文

> [!WARNING]
> **从旧版升级前请备份世界。** 首次从 1.2.0 正式版之前的版本（含其测试版）升级，会重置所有玩家的凯瑟琳委托、商店库存、购买记录、祈愿记录和测试版周任务进度。背包物品保留。

<a name="guide"></a>
### 第一次见凯瑟琳

主手空着右键凯瑟琳。选「每日委托」或「每周任务」打开任务页，选「每日商店」进入商店页，再切到常规商店就能找到地区限定商品。按 **Esc** 回到对话。即使几名玩家同时找同一位凯瑟琳，每个人看到的委托、每日商品和剩余限购次数也各自独立。

不知道怎么采集烬芯花、怎么潜行采蒲公英籽？点 **「？」气泡** 进入「询问凯瑟琳」。这里还能查到特产留种、种矿方法、四种专用田的合成配方，以及烹饪和元素委托的完成条件。

### 寻宝罗盘

| 寻宝等级 | 名称颜色 | 扫描冷却 | 升级条件 |
| --- | --- | --- | --- |
| I 级 | 史诗紫 | 10 分钟（12,000 游戏刻） | 初始等级 |
| II 级 | 神话金 | 5 分钟（6,000 游戏刻） | 同一只罗盘累计完成 5 次有效搜索 |
| 位格超越 | 完美彩虹色 | 2 分 30 秒（3,000 游戏刻） | II 级罗盘与 1 张大伟黑金卡，持续 7 个现实日 |

完整搜索至少找到一个目标才算有效。地表和洞穴都计入进度，一次找到多个目标也只计 1 次。第 5 次结算时自动升级，当次就享受 5 分钟冷却。搜索结果为空时仍会消耗正常冷却。

常规商店售价为 **64 原石和 64 摩拉**，每个商店日限购 1 个。**每人最多携带 1 个**，背包、副手、鼠标拿起的物品和 Curios 护符槽合并计算。已有罗盘时无法再次购买或拾取。手持罗盘右键，动作栏显示模式和扫描进度。两声轻响后，标记默认持续 60 秒，只有你能隔墙看到目标轮廓。

- **地表采集（青色）**　在主世界 Y ≥ 63、头顶没有遮挡时，扫描已加载范围内的提瓦特物产。树叶、树干不算遮挡。青色轮廓勾勒石珀、珊瑚珍珠等方块，星螺、空羽蛾等生物会亮起黄色描边。超出实体显示范围时，黄色方框暂时标出最后已知的位置。
- **洞穴寻宝（金色）**　低于 Y=63、头顶有其他遮挡，或身处其他维度，满足任一条件就会进入洞穴模式。以使用时所在区块为中心，I、II 级在 5×5 个区块内只标记最近的一个未开启宝箱（金色）。找不到时，才标记最近的一块钻石矿或远古残骸（青色）。距离按三维直线计算。已生成战利品的箱子和普通储物箱不参与。
- 两种模式共用冷却和区块记录。打开「询问凯瑟琳」→「寻宝罗盘有什么用？」查看采集与寻宝说明。选择「II级之后还能升级吗？」可继续询问超越、天罚和存放规则。

罗盘不可堆叠。悬停可查看寻宝等级、升级提示和独立编号。扫描完成后，玩家和罗盘同时进入冷却。两者的冷却均结束后才能再次扫描，换罗盘、转交他人或重连服务器都无法跳过。冷却结束后，当前区块与这只罗盘在本维度扫过的每个区块都要相距至少 3 个区块，按 X 和 Z 方向的区块距离之和计算。扫描会跳过重叠的旧区块。服务器重启或退出单人存档会清除冷却和扫描区域记录，保留编号、等级和升级进度。

#### 位格超越-寻宝罗盘

主手拿大伟黑金卡，副手拿 II 级寻宝罗盘，对空右键打开「位格超越」。确认后消耗 1 张卡，取消或按 Esc 不消耗。罗盘保留原编号，变为独立物品 `teyvatshop:ascended_treasure_compass`，名称呈完美宝石的彩虹色，带附魔光晕和耐久条。

- **冷却缩短至 2 分 30 秒**。洞穴搜索优先标记最近的两个未开启战利品箱。若只有一个，就只标记它。没有宝箱时，找到最近的目标矿石，标记它所在区块的全部钻石矿和远古残骸。
- **地表物产和矿石标记持续 2 分钟**，宝箱标记仍为 1 分钟。
- **每次启动搜索有 30% 概率引来落雷**。雷击锁定使用者，避雷针无法转移。罗盘每次损失 10 点耐久。总耐久 100 点，不能附魔或修复，可承受 9 次雷击，第 10 次直接损毁。
- **超越持续 7 个现实日**。随身携带时，红色「终焉计时」显示剩余天数和小时。放进容器会显示「已停止计时（但是天空岛不这么认为）」。离线和存放时间照常计入期限，取出时补算。到期仍完好的罗盘恢复为原编号的 II 级。

### 每日委托与每周任务

- **每个游戏日**默认有 4 条委托。悬停在标题上读完整故事，移到右侧「未完成」上看目标、进度和奖励。欢迎任务和当天已结算的委托都占名额。完成并结算 4 条后，点击顶部奖励栏，额外领取 **10 原石**。领取只计入每周全清次数。
- **想换一条委托**，点提交键左侧的循环箭头。每个每日商店周期免费换 **2 次**，同一条限 **1 次**，只清空被换掉那条的进度。重要、紧急、已提交、已完成或进度受保护的委托不能换。没有合适的新委托时不扣次数。
- **[完整委托表](COMMISSIONS.zh-CN.md)** 收录了本附属新增的 34 条委托，涵盖交付、耕种、战斗和收集。机械动力与 AE2 相关委托随模组启用。提交装备时会从背包和快捷栏扣除匹配物品，保留身上穿戴的护甲和副手物品。贵重的同类装备请先存好。
- **冰、火、雷**各自要求累计造成 50 点对应元素伤害。引雷三叉戟召来的同一道闪电对每个目标只计一次，自然雷击和三叉戟直击不计。**风元素**要求用风爆附魔的气浪或自己投出的风弹击退 5 名不同敌人，重锤本身的击退不计。
- **每周一凌晨 4 点**按服务端当地时间重置。达标即计分，需在每周任务页逐项领取，每分奖励 **10 原石**。累计 **10 分**可再领 **160 原石、100 摩拉、10 个同种随机特产和 1 张大伟黑金卡**。领取周奖后仍可继续做剩下的任务，全部完成共得 330 原石。悬停积分条可查看距重置的时间，不足一天时精确到分钟。[查看七项周任务](#weekly)

### 探索派遣与强敌侦查

**探索派遣**按服务端当地时间每天凌晨 4 点更新。三条普通采集路线各需现实 12 小时，带回 3–8 份物品。三条特产路线各需现实 20 小时，成功带回 1–4 份，有 25% 的概率空手而归。每条路线每轮只能派一次，每人最多同时派出两队。离线也计时，换日仍保留队伍。到任意一位凯瑟琳处领取后，队伍才会空出来。背包装不下时可稍后再领。

**强敌侦查**会扫描当前维度全部已加载区域，按距离分页列出首领和神化入侵者的坐标，不会加载新区块。扫描结束后开始 5 分钟冷却，期间可重看上次的结果。每名玩家在不同维度的冷却独立计算。

选中强敌即可免费标记坐标。确认支付 **5 摩拉**后，每 100 游戏刻更新一次位置，目标处会出现一道贯穿整个建筑高度、仅自己可见的光束。首领为红色，神化入侵者随品质变色。两种标记都从首次标记起算，最多保留 6000 游戏刻（正常速度下 5 分钟），目标死亡或消失会提前解除。**只有自然刷退才退还摩拉**，区块卸载、换目标、切换维度、离线、取消和超时均不退款。

### 商店与卡片

每日商店依次提供宝石、神话装备、材料或钻石装备，以及每份 8 个的神化珍宝材料。神话装备先显示问号，40 游戏刻后揭晓。反复打开商店不会重抽商品。常规商店底部的「地区限定」根据凯瑟琳脚下的群系提供三种商品。[查看价格和概率](#offers)

**刷到完美宝石时**，未查看的宝石可以跨天保留。连续查看 2 秒后开始独立的 10 分钟游戏时间倒计时。换日、商店刷新卡和重置卡都会保留宝石和剩余时间。使用锁定卡会暂停倒计时，锁定到期后从暂停处继续。买走宝石即解除锁定。倒计时结束时，第一格从全部三档纯度重新抽取并重置限购。

| 卡片 | 用法 |
| --- | --- |
| **锁定卡** | 常规商店每轮限购 1 张，售价 10 摩拉。点击每日商店商品旁的小锁并确认，消耗 1 张卡，保留该商品和剩余购买次数 **24 小时（现实时间，含离线）**。在此期间，换日、商店刷新卡和重置卡都不会换掉该商品。 |
| **商店刷新卡** | 主手持卡右键凯瑟琳，刷新两类商店并保留任务进度。右键流浪商人则补满已售罄的非神化宝石交易。没有可补货的交易时不消耗卡。 |
| **重置卡** | **请先领完奖励。** 主手持卡右键凯瑟琳，重抽每日委托，个人周任务推进到下一周，同时刷新商店、清除购买记录及待领奖励。每人每个自然周限用 1 张，不影响派遣和其他玩家。 |
| **大伟黑金卡** | 与一颗未达完美的神化宝石无序合成，升级为同种完美宝石。也可主手持卡、副手拿装备，对空右键，修改一条数值型词缀。副手换成 II 级寻宝罗盘可进行位格超越。 |

在黑金卡界面中，「调整数值」用滑杆调整原属性，「修改属性」在最多两个适配该装备的候选和原属性之间循环。候选数值固定在当前品质的 40%–100% 档位。武器不会抽到幸运值，弓也不会抽到移动速度。只有神化识别为纯挖掘工具的物品（如锹和镐），在没有其他合法工具词缀时才可能抽到幸运值。确认有效修改后才扣卡。

<a name="reference"></a>
### 玩法速查

<a name="weekly"></a>
#### 每周任务

**提交特产前可以换一次。** 点该行「提交」左侧的循环箭头，即可免费换成另一种野外特产。每名玩家每轮周任务有一次机会，独立于每日委托。原物品留在背包中，其他任务和周奖不变。没有其他可用特产时不会扣次数。

| 目标 | 分数 | 原石 | 额外奖励 |
| --- | ---: | ---: | --- |
| 领取 5 次每日全清奖励 | 3 | 30 | 商店刷新卡 ×5 |
| 从农夫乐事厨锅取餐 10 次 | 1 | 10 | — |
| 提交指定材料 ×16 | 1 | 10 | — |
| 提交指定特产 ×5 | 2 | 20 | — |
| 击败 5 名神化入侵者 | 2 | 20 | 重置卡 ×1 |
| 累计活跃 2 小时 | 3 | 30 | 商店刷新卡 ×1 |
| 累计活跃 6 小时 | 5 | 50 | 商店刷新卡 ×4 |

6 小时包含前 2 小时。连续 10 分钟未移动或交互后暂停计时，旁观、假人和 Carpet 的 `shadow` 状态不计入。手持容器取餐或取出成品槽的料理都计次，单纯打开厨锅不计。本周材料从提瓦特乐事的盐、胡椒、奶酪、香肠和果酱中抽取。

<a name="offers"></a>
#### 每日商店

| 栏位 | 商品 | 概率 | 原石 | 另需 | 限购 |
| --- | --- | ---: | ---: | --- | ---: |
| 1 | 普通或无瑕宝石 | 各 49% | 32 | 10 摩拉 | 2 |
| 1 | 完美宝石 | 2% | 64 | 星辉量子宝石 ×4¹ | 1 |
| 2 | 普通装备 1–3 孔 | 58% | 16 | — | 1 |
| 2 | 普通装备 4 孔 | 30% | 24 | — | 1 |
| 2 | 下界合金 4 孔 | 7.5% | 48 | — | 1 |
| 2 | 监守者 4 孔² | 2.5% | 48 | — | 1 |
| 2 | 重锤 4 孔 | 2% | 64 | 沉重核心 ×1 | 1 |
| 3 | 钻石装备或 CIR 材料 | — | 16 | 10 摩拉 | 2 |
| 4 | 发光水晶碎片 ×8 | 45% | 6 | 5 摩拉 | 2 |
| 4 | 玄奥沙 ×8 | 35% | 12 | 10 摩拉 | 2 |
| 4 | 神铸珍珠 ×8 | 20% | 24 | 20 摩拉 | 2 |

¹ 未注册星辉量子宝石时，改收 4 个下界合金锭。<br>
² 未安装幽邃黑暗时，此档改为普通四孔装备。

<details>
<summary>装备、材料池与卡片掉落</summary>

- **最低纯度高于碎裂的宝石**种类权重翻倍。**神话装备**会检查附魔适用物品、穿戴部位及冲突。重锤必带暴击率、暴击伤害和实体交互距离。
- **第三格**需同时注册永恒赛特斯宝石（`kubejs:eternal_certus_gem`）和红石强化石（`kubejs:redstone_reinforce_gem`）才启用 CIR 材料池，否则出售普通至史诗四档等概率的钻石装备。

| 抽取内容 | 缺失时替代 |
| --- | --- |
| 永恒赛特斯宝石 ×1 | 钻石装备 |
| 红石强化石 ×16 | 钻石装备 |
| 退化宝石 ×16 | 恶魂之泪 ×8 |
| 远古残骸粉 ×8 | 下界合金碎片 ×8 |

只有仍有库存、带限购且不属于抽奖的每日商品可以锁定。将鼠标放在小锁上可查看剩余时间。锁定剩余不足 2 小时后，在线时每 15 分钟收到一次聊天提醒。登录时已进入提醒时段的玩家会在登录 10 秒后收到首次提醒。**剩余不足 2 小时**时，再消耗 1 张锁定卡，即可从原到期时间起延长 24 小时。到期或售罄时自动解锁，商品留到下次刷新。完美宝石仍按自己的倒计时换货。

下列宝箱每箱最多出 1 张卡，正幸运只提高概率。

| 宝箱 | 卡片 | 基础 | 每点幸运 | 上限 |
| --- | --- | ---: | ---: | ---: |
| 埋藏的宝藏 | 大伟黑金卡 | 10% | +2% | 50% |
| 村庄 | 锁定卡 | 0.5% | +0.1% | 2.5% |

</details>

<details>
<summary>常规商店与地区限定价格</summary>

在窗口高度足够时，常规商店和每日商店每页显示 6 行，底部预留交易反馈和倒计时。换日时，服务端在刷新当刻收到的有效交易按原商品和原价格结算。留在页面查看时，刷新中的货架会显示一秒的加载动画，已锁定的商品和仍在独立计时的完美宝石继续显示。

新购罗盘和叁零式·便携营养袋均为史诗品质。安装 Curios 后，罗盘可以放入护符槽，扫描时需手持。营养袋的默认售价为 **42 摩拉 + 36 原石**，每个商店日限购 1 个。营养袋可放入 Curios 腰带槽，取用食物仍需手持。

下列商品每个商店日每项限购 10 份，山羊角限购 1 份，细雪桶限购 2 份。括号中为每份所需的摩拉数。

| 联动 | 商品 |
| --- | --- |
| AE2 | 赛特斯石英水晶 ×8 (2) · 福鲁伊克斯水晶 ×4 (2) |
| Create | 玫瑰石英 ×4 (2) · 安山合金 ×8 (2) |
| ExtendedAE | 恩特罗水晶 ×4 (4) |
| ExtendedAE Plus | 莱卓罗水晶 ×2 (4) |

| 群系 | 商品一 | 商品二 | 商品三 |
| --- | --- | --- | --- |
| 寒冷 | 雪块 ×16 (1) | 蓝冰 ×4 (3) | 篝火 ×2 (2) |
| 常规 | 粗铁 ×2 (2) | 煤炭 ×2 (1) | 粗金 ×2 (2) |
| 炎热 | 平滑砂岩 ×16 (1) | 随机同色带釉陶瓦 ×8 (2) | 枯死的灌木 ×2 (1) |
| 高原山地 | 绿宝石 ×16 (2) | 随机山羊角 ×1 (5) | 细雪桶 ×1 (2) |

优先识别山地和高原标签，其他群系按基础温度划分，低于 0.15 为寒冷，达到 1.0 为炎热。同一玩家在同类地区另找凯瑟琳不会重置限购。

</details>

<details>
<summary>村民与流浪商人</summary>

| 商人 | 条件与概率 | 基础交易 |
| --- | --- | --- |
| 学徒牧师 | 25% 替换金锭交易 | 24–36 绿宝石换 2 摩拉 |
| 学徒农民 | 50% 替换一条新交易 | 3 绿宝石换 1 胡椒 |
| 专家农民 | 50% 替换一项谜之炖菜 | 二星 4、三星 8 绿宝石 |
| 大师农民 | 10% 三星换菜时抽取 | 四星 24 绿宝石，次日换回三星 |
| 流浪商人 | 25% 随机一格稀有交易 | 32 绿宝石换 1 原石，限购 5 次 |
| 流浪商人 | 50% 优先移除一项植物或树苗 | 16 绿宝石换 2 摩拉，限购 5 次 |
| 流浪商人 | 10% 两档等概率 | 32 或 64 绿宝石换有瑕或普通宝石，限购 1 次 |

每位农民每次补货可卖 2 份料理，所有玩家共享库存。排除饮品和角色特色料理。上架第 7 天白天首次补货有 10% 概率换菜，第 8 天为 20%，第 9 天起为 30%。换菜后 7 个完整游戏日内保持不变。升至大师立即换菜一次，四星料理次日黎明换回三星。换菜本身不会补货。

流浪商人的三项交易独立判定。两组宝石都有候选时，通用与主世界宝石合计占 50%，其他维度宝石合计占 50%。

</details>

<a name="server"></a>
### 服主须知

**战利品调整。** 神化宝箱和怪物掉落中新生成的部分带词缀下界合金装备，有 50% 概率换成同类钻石装备，保留词缀、宝石与附魔。商店商品和重铸不受影响。入侵者可使用部分暮色森林装备。神话入侵者可能持有带消失诅咒的玻璃剑，商店不出售玻璃剑。商店和入侵者都已移除谐振系列。

<details>
<summary>机械动力过滤器、宝石纯度与 KubeJS</summary>

把宝石放进机械动力的属性过滤器，选择 `#apoth:gem/perfect`，即可分出所有种类的完美宝石。旧版 `#minecraft:apothgem/…` 属性在读取时自动迁移，嵌套在列表过滤器中也生效，保留原槽位、黑白名单与反选设置。

| 标签 | 纯度 | [CIR 清单](gem-tags.json)种类数 |
| --- | --- | ---: |
| `#apoth:gem/cracked` | 碎裂 | 13 |
| `#apoth:gem/chipped` | 开裂 | 13 |
| `#apoth:gem/flawed` | 有瑕 | 21 |
| `#apoth:gem/normal` | 普通 | 22 |
| `#apoth:gem/flawless` | 无瑕 | 23 |
| `#apoth:gem/perfect` | 完美 | 23 |

所有神化宝石共用 `apotheosis:gem` 物品 ID。附属按物品堆的宝石种类和纯度组件判定，普通配方原料会展开为组件条件。只读取物品 ID 的模组无法区分纯度。KubeJS 可用`Ingredient.of('#apoth:gem/perfect').test(stack)`判断物品堆。

</details>

<details>
<summary>活跃在线榜、计分板与存档</summary>

原版计分板从创建目标起记录新增的活跃秒数。要显示历史成绩和离线玩家，请安装 Stats Helper 7.5.1 的 [MCDR 配套脚本](integrations/mcdr/README.md)，并执行 `!!stats scoreboard custom onlineTime`。

```mcfunction
/scoreboard objectives add onlineTime minecraft.custom:cir_daily_shop.online_time {"text":"活跃在线榜"}
/scoreboard objectives setdisplay sidebar onlineTime
```

- `minecraft:custom` → `cir_daily_shop:online_time` 该统计按秒保存累计活跃时长，每刻最多采样两人，通常每人每 20 刻一次。
- `data/teyvatshop_expeditions.dat` 按玩家 UUID 保存每日路线、返回时间和未领取的派遣结果。
- `data/teyvatshop_compass_numbers.dat` 保存发号记录、等级、有效搜索次数、超越到期时间和耐久损耗。物品组件也保存编号、等级和进度。机械动力列表过滤器开启「匹配物品属性」后会比较这些数据，关闭时 I、II 级共用同一物品 ID，位格超越使用独立 ID。
- 扫描范围限于已发送给玩家的区块，不会主动加载新区块。全服轮流处理扫描任务，每刻最多扫描 2 个区块，平滑 MSPT 达到 40 时降至 1 个。洞穴模式每刻最多占用其中 1 个名额。
- `data/cir_daily_shop_weekly.dat` 按玩家 UUID 保存周任务进度和抽取结果。
- `data/cir_daily_shop_farmer_dishes.dat` 只登记已有本附属料理交易的专家和大师农民。
- 将 [`cir_online_time.py`](integrations/mcdr/README.md) 放入 MCDR 的 `plugins` 文件夹，游戏的 `mods` 文件夹只需安装附属 JAR。

</details>

<details>
<summary>整合包配置</summary>

每日商店前三栏须依次为启用的金、铁、钻石默认装备池，才会自动替换。在第三栏之后插入珍宝材料，其余商品依次顺延。常规商店跳过已配置的同类商品，包括已禁用项。可查看[神话品质装备池](src/main/resources/data/cir_daily_shop/tags/item/mythic_gear.json)和[钻石装备池](src/main/resources/data/cir_daily_shop/tags/item/diamond_gear.json)。

</details>

<details>
<summary>构建与测试</summary>

使用 Python 3.11 及以上版本和 JDK 21。类路径文件写入一行含 MixinExtras 的 NeoForge 1.21.1 开发环境类路径，使用系统分隔符。模组目录需含提瓦特乐事、神化、神化附魔、Placebo 和神化属性。编译时请把 Curios API 加入开发类路径，运行时 Curios 仍可选。离线检查还需机械动力 6.0.10，可选传入 `--kubejs` 读取本地宝石覆盖配置。

```sh
python build.py --mods /path/to/mods --jdk /path/to/jdk-21 --classpath-file /path/to/classpath.txt
python tests/check.py --mods /path/to/mods --jdk /path/to/jdk-21 --gson /path/to/gson-2.10.1.jar
```

[服务端 GameTest](tests/gametest) 是独立测试模组。用开发类路径和附属编译结果编译测试源码，复制测试资源到输出目录，在独立 NeoForge 1.21.1 GameTest 服务端加载两个类目录，使用提瓦特乐事默认配置和启动参数 `-Dneoforge.enabledGameTestNamespaces=cir_daily_test`。测试覆盖限购、多人数据隔离、任务奖励、存档、活跃时长、交易及已安装的联动模组。客户端界面需另行实机检查。

</details>

### 致谢与许可

本项目由 **Real_Infinistar** 独立维护，是[提瓦特乐事](https://github.com/Gu0che/teyvat-delight-neoforge)与[神化](https://www.curseforge.com/minecraft/mc-mods/apotheosis)的非官方附属。项目原创的代码、界面、文案与美术资源均按 [MIT 协议](LICENSE) 分享。实拍画面中的第三方资源仍遵循原作者的许可，包括[提瓦特乐事的资产许可](https://github.com/Gu0che/teyvat-delight-neoforge/blob/main/ASSETS_LICENSE.md)。代码与封面使用了 AI 辅助。

<p align="center">
  <a href="#top"><kbd>　返回页首 ↑　</kbd></a> &nbsp; <a href="#english"><kbd>　English ↓　</kbd></a>
</p>

---

## English

<a href="#简体中文"><kbd>　简体中文 ↑　</kbd></a> &nbsp; [Install](#install-en) · [Gameplay](#guide-en) · [Weekly rewards](#weekly-en) · [Shop prices](#offers-en) · [Server guide](#server-en)

<a name="install-en"></a>
### Installation

**Servers must update to 1.4.1.** Stop the server, replace the previous shop JAR with `teyvat_shop-1.4.1.jar`, then start the server. Remove any beta builds and old `cir_daily_shop` files so only one shop JAR remains.

Multiplayer clients running **1.4.0** do not need to update. Use **1.4.1** for new installations and single-player worlds.

| Required | Version |
| --- | --- |
| Minecraft Java Edition | 1.21.1 with Java 21 |
| NeoForge | 21.1.267 or later in the 21.1 series |
| [Teyvat’s Delight](https://www.curseforge.com/minecraft/mc-mods/teyvats-delight/files/10050362) | **1.2.1** with Farmer’s Delight 1.3.2+ |
| [Apotheosis](https://www.curseforge.com/minecraft/mc-mods/apotheosis) | 8.9.0 or later in the 8.x series, with its dependencies |

**Optional integrations**　Create · Applied Energistics 2 · ExtendedAE · ExtendedAE Plus · KubeJS · Curios · The Twilight Forest<br>
**Languages**　English · Simplified Chinese · Traditional Chinese

> [!WARNING]
> **Back up older worlds.** The first upgrade from a build before 1.2.0 stable, including 1.2.0 betas, resets all players’ Katheryne commissions, stock, purchase records, wishes and beta weekly progress. Players keep their inventories.

<a name="guide-en"></a>
### Your first visit

Right-click Katheryne with an empty main hand. **Daily Commissions** and **Weekly Missions** share a board. Choose **Daily Shop** to open the stores, then switch to the regular shop for regional goods. Press **Esc** to return to the dialogue. Other players at the same counter have their own commissions, offers and purchase limits.

The **?** speech bubble opens **Ask Katheryne**. Her guides explain how to cool an Embercore Flower, collect Dandelion Seeds, plant specialties, craft the four fields, cook and complete elemental objectives.

### Treasure Compass

| Level | Name color | Cooldown | How to unlock |
| --- | --- | --- | --- |
| I | Epic purple | 10 min (12,000 game ticks) | Starting level |
| II | Mythic gold | 5 min (6,000 game ticks) | Complete 5 successful searches with the same compass |
| Ascended | Perfect rainbow | 2 min 30 s (3,000 game ticks) | Use Dawei’s Black Gold Card on a Level II compass for 7 real days |

A completed search counts once if it finds at least one target. Both modes contribute. The fifth success automatically upgrades the compass and starts the shorter cooldown. Empty searches still trigger the normal cooldown.

Buy one per shop day for **64 Primogems and 64 Mora** in the regular shop. **Carry only one at a time** across your inventory, offhand, cursor and Curios charm slot. While carrying one, you cannot buy or pick up a second. Hold it and right-click to see the mode and progress in the action bar. After two chimes, only you can see the target outlines through walls for 60 seconds by default.

- **Surface Survey (aqua)** searches for Teyvat resources in loaded chunks at Y ≥ 63 under open sky in the Overworld. Leaves and logs do not count as cover. Cyan outlines trace blocks such as Cor Lapis and Sango Pearls. Creatures such as Starconches glow with a yellow outline. Beyond entity render range, a yellow box marks the last known location.
- **Cave Treasure Hunt (gold)** activates below Y=63, under other overhead cover or outside the Overworld. Levels I and II mark only the nearest unopened loot chest in gold within a 5×5 chunk square centered on your starting chunk. If none remain, it marks the nearest block of diamond ore or ancient debris in cyan. Distance includes height. Storage chests and chests with generated loot are skipped.
- Both modes share the same cooldown and survey history. Open **Ask Katheryne → What can a Treasure Compass find? → Can I go beyond Level II?** for details on ascension, lightning and storage.

Compasses do not stack. Hover over yours to see its level, upgrade hint and unique ID. Both you and the compass enter cooldown after a scan. Both cooldowns must expire, even if you switch compasses, trade one or reconnect to the server. Your chunk must then be at least three chunks away from every chunk that compass surveyed in the current dimension. Add the distances along X and Z to check. Scans skip previously surveyed chunks. Restarting the server or leaving a single-player world clears cooldowns and survey history. Each compass keeps its ID, level and upgrade progress.

#### Authority Transcendence - Treasure Compass

Hold Dawei’s Black Gold Card in your main hand and a Level II compass in your offhand. Right-click the air and confirm to spend one card. Cancel or press Esc to keep it. The compass keeps its number and becomes a separate item, `teyvatshop:ascended_treasure_compass`, with a rainbow name, an enchantment glint and a durability bar.

- **Cooldown drops to 2 minutes 30 seconds.** Cave searches mark up to two of the nearest unopened loot chests. Even a single chest takes priority. If none are found, the compass locates the nearest qualifying ore and marks all diamond ore and ancient debris in that chunk.
- **Surface resources and ores stay highlighted for 2 minutes.** Chest outlines last 1 minute.
- **Each search has a 30% chance of lightning striking the user.** Lightning rods cannot divert the strike. Each strike costs 10 of the compass’s 100 durability. It cannot be enchanted or repaired and breaks permanently on the tenth strike.
- **Transcendence lasts 7 real days.** A red Countdown to the End shows days and hours left while you carry it. Storage pauses the display. Time in containers and time offline still count. Once the deadline passes, any surviving compass returns to Level II with its original number when carried again.

### Commissions and weekly rewards

- **Each game day**, the default board has four commissions. Hover over a title for the story or the status button for the objective, progress and reward. The welcome quest and finished rows count toward the four slots. Settle all four and click the reward bar at the top for **10 extra Primogems**.
- **Need a different task?** Click the circular arrows beside Submit. You get two free rerolls per Daily Shop cycle, once per eligible row. You lose progress on that row only. Important, urgent, submitted, completed and protected rows stay put. If there is no replacement, you keep the reroll.
- **Up to 34 extra commissions** cover deliveries, farming, combat and exploration. Create and AE2 deliveries appear when their mods are present. Gear deliveries can take matching items from your hotbar and inventory. Stash valuables first. Worn armor and offhand items are safe. [Full commission list in Simplified Chinese](COMMISSIONS.zh-CN.md)
- **Elemental objectives** count 50 points of credited Cryo, Pyro or Electro damage. A Channeling bolt counts once per target. Natural lightning and the trident impact give no credit. For Anemo, knock back five different enemies with Wind Burst or your own Wind Charges. A normal mace hit does not count.
- **Every Monday at 04:00** in the server’s time zone, weekly missions reset. Points count as soon as you finish a mission. Open the board to claim **10 Primogems per point**. At **10 points**, claim **160 Primogems, 100 Mora, 10 of one random local specialty and Dawei’s Black Gold Card**. You can still finish the other missions for a total of 330 weekly Primogems. Hover over the points bar to see the time until reset, shown in hours and minutes on the final day. [See all seven missions](#weekly-en).

### Expeditions and scouting

**Expeditions** rotate at **04:00 server time daily**. Pick from three gathering routes (12 real hours, 3–8 items) and three local specialties (20 real hours, 1–4 items with a 25% chance of returning empty-handed). Each route is available once per rotation. You have two teams. They work offline and stay assigned through resets until you collect the result at any Katheryne. If your inventory is full, make room and try again.

**Scout Enemies** lists bosses and Apotheosis invaders by distance, with coordinates. The scan covers loaded areas in your current dimension and never loads chunks. Once it finishes, you can reopen the report during the five-minute cooldown. Your cooldown is independent in each dimension.

Select a target for a free location marker. Confirm **5 Mora** to update its position every 100 ticks and add a private beam through the full build height. Boss beams are red. Invader beams match their rarity. Both marker types expire 6,000 ticks after the first mark (five minutes at normal speed), or sooner if the target dies or disappears. **Only natural despawning refunds the fee.** Chunk unloading, switching targets or dimensions, logging out, cancellation and expiry give no refund.

### Shops and cards

The Daily Shop rolls a gem, a mystery Mythic item, a material or diamond gear offer, and a batch of eight rarity materials. The mystery item appears after 40 ticks. Reopening the shop keeps your rolls. Scroll to **Regional Exclusives** in the regular shop for three offers based on Katheryne’s biome. [Prices and odds](#offers-en)

**Found a Perfect gem?** It stays until you view it for two continuous seconds. Its own 10-minute in-game timer then starts. The gem and its remaining time survive day changes, Shop Refresh Cards and Reset Cards. A Shop Lock Card pauses the timer, which resumes where it left off when the lock expires. Buying the gem ends the lock. When the timer runs out, the first slot rerolls across all three purities with a fresh purchase limit.

| Card | How to use it |
| --- | --- |
| **Shop Lock Card** | Buy one per regular shop refresh for 10 Mora. Click the lock beside a Daily Shop offer and confirm to spend one card. The offer and its remaining stock stay in place for **24 real hours, including time offline**, even through day changes, Shop Refresh Cards and Reset Cards. |
| **Shop Refresh Card** | Hold it in your main hand and right-click Katheryne to refresh both shops while keeping your quests. On a Wandering Trader, it restocks sold-out trades except Apotheosis gems. No eligible trade means no card spent. |
| **Reset Card** | **Claim pending rewards first.** Right-click Katheryne with the card in your main hand to redraw commissions, advance your personal weekly board and reset shopping records. Unclaimed rewards are lost. Limited to once per player per server week. Expeditions and other players are unaffected. |
| **Dawei’s Black Gold Card** | Craft it with a non-Perfect gem to upgrade that gem to Perfect. To edit one numeric affix instead, hold the card in your main hand, put the gear in your offhand and right-click the air. Put a Level II compass in your offhand for Authority Transcendence. |

In the editor, adjust the original value with the slider or cycle through up to two compatible replacements and back to the original. Replacements have a fixed roll within 40%–100% of the current rarity’s range. Weapons exclude Luck, and bows also exclude movement speed. Only dedicated digging tools recognized by Apotheosis, such as shovels and pickaxes, can roll Luck when no other compatible tool stat remains. Only a confirmed change costs a card.

<a name="reference-en"></a>
### Quick reference

<a name="weekly-en"></a>
#### Weekly missions

**You can change the requested specialty once before delivery.** Click the arrows beside Submit for a different wild specialty. Each player gets one free reroll per weekly mission cycle, separate from daily rerolls. You keep your items, other missions and weekly prize. If no alternative exists, you keep the reroll.

| Objective | Points | Primogems | Extra |
| --- | ---: | ---: | --- |
| Claim the daily completion bonus 5 times | 3 | 30 | 5 Shop Refresh Cards |
| Take 10 meals from a Farmer’s Delight Cooking Pot | 1 | 10 | — |
| Deliver 16 of the weekly ingredient | 1 | 10 | — |
| Deliver 5 of the weekly specialty | 2 | 20 | — |
| Defeat 5 Apotheosis invaders | 2 | 20 | 1 Reset Card |
| Play actively for 2 h | 3 | 30 | 1 Shop Refresh Card |
| Play actively for 6 h | 5 | 50 | 4 Shop Refresh Cards |

The six-hour goal includes the first two hours. Active time pauses after ten minutes without movement or interaction and excludes spectators, bots and Carpet shadows. Collect meals with a container or take them from the output slot. The weekly ingredient is Salt, Pepper, Cheese, Sausage or Jam from Teyvat’s Delight.

<a name="offers-en"></a>
#### Daily Shop

| Slot | Offer | Chance | Primogems | Also required | Limit |
| --- | --- | ---: | ---: | --- | ---: |
| 1 | Normal or Flawless gem | 49% each | 32 | 10 Mora | 2 |
| 1 | Perfect gem | 2% | 64 | 4 Stella Quantum Gems¹ | 1 |
| 2 | Standard gear, 1–3 sockets | 58% | 16 | — | 1 |
| 2 | Standard gear, 4 sockets | 30% | 24 | — | 1 |
| 2 | Netherite, 4 sockets | 7.5% | 48 | — | 1 |
| 2 | Warden, 4 sockets² | 2.5% | 48 | — | 1 |
| 2 | Mace, 4 sockets | 2% | 64 | 1 Heavy Core | 1 |
| 3 | Diamond gear or CIR materials | — | 16 | 10 Mora | 2 |
| 4 | 8 Luminous Crystal Shards | 45% | 6 | 5 Mora | 2 |
| 4 | 8 Arcane Sands | 35% | 12 | 10 Mora | 2 |
| 4 | 8 Godforged Pearls | 20% | 24 | 20 Mora | 2 |

¹ If the gem is unavailable, pay 4 Netherite Ingots instead.<br>
² Without Deeper and Darker, this roll gives standard four-socket gear.

<details>
<summary>Equipment, material pools and card drops</summary>

- **Gems** whose minimum purity is higher than Cracked have double weight. **Mythic gear** checks enchantment support, equipment slots and conflicts. The Mace always rolls critical chance, critical damage and entity interaction range.
- **Slot 3** uses the CIR pool when both `kubejs:eternal_certus_gem` and `kubejs:redstone_reinforce_gem` exist. Otherwise it offers diamond gear with equal odds of Common, Uncommon, Rare or Epic rarity.

| CIR roll | Fallback |
| --- | --- |
| 1 Eternal Certus Gem | Diamond gear |
| 16 Redstone Reinforcement Gems | Diamond gear |
| 16 Degeneration Gems | 8 Ghast Tears |
| 8 Ancient Debris Dust | 8 Netherite Scrap |

Only limited, in-stock, non-lottery Daily Shop offers can be locked. Hover over the lock to check the time left. During the final two hours, Katheryne sends a chat reminder every 15 minutes while you are online. If you join during this window, the first reminder arrives 10 seconds after login. With **less than 2 hours left**, spend another Shop Lock Card to add 24 hours to the original expiry time. The lock ends when it expires or the item sells out. The offer stays until the next refresh. Perfect gems follow their own timer.

Each chest below can roll at most one card. Positive Luck only increases the chance.

| Chest | Card | Base | Per Luck point | Cap |
| --- | --- | ---: | ---: | ---: |
| Buried treasure | Dawei’s Black Gold Card | 10% | +2% | 50% |
| Village | Shop Lock Card | 0.5% | +0.1% | 2.5% |

</details>

<details>
<summary>Regular shop and regional prices</summary>

Both shops show six rows when the window is tall enough, with a separate space for feedback and the countdown. Valid purchases received on the server tick of the daily restock use the previous offer and price. If you are browsing, a one-second spinner appears while new stock loads. Locked offers and protected Perfect gems stay visible.

New compasses and the NRE (Menu 30) have Epic rarity. The compass fits the Curios charm slot. Hold it in your hand to scan. The regular shop sells **NRE (Menu 30)** for **42 Mora + 36 Primogems** by default, limited to one per shop day. With Curios installed, you can equip the bag in the belt slot. Hold it in your hand to use it.

Each entry below has a limit of 10 batches per shop day, except the Goat Horn (1) and Powder Snow Bucket (2). The number in parentheses is the Mora price per batch.

| Integration | Goods |
| --- | --- |
| AE2 | 8 Certus Quartz Crystals (2) · 4 Fluix Crystals (2) |
| Create | 4 Rose Quartz (2) · 8 Andesite Alloy (2) |
| ExtendedAE | 4 Entro Crystals (4) |
| ExtendedAE Plus | 2 Lattra Crystals (4) |

| Biome | Offer 1 | Offer 2 | Offer 3 |
| --- | --- | --- | --- |
| Cold | 16 Snow Blocks (1) | 4 Blue Ice (3) | 2 Campfires (2) |
| Temperate | 2 Raw Iron (2) | 2 Coal (1) | 2 Raw Gold (2) |
| Hot | 16 Smooth Sandstone (1) | 8 Glazed Terracotta (2) | 2 Dead Bushes (1) |
| Mountain or plateau | 16 Emeralds (2) | 1 random Goat Horn (5) | 1 Powder Snow Bucket (2) |

Mountains and plateaus take priority. Other biomes use base temperature, cold below 0.15 and hot at 1.0 or above. Visiting another Katheryne in the same region keeps your purchase counts.

</details>

<details>
<summary>Villagers and Wandering Traders</summary>

| Merchant | Roll | Base trade |
| --- | --- | --- |
| Apprentice cleric | 25% to replace the gold trade | 24–36 Emeralds → 2 Mora |
| Apprentice farmer | 50% to replace a new trade | 3 Emeralds → 1 Pepper |
| Expert farmer | 50% to replace one Suspicious Stew | 2★ / 3★ dishes for 4 / 8 Emeralds |
| Master farmer | 10% on a 3★ rotation | 4★ dish for 24 Emeralds until dawn |
| Wandering Trader | 25% · One rare slot | 32 Emeralds → 1 Primogem |
| Wandering Trader | 50% · Replaces a plant or sapling if possible | 16 Emeralds → 2 Mora |
| Wandering Trader | 10% · Equal purity odds | 32 / 64 Emeralds → 1 Flawed / Normal gem |

Farmers share two servings per restock across players. Drinks and character specialties are excluded. On the first daytime restock of day 7, the chance to switch dishes is 10%. It rises to 20% on day 8 and 30% from day 9. After a switch, the dish stays for seven full game days. Promotion to Master immediately triggers a new roll. A four-star dish lasts until the next dawn. Changing dishes does not restock the offer.

Wandering Trader rolls are independent. Primogems and Mora allow five purchases each, gems one. When both gem pools are available, universal and Overworld gems share half the rolls and other dimensions receive the other half.

</details>

<a name="server-en"></a>
### For server owners

**Loot changes.** Eligible newly generated Apotheosis chest and mob loot has a 50% chance to swap affixed Netherite equipment for its diamond equivalent, retaining affixes, gems and enchantments. Shop purchases and reforging are unaffected. Invaders can use selected Twilight Forest gear. Mythic invaders can carry a Glass Sword with Curse of Vanishing. It stays out of the shop. Both pools exclude Resonarium gear.

<details>
<summary>Create filters, gem tags and KubeJS</summary>

Use a gem in a Create Attribute Filter and select `#apoth:gem/perfect` to separate Perfect gems of any type. Old `#minecraft:apothgem/…` attributes migrate on read, even inside List Filters. Slots, allow/deny settings and inversion are preserved.

| Tag | Purity | Types in the [CIR catalog](gem-tags.json) |
| --- | --- | ---: |
| `#apoth:gem/cracked` | Cracked | 13 |
| `#apoth:gem/chipped` | Chipped | 13 |
| `#apoth:gem/flawed` | Flawed | 21 |
| `#apoth:gem/normal` | Normal | 22 |
| `#apoth:gem/flawless` | Flawless | 23 |
| `#apoth:gem/perfect` | Perfect | 23 |

All Apotheosis gems share `apotheosis:gem`. The add-on checks components on each stack, so an item ID alone cannot tell purities apart. Standard recipe ingredients use component predicates. In KubeJS, test a stack with `Ingredient.of('#apoth:gem/perfect').test(stack)`.

</details>

<details>
<summary>Active playtime, scoreboard and saved data</summary>

Create the objective below to count new active seconds. For historical rankings and offline players, install the [MCDR integration](integrations/mcdr/README.md) for Stats Helper 7.5.1 and use `!!stats scoreboard custom onlineTime`.

```mcfunction
/scoreboard objectives add onlineTime minecraft.custom:cir_daily_shop.online_time {"text":"Active Playtime"}
/scoreboard objectives setdisplay sidebar onlineTime
```

- `minecraft:custom` → `cir_daily_shop:online_time` holds lifetime active seconds. The server samples up to two players per tick, normally once per player every 20 ticks.
- `data/teyvatshop_expeditions.dat` stores daily routes, return times and unclaimed results by player UUID.
- `data/teyvatshop_compass_numbers.dat` stores issued IDs, levels, successful search counts, ascension deadlines and durability loss. Item components carry the ID, level and search progress. Create list filters with matching data enabled compare all three, while item-only mode matches both Levels I and II. The ascended form has a separate item ID.
- Scans cover chunks already sent to the player and never request new ones. Players share a round-robin budget of two chunks per tick, reduced to one when smoothed tick time reaches 40 ms. Cave scans collectively use at most one of those slots per tick.
- `data/cir_daily_shop_weekly.dat` stores weekly progress and rolls by player UUID.
- `data/cir_daily_shop_farmer_dishes.dat` tracks only expert and master farmers with a dish offer.
- `cir_online_time.py` is an optional [MCDR plugin](integrations/mcdr/README.md).

</details>

<details>
<summary>Pack configuration</summary>

The daily shop checks for enabled gold, iron, and diamond equipment pools in that order before replacing the first three offers. The new rarity material slot follows the third offer. Later offers keep their order. The regular shop skips items already listed, including disabled offers. See the equipment pools in [mythic_gear.json](src/main/resources/data/cir_daily_shop/tags/item/mythic_gear.json) and [diamond_gear.json](src/main/resources/data/cir_daily_shop/tags/item/diamond_gear.json).

</details>

<details>
<summary>Build and tests</summary>

Use Python 3.11+ and JDK 21. Supply a single-line, platform-separated development classpath for mapped, NeoForge-patched Minecraft 1.21.1 including MixinExtras. The mod directory must include Teyvat’s Delight, Apotheosis, Apothic Enchanting, Placebo and Apothic Attributes. Include the Curios API on the development classpath for compilation. Curios is optional at runtime. Offline checks also inspect Create 6.0.10. Pass `--kubejs` to include local gem overrides.

```sh
python build.py --mods /path/to/mods --jdk /path/to/jdk-21 --classpath-file /path/to/classpath.txt
python tests/check.py --mods /path/to/mods --jdk /path/to/jdk-21 --gson /path/to/gson-2.10.1.jar
```

[Server GameTests](tests/gametest) run as a separate test mod. Compile its Java sources against the development classpath and add-on classes, copy the test resources into the output, and load both class directories on an isolated NeoForge 1.21.1 GameTest server. Use stock Teyvat’s Delight settings and `-Dneoforge.enabledGameTestNamespaces=cir_daily_test`. The suite covers purchase limits, multiplayer isolation, mission payouts, save data, playtime, trades, and installed integrations. Check the client interface in game separately.

</details>

### Credits and license

**Real_Infinistar** maintains this independent, unofficial add-on for [Teyvat’s Delight](https://github.com/Gu0che/teyvat-delight-neoforge) and [Apotheosis](https://www.curseforge.com/minecraft/mc-mods/apotheosis). The project’s original code, interface, text and artwork are shared under the [MIT License](LICENSE). Third-party assets shown in screenshots remain subject to their owners’ terms, including the [Teyvat’s Delight asset license](https://github.com/Gu0che/teyvat-delight-neoforge/blob/main/ASSETS_LICENSE.md). Code and cover art were created with AI assistance.

<p align="center">
  <a href="#top"><kbd>　Back to top ↑　</kbd></a> &nbsp; <a href="#简体中文"><kbd>　简体中文 ↑　</kbd></a>
</p>
