# 1.4.1 · Teyvat Apoth Shop

## 简体中文

**服务端必须更新至 1.4.1，已安装 1.4.0 的多人游戏客户端无需更新。**

修复凯瑟琳偶尔拒绝发放已完成任务奖励的问题。以前，点击领取后如果背包物品或其他进度恰好同步，界面可能提示“页面已更新”或“任务进度已更新”。现在，只要对应奖励仍然有效，就能正常领取。

- 覆盖每日委托、每日全清奖励、每周任务和每周总奖励，包括钓鱼 5/5 和击败神化入侵者 5/5 的情况。
- 保留重复领取和过期请求检查。奖励数量、存档格式和网络协议均未改变。

服主请正常停服，用 `teyvat_shop-1.4.1.jar` 替换旧版商店 JAR，再启动服务器。单人游戏由本机运行内置服务端，需要在本机更新才能获得修复。

## English

**Servers must update to 1.4.1. Multiplayer clients running 1.4.0 do not need to update.**

Fixed an issue where Katheryne could reject a valid reward claim if an inventory or progress update arrived while the click was in transit. The menu could ask you to try again even when the task showed 5/5.

- Covers individual daily commissions, the daily completion bonus, weekly missions and the weekly reward bundle. This includes fishing and defeating Apotheosis invaders.
- Duplicate and expired claims are still rejected. Reward amounts, save data and the network protocol are unchanged.

Stop the server, replace the previous shop JAR with `teyvat_shop-1.4.1.jar`, then start the server. Single-player users need to update locally because the integrated server runs on their machine.

# 1.4.0 · Teyvat Apoth Shop

## 简体中文

### 寻宝罗盘

在凯瑟琳的常规商店花 **64 原石和 64 摩拉** 买一只罗盘。手持右键开始搜索，动作栏显示进度。听到两声提示音后，只有你能看到默认持续 60 秒的透墙标记。

- **地表采集**　露天使用时，青色轮廓勾勒石珀、珊瑚珍珠等物产，星螺、空羽蛾等生物亮起黄色描边。
- **洞穴寻宝**　低于 Y=63、头顶有树叶和原木以外的遮挡，或离开主世界时自动切换。在以你为中心的 5×5 区块中优先寻找最近的未开启战利品箱，以金色勾边。没有这样的宝箱时，改为标出最近的一块钻石矿或远古残骸。I、II 级每次只显示一个目标。
- **自动升级**　新购罗盘为史诗紫色 I 级，冷却 10 分钟。两种模式共用进度，一次完整搜索找到至少一个目标就计 1 次。第 5 次成功时升至神话金色 II 级，当次冷却减为 5 分钟。空扫照常冷却，不计升级进度。
- **物品数据**　罗盘无法堆叠，每人最多携带 1 个，含 Curios 护符槽。编号、等级和进度随罗盘保存。机械动力列表过滤器开启「匹配物品属性」后会比较这些数据。
- **冷却和区域**　玩家和罗盘都要等冷却结束。与本维度每个已扫区块的横纵区块距离之和须至少为 3。重启服务器会清除冷却和已扫区域，保留物品进度。

### 位格超越-寻宝罗盘

主手拿大伟黑金卡，副手拿 II 级寻宝罗盘，对空右键打开「位格超越」。确认后消耗 1 张卡，取消或按 Esc 不消耗。罗盘保留原编号，变为独立物品 `teyvatshop:ascended_treasure_compass`，名称呈完美宝石的彩虹色，带附魔光晕和耐久条。

- **冷却缩短至 2 分 30 秒**。洞穴搜索优先标记最近的两个未开启战利品箱。若只有一个，就只标记它。没有宝箱时，找到最近的目标矿石，标记它所在区块的全部钻石矿和远古残骸。
- **地表物产和矿石标记持续 2 分钟**，宝箱标记仍为 1 分钟。
- **每次启动搜索有 30% 概率引来落雷**。雷击锁定使用者，避雷针无法转移。罗盘每次损失 10 点耐久。总耐久 100 点，不能附魔或修复，可承受 9 次雷击，第 10 次直接损毁。
- **超越持续 7 个现实日**。随身携带时，红色「终焉计时」显示剩余天数和小时。放进容器会显示「已停止计时（但是天空岛不这么认为）」。离线和存放时间照常计入期限，取出时补算。到期仍完好的罗盘恢复为原编号的 II 级。

### 其他改进

- 凯瑟琳新增寻宝罗盘问答，涵盖地表与洞穴搜索、升级、超越、天罚和存放。大伟黑金卡已补充超越提示。每周任务积分条可查看领奖门槛和剩余时间。
- 修复未安装暮色森林时的神化分类错误和霜冻联动警告。叁零式·便携营养袋改为史诗品质，可装备在 Curios 腰带槽。
- 搜索只读取已发送给玩家的区块，全服每刻最多扫描 2 个区块，平滑 MSPT 达 40 时降至 1 个。洞穴搜索每刻最多扫描 1 个区块。

客户端和服务端请同步更新，仅保留 `teyvat_shop-1.4.0.jar`。

## English

### Treasure Compass

Visit Katheryne’s regular shop and spend **64 Primogems and 64 Mora** on a Treasure Compass. Hold it and right-click to start a search. Watch the action bar for progress. After two chimes, private outlines remain visible through walls for 60 seconds by default.

