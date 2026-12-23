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