- **Surface Survey** highlights resources such as Cor Lapis and Sango Pearls in cyan. Creatures such as Starconches glow yellow.
- **Cave Treasure Hunt** activates below Y=63, under cover other than leaves or logs, or outside the Overworld. It outlines the nearest unopened loot chest in gold within a 5×5 chunk area. If none are available, it highlights the nearest diamond ore or ancient debris in cyan. Levels I and II show one target per search.
- **Automatic upgrades** start with a purple Epic Level I compass and a 10-minute cooldown. A completed search that finds one or more targets counts once in either mode. Your fifth success turns the name Mythic gold and immediately starts the shorter Level II cooldown of 5 minutes. Empty searches still trigger a cooldown.
- **Item data** includes the compass ID, level and progress. Create list filters compare these values when data matching is enabled. Compasses do not stack. You can carry one, including the Curios charm slot.
- **Cooldown and coverage** apply across both modes. Both you and the compass must recharge. Stay at least three chunks from each chunk it has surveyed in the current dimension, adding the distances along X and Z. Restarting the server clears cooldowns and coverage while keeping item progress.

### Authority Transcendence - Treasure Compass

Hold Dawei’s Black Gold Card in your main hand and a Level II compass in your offhand. Right-click the air and confirm to spend one card. Cancel or press Esc to keep it. The compass keeps its number and becomes a separate item, `teyvatshop:ascended_treasure_compass`, with a rainbow name, an enchantment glint and a durability bar.

- **Cooldown drops to 2 minutes 30 seconds.** Cave searches mark up to two of the nearest unopened loot chests. Even a single chest takes priority. If none are found, the compass locates the nearest qualifying ore and marks all diamond ore and ancient debris in that chunk.
- **Surface resources and ores stay highlighted for 2 minutes.** Chest outlines last 1 minute.
- **Each search has a 30% chance of lightning striking the user.** Lightning rods cannot divert the strike. Each strike costs 10 of the compass’s 100 durability. It cannot be enchanted or repaired and breaks permanently on the tenth strike.
- **Transcendence lasts 7 real days.** A red Countdown to the End shows days and hours left while you carry it. Storage pauses the display. Time in containers and time offline still count. Once the deadline passes, any surviving compass returns to Level II with its original number when carried again.

### Other changes

- Ask Katheryne about compass modes, upgrades, ascension, lightning and storage. Dawei’s Black Gold Card now explains its use with the compass. Hover over the weekly points bar to see the reward threshold and time until reset.
- Fixed an Apotheosis category error and frost integration warnings when The Twilight Forest is absent. The NRE (Menu 30) now has Epic rarity and fits the Curios belt slot.
- Surveys only read chunks already sent to the player. The server scans up to two chunks per tick, reduced to one when smoothed tick time reaches 40 ms. Cave searches use at most one chunk per tick.

Update both client and server. Remove older shop JARs and install only `teyvat_shop-1.4.0.jar`.


# 1.3.2 · 已撤回 / Withdrawn (archive)

## 简体中文

- 修复未安装暮色森林时的神化物品分类错误和两条霜冻联动警告。安装暮色森林时，链锤分类和霜冻伤害判定继续生效。
- 修复每周任务操作提示遮住倒计时后难以查看剩余时间的问题。悬停积分进度条即可查看领奖门槛和距重置的时间，不足一天时显示小时和分钟。
- 凯瑟琳的常规商店新增**寻宝罗盘**，默认售价为 64 原石和 64 摩拉，每个商店日限购 1 个。手持罗盘在露天处右键，扫描自己已加载范围内的提瓦特物产。动作栏显示进度，双响后以青色标记方块、金色标记生物，持续 60 秒。
- 每只罗盘都有独立编号和 12,000 游戏刻冷却。冷却结束后，所在区块与该罗盘在当前维度扫过的任一区块须相距至少 3 个区块，横纵距离相加。服务器重启会清除冷却和扫描记录，保留编号。
- 全服每刻最多扫描 2 个区块，平滑 MSPT 达到 40 时降至 1 个。多个玩家同时扫描时轮流处理。
- 寻宝罗盘和叁零式·便携营养袋均为史诗品质。安装 Curios 后可分别佩戴在护符槽和腰带槽。凯瑟琳的问答新增分级指引，涵盖罗盘、采集、食物制作与提交、元素委托和商店规则。


## English

- Fixed an Apotheosis item category error and two frost integration warnings when The Twilight Forest is absent. The Block and Chain category and frost damage tracking still work when the mod is installed.
- Hover over the weekly points bar to see the reward threshold and time until reset, even while a status message covers the timer. The final day shows hours and minutes.
- Added the **Treasure Compass** to Katheryne’s regular shop for 64 Primogems and 64 Mora by default, limited to one per shop day. Right-click under open sky to search chunks already loaded for you. The action bar shows progress. After two chimes, cyan markers highlight blocks and gold markers highlight creatures for 60 seconds.
- Each compass has a unique number and a 12,000-tick cooldown. Once ready, it requires a distance of at least three chunks from every chunk it has surveyed in the current dimension. Add the distances along X and Z. Restarting the server clears cooldowns and survey history while preserving compass numbers.
- Scans share a server-wide budget of two chunks per tick, dropping to one when smoothed tick time reaches 40 ms. Concurrent scans take turns.
- The Treasure Compass and NRE (Menu 30) now have Epic rarity and fit the Curios charm and belt slots respectively. Katheryne’s help now groups follow-up questions about gathering, the compass, cooking, deliveries, elemental commissions and shop rules.


# 1.3.1 · Teyvat Apoth Shop

## 简体中文

- 修复切换商店标签时的白闪。商店默认显示 6 行，底部单独保留反馈和倒计时空间，小窗口仍可滚动。
- 换日当刻，服务端按刷新前的商品、售价和限购结算有效交易。浏览中的货架用 1 秒加载动画过渡。已锁定的商品和受独立计时保护的完美宝石保留原库存与计时。
- 修复商店刷新卡和重置卡可能重置完美宝石计时的问题。用锁定卡锁住完美宝石时暂停其独立计时，到期后继续。
- 锁定卡每次生效 24 小时，离线计时。剩余不足 2 小时可消耗一张卡，从原到期时间续加 24 小时。到期或售罄后解除锁定，下次刷新时换货。旧版无期限锁定从首次升级读取起保留 24 小时。
- 锁定剩余不足 2 小时时，在线玩家每 15 分钟收到聊天提醒。在此期间上线，首次提醒在登录 10 秒后发送。小锁悬停提示、锁定卡说明和凯瑟琳问答同步更新。
- 叁零式·便携营养袋默认售价调整为 42 摩拉和 36 原石，每个商店日限购 1 个。安装 Curios 后可以放入腰带槽，食用操作仍需手持。
- 大伟黑金卡仅在纯挖掘工具没有其他合法替换词缀时提供幸运值。武器和兼作武器的工具仍排除幸运值。保留其他模组对实际属性的调整。
- 模组列表显示名改为 Teyvat Apoth Shop。模组 ID 仍为 `teyvat_shop`。

请同时更新客户端和服务端。移除旧版商店 JAR，只保留 `teyvat_shop-1.3.1.jar`。

## English

- Fixed the bright flash when switching shop tabs. Both shops fit six rows at standard GUI sizes, with room for purchase feedback and the timer. Short windows retain scrolling.
- Valid purchases received during the server's restock tick now use the previous item, price and stock limit. When browsing, a one-second spinner replaces only the rows being refreshed. Locked items and protected Perfect gems remain visible.
- Fixed Perfect gem timers across day changes, Shop Refresh Cards and Reset Cards. A paid lock pauses the independent gem timer until the lock expires.
- Shop Lock Cards last 24 real hours, including time offline. With less than two hours left, another card adds 24 hours to the existing deadline. Expired or sold-out offers unlock and rotate at the next restock. Legacy locks receive 24 hours when first loaded after upgrading.
- During the final two hours, online players receive chat reminders every 15 minutes. Joining during this period triggers a reminder after 10 seconds. Hover over the lock for the time left. Updated card tooltips and Katheryne’s help.
- NRE (Menu 30) now costs 42 Mora and 36 Primogems by default, limited to one per shop day. It fits the Curios belt slot. Hold the bag to eat from it.
- The Black Gold Card offers Luck as a last resort for dedicated digging tools with no other valid replacement. Weapons and hybrid weapons are excluded. Other mods’ stat scaling remains intact.
- The mod list now displays Teyvat Apoth Shop. The mod ID remains `teyvat_shop`.

Update both client and server. Remove older shop JARs and install only `teyvat_shop-1.3.1.jar`.

# 1.3.0 · Release / 正式版

## English

### Fixes since 1.2.1

- A Shop Lock Card confirmation now stays valid through inventory and commission updates. Replaced or sold-out offers reject stale clicks without taking a card. Daily restocks, Shop Refresh Cards and Reset Cards preserve locked items and their remaining stock until sold out.
- Fixed missing Channeling lightning credit. A bolt counts once per target, and the trident's physical hit is excluded.
- Corrected enchantment and equipment compatibility in the Daily Shop and Black Gold Card editor. Bows no longer roll movement speed or luck. Resonarium gear is excluded from shop and invader rolls.

### Guild and shop

- Change the weekly specialty request once per personal weekly mission cycle, before handing it in. The replacement is different, costs nothing and keeps your other missions and rewards intact.
- The add-on now has up to 34 daily commissions. The three newest Create commissions each request one finished item, a Blaze Cake, a Sweet Roll or a bottle of Builder's Tea.
- Katheryne's dialogue separates missions and shops. Subtopics link back to the question list, with new help on stock timers and cards. Send up to two expedition teams or scout bosses and Apotheosis invaders in loaded chunks.
- Added regional stock, a rotating slot for Apotheosis rarity materials and cards for refreshing shops and locking offers.

Install `teyvat_shop-1.3.0.jar` on both sides. Remove the older shop JAR first. Requires Minecraft 1.21.1, NeoForge 21.1.267 or later in the 21.1 series, Teyvat’s Delight 1.2.1 and Apotheosis 8.9.0 or later in the 8.x series, with their dependencies.

## 简体中文

### 自 1.2.1 以来的修复

- 修复背包或委托同步导致锁定卡误报「页面已更新」的问题。换货或售罄后，旧确认不会扣卡。换日、商店刷新卡与重置卡均保留已锁定的商品和剩余购买次数，直至售罄。
- 修复引雷三叉戟的闪电伤害漏计。每道闪电对同一目标只计一次，三叉戟的物理伤害不计入。
- 修正每日商店的附魔适配和黑金卡的词缀候选。弓不再抽到移动速度或幸运值。商店与入侵者装备池移除谐振系列。

### 委托与商店

- 每轮个人周任务可在提交前免费更换一次指定特产，必定换成另一种。其他任务、奖励和背包物品保持不变。
- 本附属共提供最多 34 条每日委托。最新三条机械动力委托分别提交一个烈焰蛋糕、一个甜甜卷或一瓶建筑工茶饮。
- 凯瑟琳将任务与商店分开。子问答新增「还有其他的问题」入口，补充商店刷新和用卡说明。探索派遣最多可同时派出两队，强敌侦查可寻找已加载区块内的首领和神化入侵者。
- 新增地区限定商品、神化珍宝材料栏位、商店刷新卡和锁定卡。

请移除旧版商店，在客户端和服务端安装 `teyvat_shop-1.3.0.jar`。需要 Minecraft 1.21.1、NeoForge 21.1.267 或更高的 21.1 系列版本、提瓦特乐事 1.2.1、神化 8.9.0 或更高的 8.x 系列版本及相应前置模组。

# 1.3.0beta · Prerelease / 测试版

## English

- Fixed Channeling credit when a trident hit blocks its own lightning through damage cooldown. Each bolt counts once per target. Physical damage and natural lightning still give no credit.
- Mythic shop gear now checks the enchantment’s supported items, active equipment slots and conflicts. Invalid saved offers are replaced without resetting purchase counts. Removed Resonarium equipment from the shop and invader pools. Warden gear remains available.
- Black Gold Card replacements now match the equipment type. Bows no longer roll luck or movement speed.
- Fixed both card refresh paths so locked daily offers keep their rolled items and remaining purchases. A Shop Lock Card reserves one offer until it sells out. Buy one per regular shop refresh for 10 Mora or find one in a village chest. Luck increases the chance only.
- Scout bosses and Apotheosis invaders across all loaded areas of your dimension. A spinner shows scan progress. Reports include distance and coordinates, with a five-minute cooldown after each scan. Invader beams match their rarity and boss beams are red. Markers end on death, disappearance or after 6,000 game ticks. Confirm a payment of 5 Mora for a private tracking beam and updates every 100 ticks. Only a natural despawn refunds the fee. Tracking does not load chunks.
- Separated Katheryne’s shops from daily and weekly missions. The question-mark speech bubble opens seven help topics, including guides to special harvests, planting and all four field recipes. Elemental help covers the new Anemo task to knock back five different enemies with Wind Burst or Wind Charges. Her dialogue includes a personal farewell and a choice of destinations. Added Minecraft-style panels, slots and controls throughout the guild.
- Added two expedition teams per player. Three gathering routes and three local specialties rotate at 04:00 server time. Assignments continue offline and carry over until collected.
- Added 24 repeatable daily commissions with original stories in English, Simplified Chinese and Traditional Chinese. The pool now has up to 31 add-on commissions. Linked deliveries appear only with their required mod. New equipment commissions leave worn armor and offhand items alone.
- Added a scrolling Regional Exclusives section to the regular shop. Katheryne’s biome determines the three offers. Mountain and plateau shops sell 16 Emeralds for 2 Mora, a random Goat Horn for 5 and a Powder Snow Bucket for 2.
- Added a fourth Daily Shop slot for 8 Luminous Crystal Shards (45%), Arcane Sands (35%) or Godforged Pearls (20%). Each player can buy two batches of the same material per refresh for 6/12/24 Primogems and 5/10/20 Mora per batch, respectively.
- Doubled the Mora price of all six add-on materials in Katheryne’s regular shop. AE2 and Create batches now cost 2 Mora each. ExtendedAE and ExtendedAE Plus batches cost 4. Batch sizes and daily limits are unchanged.
- Claim 1, 4 and 5 Shop Refresh Cards from the weekly 2-hour, 6-hour and five daily bonus objectives. Use one on Katheryne to reroll both shops without touching quests, or on a Wandering Trader to restock sold-out offers except Apotheosis gems. Successful refreshes show a localized action bar message.
- Use the refresh icon next to Submit to replace one unfinished daily commission. Each player gets two rerolls per shop day, once per row. A reroll clears progress on that row only. Paid, completed, claimable, important and urgent commissions are protected. Empty pools cost no reroll.

## 简体中文

- 修复引雷三叉戟的物理命中触发受伤冷却，导致后续雷击漏计的问题。同一道闪电对每个目标最多计一次，物理伤害和自然雷击仍不计入。
- 修复神话装备附魔与物品、穿戴部位不匹配的问题，排除冲突附魔。旧商店只重抽异常商品，保留限购记录。商店与入侵者装备池移除谐振系列，保留监守者系列。
- 大伟黑金卡的候选属性按装备类型筛选，弓不再刷出幸运和移动速度。
- 修正商店刷新卡与重置卡对锁定商品的处理，两种操作都保留锁定商品和剩余次数。新增锁定卡，点击每日商品旁的小锁并确认后可锁定至售罄。常规商店每轮限购 1 张，售价 10 摩拉。村庄宝箱小概率生成，幸运只提高概率。
- 新增强敌侦查，覆盖当前维度已加载的全部区域。扫描时显示「追踪中」，完成后按距离分页并开始 5 分钟冷却。神化入侵者的追踪光束随品质变色，首领光束为红色。选中后标记坐标，目标死亡、消失或满 6000 游戏刻自动解除。确认支付 5 摩拉可开启私人追踪光束，每 100 游戏刻更新坐标。只在目标自然刷退时退款。
- 凯瑟琳新增对话入口，点击像素问号气泡可查看七组问答，含特产采集、种植、四种专用田的合成方法和四种元素委托的独立说明，告别时会叫出玩家名字。委托和商店分为两个独立页面，对话及相关界面采用 Minecraft 风格的面板、槽位和按钮。
- 新增探索派遣。每人两支队伍，按服务器当地时间每天 04:00 刷出 3 项采集与 3 项特产，离线计时，跨日保留至领取。
- 新增 24 项每日委托，包含风元素击退、单次高伤、施加效果、神化入侵者、唱片、播种、材料和指定装备。附属委托总计最多 31 项，提供简中、繁中、英文故事。联动交付随模组启用，新装备委托不会扣除已穿戴的护甲与副手物品。
- 常规商店底部新增随商品滚动的「地区限定」栏，按凯瑟琳所在群系展示三种商品。高原山地出售 16 个绿宝石（2 摩拉）、随机山羊角（5 摩拉）和细雪桶（2 摩拉）。
- 每日商店第四栏每轮随机出售发光水晶碎片（45%）、玄奥沙（35%）或神铸珍珠（20%）。每份 8 个，每人限购 2 份。三档售价依次为 6 原石加 5 摩拉、12 原石加 10 摩拉、24 原石加 20 摩拉。
- 凯瑟琳常规商店新增的六种材料售价翻倍。AE2 和机械动力材料每份 2 摩拉，ExtendedAE 和 ExtendedAE Plus 材料每份 4 摩拉。每份数量和每日限购不变。
- 每周活跃 2 小时、6 小时和领取 5 次每日全清奖励，分别额外获得 1、4、5 张商店刷新卡。右键凯瑟琳可刷新两家商店并保留任务，右键流浪商人可补满已售罄的非神化宝石交易。刷新成功时，动作栏会用玩家的语言提示。
- 每日委托的提交按钮左侧新增刷新图标。每名玩家每个商店游戏日可刷新两次，每条限一次。刷新只清空该条进度，无替代委托时不扣次数。已交付、已完成、待领奖、重要及紧急委托受保护。

# 1.2.1 · Release / 正式版

### Bug fixes

- Fixed a bug that counted claiming the daily bonus as another daily commission. Claiming it now advances only the weekly bonus objective.
- Fixed duplicate commissions and boards that grew to five or six entries. With default settings, the daily board now holds four distinct commissions, including the welcome commission when present. Existing boards are repaired without losing unclaimed daily bonuses.
- Restored NPC names that appeared as squares in commission and advancement descriptions.

### New commission

- Deal 50 lightning damage. Channeling strikes, Cataclysm lightning and Apotheosis Thunderstruck splash count. Physical hits and natural lightning are excluded.

**Update both sides.** Upgrading from the 1.2.0 release keeps your shop records and weekly progress.

### 问题修复

- 修复领取每日全清奖励被重复计为完成一次每日委托的问题。领取奖励只推进对应的每周任务。
- 修复委托重复和列表增至五六项的问题。默认每天固定四项不同的委托，欢迎委托出现时也占一格。升级会自动修复旧列表，保留未领取的全清奖励。
- 修复部分委托和进度描述中角色姓名显示为方框的问题。

### 新增委托

- 「请勿在馆内引雷」要求累计造成 50 点雷电伤害。引雷三叉戟的闪电、灾变武器的雷击和神化雷鸣溅射均计入，物理直伤和自然雷击不计。

**请同步更新客户端与服务端。** 从 1.2.0 正式版升级会保留商店记录和每周进度。

# 1.2.0 · Release / 正式版

## Upgrading from 1.1.0

Install the same build on clients and servers. Remove the old `cir_daily_shop` JAR before installing `teyvat_shop-1.2.0.jar`. Back up your world before the one-time reset described below.

- Katheryne offers four ordinary commissions per in-game day by default, a 10-Primogem completion bonus, and seven weekly missions. At 10 points, claim 160 Primogems, 100 Mora, 10 of one random Local Specialty and a Black Gold Card.
- The Daily Shop adds Perfect gems, a 40-tick Mythic gear reveal and new material offers. Create filters migrate the old gem tags. Farmers sell rotating dishes, and the weekly invader mission grants a Reset Card.

## 从 1.1.0 升级

请先备份存档，移除旧的 `cir_daily_shop`，在客户端和服务端安装相同的 `teyvat_shop-1.2.0.jar`。首次升级的数据重置范围见下文。

- 凯瑟琳默认每个游戏日提供四项普通委托，完成四项可额外领取 10 原石。新增七项每周任务，累计 10 分可领取 160 原石、100 摩拉、10 个同种随机特产和一张大伟黑金卡。
- 每日商店新增完美宝石、40 刻神话装备揭晓和材料选项。机械动力过滤器自动迁移旧宝石标签。农民可轮换出售料理，每周入侵者任务提供重置卡。

## Changes since beta-3 / 测试版后的调整

- Wandering traders roll once for a **25%** chance to replace one random rare sale with 1 Primogem for 32 emeralds. They independently have a **50%** chance to sell 2 Mora for 16 emeralds in place of a random plant or sapling, or in an extra slot if none are present. Both trades allow 5 purchases. Existing Mora sales keep their used stock.
- Hold the Black Gold Card in your main hand and the equipment in your offhand. Adjust the original stat or cycle through two pre-rolled replacements with fixed 40%–100% rolls. Update both client and server for the new card editor.
- Restored the daily commission names and descriptions. Hover over Incomplete to see the objectives, progress and rewards. Weekly mission updates appear on the action bar, except for active playtime.
- The weekly Cooking Pot mission counts 10 successful servings. Opening the menu gives no progress.
- Primogem Blocks, Primogem Knives and Dawei’s Black Gold Card share the Perfect rainbow name color. Mora Blocks and Reset Cards share the Mythic gold name color. Both cards appear in the Teyvat’s Delight creative tab.
- **Back up your world before upgrading.** On first load, 1.2.0 resets Katheryne commissions, shop stock, purchase and wish records, and weekly progress from older versions including beta-3. Player inventories are preserved.

- 流浪商人有 **25%** 概率随机替换一格稀有交易，32 个绿宝石换 1 原石。另有 **50%** 概率出售摩拉，16 个绿宝石换 2 摩拉，随机移除一项植物或树苗交易，没有可替换项时直接追加。两项均限购 5 次，旧摩拉交易保留已购次数。
- 黑金卡仅支持主手持卡、副手持装备。调整原属性和更换属性互斥，两个随机候选的数值档位固定在 40%–100%。黑金卡编辑界面需要客户端和服务端同步更新。
- 每日委托列表恢复名称和简介。将鼠标移到「未完成」上可查看目标、进度和奖励。除活跃时长外，每周任务的进度和达标通知会显示在动作栏。
- 每周任务「使用厨锅烹饪」按成功取餐 10 次结算，打开界面不计次数。
- 原石块、原石刀和大伟黑金卡沿用原石的完美彩虹色，摩拉块和重置卡沿用摩拉的神话金色。两张卡均已加入提瓦特乐事创造物品栏。
- **升级前请备份存档。** 从旧版（含 beta-3）首次进入正式版时，一次性重置凯瑟琳委托、商店库存、购买与祈愿记录及每周进度。玩家背包保留。

# 1.2.0beta-3 · Local test / 本地测试版

- The mod is now `teyvat_shop`. Remove the old `cir_daily_shop` JAR on both sides. Existing stat IDs, save keys and shop conditions remain supported.
- Added Dawei’s Black Gold Card to the weekly bonus and buried treasure. Edit one compatible Apotheosis stat or upgrade a gem to Perfect. Buried treasure rolls once at 10% plus 2 percentage points per positive Luck, up to 50%, with a maximum of one card.
- Claim a Reset Card with the weekly invader reward. Hold it in your main hand and right-click Katheryne to refresh your commissions, missions, shop stock and purchases once per calendar week. Claim outstanding rewards first.
- Farmers now sell up to two servings per restock. Each 2★, 3★ or 4★ serving costs 4, 8 or 24 emeralds respectively. Existing offers update when the farmer loads, preserving purchases and the rotation schedule.
- Daily commissions now use the weekly mission layout. Each row shows the objective, reward and progress. Hover for all requirements and rewards, or click the objective to read the story.
- The Daily Shop excludes the Twilight Forest Glass Sword and equipment with `creative` or `command` in its item ID path. Existing restricted offers are rerolled without resetting purchase limits. Mythic invaders can still wield Glass Swords with Curse of Vanishing.

- 模组更名为 `teyvat_shop`，双端升级时请移除旧版 `cir_daily_shop`。保留原有统计和存档键，兼容旧版商店条件。
- 新增大伟黑金卡，可编辑一条神化属性或将宝石升级为完美品质。每周总奖励新增 1 张。埋藏的宝藏有 10% 概率出现 1 张，每点正幸运增加 2 个百分点，最高 50%。
- 每周入侵者任务奖励新增 1 张重置卡。主手持卡右键凯瑟琳可刷新个人委托、每周任务、两类商店及购买记录，每自然周限用 1 次。使用前请先领取待领奖励。
- 农民出售的二星、三星和四星料理每份基础价格分别调整为 4、8、24 个绿宝石，每次补货限购 2 份。农民加载时自动更新旧交易，保留已购买次数和换菜进度。
- 每日委托改用每周任务的单行布局，直接显示目标、奖励和进度。悬停查看全部条件与奖励，点击目标仍可阅读剧情。
- 每日商店禁售暮色森林玻璃剑，以及物品 ID 路径含 `creative` 或 `command` 的装备。已刷出的禁售商品将单独重抽，保留限购记录。神话入侵者仍可装备玻璃剑，且必带消失诅咒。

# 1.2.0beta-2

## English

**Upgrade notice.** The first load clears old Katheryne commissions, shop stock, limits, wish records and beta weekly progress for all players, including offline players. Player inventories and other world data stay intact.

- The four standard tabs fit on one page. Switching back from Weekly Missions no longer depends on a reward claim or an unrelated inventory update.
- Claim each weekly mission reward in the menu. Completed objectives still count toward the weekly total. Active time uses `min` in every language.
- The weekly progress bar now labels its three rewards. The Daily Shop countdown updates while the menu stays open. Setting the world clock back preserves current purchases and no longer prevents the next daily restock.
- Apotheosis invaders can wear survival armor from Minecraft, Twilight Forest, Deeper and Darker and Cataclysm. Technology and creative-only armor are excluded. All six Traveller pieces are excluded from both invaders and the shop.
- The Daily Shop now includes 54 Twilight Forest weapons, tools and armor pieces. Without Deeper and Darker, the Warden slot becomes a standard four-socket item for 24 Primogems.
- Half of newly dropped Apotheosis Netherite affix gear becomes matching diamond gear, retaining enchantments, affixes and sockets. This applies to mob equipment drops and new Apotheosis loot rolls. Shop stock, existing gear and reforging are unaffected.
- Primogems use the rainbow name color and Mora uses Mythic gold.
- The first Daily Shop slot rolls Normal (49%), Flawless (49%) or Perfect (2%) gems. Normal and Flawless gems still cost 32 Primogems and 10 Mora each, with two purchases per day.
- Perfect gems cost 64 Primogems and 4 Stella Quantum Gems, or 4 Netherite Ingots in place of the Stella Quantum Gems when that item is absent. Each offer allows one purchase. The lock prevents rerolls until the gem is visible for two seconds. Then its own 10-minute game timer starts. Expiry rerolls just this slot across all three purities and resets its purchase limit.
- The third daily slot can offer 16 Degeneration Gems at the Redstone Reinforcement Gem price, or 8 Ancient Debris Dust at the Eternal Certus Gem price. Missing gems are replaced by 8 Ghast Tears and missing dust by 8 Netherite Scrap. Both offers cost 16 Primogems and 10 Mora per purchase, with a limit of two per refresh.
- The second Daily Shop offer reveals its name, price and equipment after 40 ticks. The question mark flashes every 10 ticks. Reopening the tab replays the reveal and keeps the same offer.

| Chance | Mythic gear with empty sockets | Price |
| --- | --- | --- |
| 58% | Standard, 1–3 sockets | 16 Primogems |
| 30% | Standard, 4 sockets | 24 Primogems |
| 7.5% | Netherite gear, 4 sockets | 48 Primogems |
| 2.5% | Warden gear, 4 sockets | 48 Primogems |
| 2% | Mace, 4 sockets | 64 Primogems and 1 Heavy Core |

With Apothic Enchanting installed, the shop uses one level 100 table roll with 100% Quanta, 100% Arcana, stability and treasure enchantments enabled. Curses are excluded. The shop then rolls Mythic affixes. Maces always include critical chance, critical damage and entity interaction range, with random values. The pool excludes Cataclysm and technology mods.

## 简体中文

**升级提醒**　首次加载时一次性重置所有玩家的旧委托、商店商品、限购记录、祈愿记录及测试版每周任务进度，包含离线玩家。玩家背包和其他世界数据保留。

- 四个默认页签同屏显示。修复从每周任务切回每日商店时，背包同步或过期回复可能导致切页失效的问题。
- 每周子任务达成后计分，原石在任务界面逐项领取。各语言的活跃时长统一使用 `min`。
- 每周任务顶部增加「奖励：」标识。每日商店打开时同步倒计时。回拨游戏时间保留已购记录，下一次到达刷新点时正常补货。
- 神化入侵者可穿戴原版、暮色森林、幽邃黑暗和灾变的生存盔甲，排除科技模组和创造、指令专属盔甲。旅行者六件不加入入侵者装备池，也不在商店出售。
- 每日商店可抽到 54 件暮色森林武器、工具和盔甲。未安装幽邃黑暗时，监守者档改为 24 原石的普通四孔装备。
- 神化生物掉落及神化额外战利品中的下界合金词条装备有一半改为对应钻石装备，保留附魔、词条和镶孔。商店抽取、现有装备和重铸不受影响。
- 原石名称使用动态彩虹色，摩拉名称使用神话品质金色。
- 每日商店第一格按普通 49%、无瑕 49%、完美 2% 抽取宝石。普通和无瑕每颗 32 原石加 10 摩拉，限购 2 颗。
- 完美宝石每轮限购 1 颗，售价 64 原石加 4 颗星辉量子宝石。未注册星辉量子宝石时，改为 64 原石加 4 个下界合金锭。挂锁只防止刷新，仍可购买。连续看到该行 2 秒后，挂锁消失并开始 10 分钟游戏时间倒计时。到期只重抽第一格，三种纯度都有机会出现，限购次数重置。
- 每日商店第三格新增 16 颗退化宝石，与红石强化石同价，缺失时改售 8 个恶魂之泪。另新增 8 份远古残骸粉，与永恒赛特斯宝石同价，缺失时改售 8 个下界合金碎片。每份售价 16 原石加 10 摩拉，每轮限购 2 份。
- 打开每日商店或看到商品刷新后，第二格显示闪烁的像素问号，装备名和价格暂时混淆。每 10 刻切换亮度，40 刻后揭晓并开放购买。重开页面只重播动画，商品不变。

| 概率 | 神话品质装备 | 价格 |
| --- | --- | --- |
| 58% | 普通装备，1–3 个空镶孔 | 16 原石 |
| 30% | 普通装备，4 个空镶孔 | 24 原石 |
| 7.5% | 下界合金装备，4 个空镶孔 | 48 原石 |
| 2.5% | 监守者装备，4 个空镶孔 | 48 原石 |
| 2% | 重锤，4 个空镶孔 | 64 原石和 1 个沉重核心 |

安装神化附魔后，先使用满级附魔台随机附魔一次，再生成神话词条。量子化和阿卡娜均为 100%，启用稳定效果，允许宝藏附魔，排除诅咒。重锤固定带有暴击率、暴击伤害和实体交互距离，数值随机。装备池排除灾变和科技模组。

# 1.2.0-beta.1

## English

**Minecraft 1.21.1 · NeoForge 21.1.267+ · Java 21**

Install the same beta on the server and clients for the weekly tab. The separate `cir_online_time.py` asset is for MCDR with Stats Helper 7.5.1.

### Shop and weekly missions

- Create, AE2, ExtendedAE and ExtendedAE Plus are optional integrations. Katheryne’s regular shop now sells 8 Certus Quartz Crystals, 4 Fluix Crystals, 4 Rose Quartz or 8 Andesite Alloy for 1 Mora per batch. For 2 Mora, buy 4 Entro Crystals or 2 Lattra Crystals. Each offer allows ten purchases per player per shop day.
- Added seven weekly missions to Katheryne. Each point pays 10 Primogems immediately on mission completion. At 10 points, claim another 160 Primogems, 100 Mora and 10 of a single random specialty from the daily shop pool.
- Weekly progress and rewards are personal and reset on Monday at 04:00 in the server’s system time zone. The daily bonus objective counts successful claims of the top-bar reward.
- Submit 16 of one weekly ingredient from Teyvat Delight. Earn 3 and 5 points at 2 and 6 active hours. Spectators, fake players, shadows and time after 10 idle minutes are excluded.
- Added a lifetime active-seconds statistic and a [Stats Helper bridge](integrations/mcdr/README.md) for `!!stats scoreboard custom onlineTime`.

### Commissions, gems and trading

- Wandering traders have a 10% chance to sell 1 Primogem for 32 emeralds in the rare trade slot, up to five times per trader. The Mora and gem rolls remain independent.
- Moved all six gem purity tags to `#apoth:gem/<purity>`. Create migrates existing attribute filters on load, including those inside list filters.
- Added three repeatable commissions. Deal 50 Cryo or Pyro damage, or submit 64 gold ingots for 10 Primogems. Elemental totals exclude the weapon’s base damage.
- With AE2 installed, Skirk offers *When Will the Foul Return?* Submit 10 Singularities for 10 Primogems.
- With Create installed, Maillardet requests 8 finished Precision Mechanisms for 10 Primogems. Hosseini offers 3 Primogems for a book with exactly one vanilla enchantment.
- Apprentice clerics can sell 2 Mora for 24–36 emeralds (25%). Apprentice farmers can sell 1 Pepper for 3 emeralds (50%). Expert farmers with suspicious stew have a 50% chance to replace one offer with a random 2★ or 3★ dish, limited to one per restock.
- Farmer dishes exclude character specialties. Daily swap chances start at 10% on day 7 and rise to 30%. Promotion to master triggers an immediate swap. Only masters swapping a three-star dish can offer a four-star dish for the day (10%).
- With stock Teyvat Delight settings, the add-on assigns four ordinary commissions per refresh and awards 10 bonus Primogems every four settlements. It leaves the parent mod and its configuration files untouched.

## 中文

**Minecraft 1.21.1 · NeoForge 21.1.267+ · Java 21**

使用每周任务页时请在服务端和客户端安装相同的测试版。单独提供的 `cir_online_time.py` 用于安装了 Stats Helper 7.5.1 的 MCDR。

### 商店与每周任务

- 机械动力、AE2、ExtendedAE 和 ExtendedAE Plus 均为可选联动。凯瑟琳常规商店每份 1 摩拉可买 8 个赛特斯石英水晶、4 个福鲁伊克斯水晶、4 个玫瑰石英或 8 个安山合金。每份 2 摩拉可买 4 个恩特罗水晶或 2 个莱卓罗水晶。每人每种每天限购 10 份。
- 凯瑟琳新增七项每周任务，每项完成时按每分 10 原石即时发放。满 10 分可另领 160 原石、100 摩拉及每日商店特产池中随机一种特产 10 个。
- 周进度和奖励按玩家独立保存，每周一凌晨 4 点按服务器系统时间重置。每日全清任务以领取每日委托页顶部奖励的次数为准。
- 材料任务每周从提瓦特乐事的盐、胡椒、奶酪、香肠和果酱中抽一种，提交 16 个。现实活跃时间达到 2 小时、6 小时分别得 3 分和 5 分。旁观、假人、接管状态与连续静止无交互满 10 分钟后的时间不计入。
- 新增活跃在线榜和 [MCDR 配套脚本](integrations/mcdr/README.md)，可使用 `!!stats scoreboard custom onlineTime` 显示累计活跃秒数。

### 委托、宝石与交易

- 流浪商人有 10% 概率在河豚桶所在的稀有交易位出售原石，32 个绿宝石换 1 颗，每名商人限购 5 次。摩拉、宝石仍各自独立判定。
- 六档宝石纯度标签迁移至 `#apoth:gem/<纯度>`。机械动力加载旧属性过滤器时自动替换标签，包含列表过滤器中的嵌套项。
- 新增「雪线上的霜痕」「侦察骑士的火力演示」「炼金术也要先有金？」三项普通委托。冰、火分别累计 50 点元素伤害，不计武器基础伤害。一次提交 64 个金锭可获得 10 原石。
- 安装 AE2 后，新增丝柯克的委托《「极恶骑」的归期》。提交 10 个奇点，获得 10 原石。
- 安装机械动力后，梅雅德的委托《动力臂也会跳舞吗？》要求提交 8 个精密构件，奖励 10 原石。胡塞尼的《魔咒要一条条学》要求提交一本仅含一条原版魔咒的附魔书，奖励 3 原石。
- 学徒牧师有 25% 概率将金锭交易换为 24–36 个绿宝石购买 2 枚摩拉。学徒农民有 50% 概率出售胡椒，3 个绿宝石换 1 个。专家农民若有谜之炖菜交易，有 50% 概率将其中一项换为随机二星或三星料理，每次补货限购 1 份。
- 排除特色料理。专家农民从第 7 天起在白天首次补货时尝试换菜，概率依次为 10%、20%、30%，换菜后锁定 7 天。晋升大师立即换菜，只有大师的三星料理换菜时有 10% 概率临时变为四星，次日换回三星。
- 使用提瓦特乐事默认配置时，附属将普通委托调整为每次刷新发放 4 项，累计结算 4 项额外获得 10 原石。无需改动本体或配置文件。

# 1.1.0

## English

**Minecraft 1.21.1 · NeoForge 21.1.267+ · Java 21**

- Added Apotheosis gems, mythic gear and CIR materials to the first three daily offers. Without both materials, the third offer becomes random diamond gear up to epic quality.
- Added two independent 10% wandering trader offers for Mora and gems. Half of gem rolls select other dimensions when both pools are available.
- Added six purity tags for Create attribute filters and recipe ingredients. The CIR catalog covers 115 legal gem and purity combinations.

## 中文

**Minecraft 1.21.1 · NeoForge 21.1.267+ · Java 21**

- 每日商店前三栏出售神化宝石、金色装备和 CIR 材料。任一材料缺失时，第三栏回退为最高紫色的随机神化钻石装备。
- 流浪商人分别有 10% 概率出售摩拉和宝石。两个来源组均可用时，有一半概率抽取非主世界宝石。
- 新增六档宝石纯度标签，支持机械动力属性过滤器和配方原料，覆盖 CIR 的 115 种合法宝石组合。
