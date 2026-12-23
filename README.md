# 提瓦特乐事-神化商店

**Teyvat Delight – Apotheosis Shop** brings Apotheosis gems and affix gear to Katheryne's daily shop. Wandering traders can sell Mora and gems, and Create attribute filters can sort gems by purity.

在凯瑟琳的每日商店购买神化宝石和词缀装备。流浪商人也可能出售摩拉和宝石，并支持使用机械动力的属性过滤器按纯度分拣宝石。

<p align="center"><img src="src/main/resources/shop-cover.png" width="420" alt="提瓦特乐事-神化商店"></p>

[Download / 下载](https://github.com/CIR-Server/Teyvat-Delight-Apotheosis-Shop/releases/latest) · [Changelog / 更新日志](CHANGELOG.md) · [Gem list / 逐项宝石清单](gem-tags.json)

## Installation / 安装

Minecraft 1.21.1, Java 21, NeoForge 21.1.267+ in the 21.1 series, **Teyvat Delight 1.2.1** and **Apotheosis 8.9.0** with their dependencies. Create, Applied Energistics 2 (AE2), ExtendedAE, ExtendedAE Plus and KubeJS are optional. Keep only one `cir_daily_shop` JAR. Install the same add-on version on the server and clients for Katheryne’s weekly tab and Create’s gem filters. Restart after installation.

需要 Minecraft 1.21.1、Java 21、NeoForge 21.1.267 及以上的 21.1 系列版本、提瓦特乐事 1.2.1、神化 8.9.0 及各自的前置。机械动力、应用能源 2（AE2）、ExtendedAE、ExtendedAE Plus 和 KubeJS 均为可选联动。旧版 CIR Daily Shop 沿用相同模组 ID，请只保留一个版本。多人游戏由服务端生成交易。使用每周任务页或机械动力宝石过滤器时，客户端也要安装与服务端相同版本的附属，安装后重启。

## Regular shop / 常规商店

Katheryne sells these materials for Mora in the regular shop. Each player can buy ten batches of each item per shop day. Only registered items appear. Existing offers are preserved.

凯瑟琳的常规商店使用摩拉出售以下材料。每人每种商品每天限购 10 份。仅在对应物品已注册时上架，保留整合包已有的同类商品。

| Optional mod / 可选模组 | Item / 商品 | Per purchase / 每份数量 | Mora / 摩拉 |
| --- | --- | ---: | ---: |
| AE2 | Certus Quartz Crystal / 赛特斯石英水晶 | 8 | 1 |
| AE2 | Fluix Crystal / 福鲁伊克斯水晶 | 4 | 1 |
| Create | Rose Quartz / 玫瑰石英 | 4 | 1 |
| Create | Andesite Alloy / 安山合金 | 8 | 1 |
| ExtendedAE | Entro Crystal / 恩特罗水晶 | 4 | 2 |
| ExtendedAE Plus | Lattra Crystal / 莱卓罗水晶 | 2 | 2 |

## Daily shop / 每日商店

| Offer / 商品 | Price / 售价 | Daily limit / 每日限购次数 |
| --- | --- | --- |
| Random normal or flawless gem / 随机普通或无瑕宝石 ×1 | 32 Primogems + 10 Mora / 32 原石 + 10 摩拉 | 2 |
| Mythic affix gear, excluding netherite / 金色神化装备，排除下界合金 | 16 Primogems / 16 原石 | 1 |
| Eternal Certus Gem ×1 or Redstone Reinforcement Gem ×16 / 永恒赛特斯宝石 ×1 或红石强化石 ×16 | 16 Primogems + 10 Mora / 16 原石 + 10 摩拉 | 2 |

The add-on recognizes Teyvat Delight's stock gold, iron and diamond pools and CIR's configured daily offers. It adjusts the in-memory shop during loading. Custom shops and the remaining offers stay intact. A gem type with a minimum purity above cracked has double weight. The original shop stores each player's roll and purchase count, so reopening the menu does not reroll stock.

模组加载时识别提瓦特乐事原有的金、铁、钻石商品池和 CIR 已配置的每日商品，不覆写配置文件。其余商品和其他商店保持原样。最低纯度高于碎裂的宝石种类有双倍权重。商品和购买次数沿用提瓦特乐事的玩家存档，反复打开界面不会重新抽取。

**Without both CIR materials**, the third slot offers one diamond weapon, tool or armor piece with random Apotheosis affixes. Common, uncommon, rare and epic have equal probability. Price and purchase limit remain unchanged.

**任一种材料缺失时**，第三栏改为随机钻石装备，普通、罕见、稀有、史诗四档等概率，最高紫色，价格和限购次数不变。两个物品 ID 为 `kubejs:eternal_certus_gem` 和 `kubejs:redstone_reinforce_gem`。

## Daily commissions / 每日委托

Four repeatable commissions join Katheryne’s ordinary random pool. Applied Energistics 2 (AE2) and Create each unlock one more independently. Both damage commissions use the configured ordinary reward, normally 3 Primogems. The add-on provides their descriptions and progress labels in Simplified Chinese, Traditional Chinese and English. Install matching client resources for the localized text.

凯瑟琳的普通随机池新增四项可重复委托。应用能源 2（AE2）和机械动力各自解锁一项额外委托。冰、火委托沿用普通奖励，默认各 3 原石。任务名称、简介和目标支持简体中文、繁体中文及英文，客户端需要相应的语言资源。

| Commission / 委托 | Objective / 目标 | Reward / 奖励 |
| --- | --- | --- |
| Frost at the Snowline / 雪线上的霜痕 | Deal 50 Cryo damage / 累计造成 50 点冰元素伤害 | Ordinary / 普通奖励 |
| The Outrider’s Fire Drill / 侦察骑士的火力演示 | Deal 50 Pyro damage / 累计造成 50 点火元素伤害 | Ordinary / 普通奖励 |
| It Takes Gold to Make Gold? / 炼金术也要先有金？ | Submit 64 gold ingots together / 一次提交 64 个金锭 | 10 Primogems / 10 原石 |
| When Will the Foul Return? / 「极恶骑」的归期 | AE2 only. Submit 10 Singularities (`ae2:singularity`) / 仅限安装 AE2 时，一次提交 10 个普通奇点 | 10 Primogems / 10 原石 |
| Can a Mechanical Arm Waltz? / 动力臂也会跳舞吗？ | Create only. Submit 8 finished Precision Mechanisms / 仅限安装机械动力时，提交 8 个精密构件，半成品不计 | 10 Primogems / 10 原石 |
| One Enchantment at a Time / 魔咒要一条条学 | Submit 1 Enchanted Book with exactly one vanilla enchantment / 提交 1 本仅含一条原版魔咒的附魔书 | 3 Primogems / 3 原石 |

The enchanted book must store one of the 42 vanilla enchantments in Minecraft 1.21.1. Its level does not matter. The preview and payment use the same item checks. Empty books, modded enchantments and books with multiple enchantments are excluded.

附魔书只允许存储一条 Minecraft 1.21.1 原版魔咒，等级不限。预览与扣除使用相同的物品属性检查。空白书、含模组魔咒的书或含多条魔咒的书均无法提交。

Elemental progress counts damage after mitigation. Fractions carry over within the same commission. A flaming arrow earns credit for the burn alone. Physical hits, generic magic and unowned environmental damage give no progress. Cataclysm and Twilight Forest remain optional.

按减伤后的伤害累计，小数保留到本次委托结束。冰系包括神化冰霜附伤、可归属玩家的冻结和暮色霜冻伤害。火系包括神化火焰附伤、火焰附加和火矢引起的燃烧、灾变的深渊灼烧等。物理攻击、箭矢初伤、普通魔法及无主环境伤害均不计入。灾变和暮色森林均为可选联动。

### Commission defaults / 委托默认设置

The add-on adjusts stock Teyvat Delight settings in memory on server startup or reload. A daily count of 1 with a limit of 4 becomes 4. The standard 6-Primogem bonus every four settlements becomes 10. A saved bonus stays unchanged until the next cycle. Neither change writes to the parent mod’s files.

启动或重载时，附属只在内存中调整提瓦特乐事的默认设置。每日发放 1 项、上限 4 项的组合会调整为每日 4 项。每结算 4 项额外奖励 6 原石的默认设置会调整为 10 原石，已保存的奖励从下一轮起更新。重要、紧急及待领奖记录仍按原逻辑处理。无需修改提瓦特乐事本体或配置文件。

## Weekly missions / 每周任务

Open **Weekly Missions** beside Daily Commissions. Each mission immediately pays **10 Primogems per point**. At **10 points**, claim **160 Primogems, 100 Mora and 10 of one random Local Specialty** once per week. Remaining missions still pay after you claim. All seven missions and the weekly bonus total 330 Primogems, excluding daily commissions.

在凯瑟琳的「每日委托」旁选择「每周任务」。完成一项立即按**每分 10 原石**发放，已完成的任务会划线标记。累计 **10 分**后可额外领取 **160 原石、100 摩拉和同一种随机提瓦特特产 10 个**，每周一次。领取周奖后仍可继续做任务。七项全做共 17 分，加上周奖共得 330 原石，另计每日委托奖励。

| Mission / 任务 | Points / 分数 | Instant Primogems / 即发原石 |
| --- | ---: | ---: |
| Claim the bonus at the top of Daily Commissions 5 times / 领取每日委托页顶部的全清奖励 5 次 | 3 | 30 |
| Open a Farmer’s Delight Cooking Pot or collect food from it 10 times / 打开农夫乐事厨锅或从中取餐 10 次 | 1 | 10 |
| Submit 16 of one weekly ingredient from Teyvat Delight (Salt, Pepper, Cheese, Sausage or Jam) / 提交本周指定的提瓦特乐事材料，盐、胡椒、奶酪、香肠或果酱五选一，数量 16 | 1 | 10 |
| Submit 5 of this week’s requested wild specialty / 提交本周指定的野外特产 5 个 | 2 | 20 |
| Defeat 5 Apotheosis invaders / 击败 5 名神化入侵者 | 2 | 20 |
| Accumulate 2 active hours / 本周累计活跃 2 小时 | 3 | 30 |
| Accumulate 6 active hours / 本周累计活跃 6 小时，含前 2 小时 | 5 | 50 |

- The server uses Java’s local system time. Days turn over at 04:00 and progress resets on Monday at 04:00. Daily commissions keep their own in-game schedule. Every successful top-bar bonus claim counts, even on the same day.
- The weekly reward uses the daily shop’s specialty pool. Each UUID keeps its own ingredient, requested specialty, prize and progress in the world’s `data/cir_daily_shop_weekly.dat`. Reopening the menu keeps these rolls. Instant rewards that cannot fit drop at your feet. A full weekly bundle requires enough inventory space and can be retried.
- 按服务端 Java 读取的系统时区，每天凌晨 4 点切日，周一凌晨 4 点重置周进度。每日委托仍按本体的游戏时间刷新。只有成功领取上方的全清奖励才计数，同日领取多次也分别计入。
- 周奖特产沿用每日商店的特产池和抽取方式。每名玩家的本周材料、指定特产、奖励及进度按 UUID 保存在世界的 `data/cir_daily_shop_weekly.dat`，重开界面不重抽。即时奖励放不下的部分会掉在脚边，周奖需要背包能装下全部物品，腾出空间后可重试。

### Active playtime / 活跃在线榜

Both weekly milestones share one real-time counter. The lifetime statistic continues past six hours and across weekly resets. Spectators, Carpet bots, shadows and NeoForge fake players are excluded. The clock pauses after 10 minutes without detected movement or interaction. Moving or interacting again resumes it. The server samples at most two players per tick, normally once per player every 20 ticks. Above 40 players, it rotates through the queue. Changing TPS affects sampling intervals only.

两档任务共用同一个现实计时器。活跃榜按秒累计，超过六小时和跨周都继续记录。旁观模式、Carpet 假人及 `shadow`、NeoForge 假人不计时。连续 10 分钟未检测到位移或交互后暂停，再次活动时恢复。转动视角、聊天或挥空不会重置计时。每名玩家通常每 20 tick 采样一次，每 tick 最多 2 名，超过 40 人时按队列顺延。调速只改变采样间隔。

Install the [MCDR bridge / MCDR 配套脚本](integrations/mcdr/README.md) with Stats Helper 7.5.1 to include historical scores. 安装配套脚本后，输入 `!!stats scoreboard custom onlineTime` 可显示含离线玩家的活跃在线榜。统计文件中使用 `minecraft:custom` 下的 `cir_daily_shop:online_time`。

Vanilla commands for a new scoreboard from the time it is created / 直接使用原版计分板，从创建目标起累计新增秒数。

```mcfunction
/scoreboard objectives add onlineTime minecraft.custom:cir_daily_shop.online_time {"text":"活跃在线榜"}
/scoreboard objectives setdisplay sidebar onlineTime
```

## Villager trades / 村民交易

| Villager / 村民 | Offer replaced / 替换项 | Chance / 概率 | Base trade / 基础交易 |
| --- | --- | --- | --- |
| Apprentice cleric / 学徒牧师 | Gold ingots for an emerald / 金锭换绿宝石 | 25% | 24–36 emeralds → 2 Mora / 24–36 个绿宝石换 2 枚摩拉 |
| Apprentice farmer / 学徒农民 | One new offer, preferring a sale / 优先替换一项新解锁的出售交易 | 50% | 3 emeralds → 1 Pepper / 3 个绿宝石换 1 个胡椒 |
| Expert farmer / 专家农民 | Suspicious stew / 谜之炖菜 | 50% | 1 emerald → 1 random 2★ or 3★ Teyvat dish, once per restock / 1 个绿宝石换 1 份随机二星或三星提瓦特料理，每次补货限购 1 份 |

An expert farmer needs at least one stew offer. Two stews still give just one roll, and at most one is replaced. Farmers never sell character specialties or drinks through this feature.

- The day the dish appears counts as day 1. On the first daytime restock, the chance of switching dishes is 10% on day 7, 20% on day 8 and 30% from day 9 onward. No restock means no roll. A switch protects the next seven full days, then the chance restarts at 10%.
- Promotion to master immediately swaps the existing dish once, even during the protected period. Two-star dishes stay two-star. Only a master swapping a three-star dish can offer a four-star dish instead (10% per swap). At the next dawn it becomes a different three-star dish. This does not grant an extra restock.
- The world file `data/cir_daily_shop_farmer_dishes.dat` tracks only expert and master farmers with a dish offer created by this add-on. The calendar advances daily without loading chunks. A missing farmer's expired special is replaced when the farmer loads.

专家农民需先抽到谜之炖菜，即使抽到两项也只判定一次，最多替换一项。料理池排除角色特色料理和饮品。

- 上架当天算第 1 天。白天首次补货时，第 7 天有 10% 概率换菜，第 8 天为 20%，第 9 天起为 30%。当天未补货就不抽取。换菜后，接下来 7 个完整游戏日保持不变，之后从 10% 重新开始。
- 升到大师时立即换一次已有料理，即使仍在保护期内。二星只换二星，只有大师的三星料理在换菜时有 10% 概率临时换成四星。次日清晨换成另一道三星料理，不会额外补货。
- 存档内的 `data/cir_daily_shop_farmer_dishes.dat` 只记录由本附属生成料理交易的专家与大师农民。每日更新记录，不强制加载区块。若四星料理到期时村民未加载，加载时立即换回三星。

## Wandering trader / 流浪商人

- Each new trader has a 10% chance to replace the rare sale (the pufferfish bucket pool) with 1 Primogem for 32 emeralds, up to 5 times. With experimental trade rebalance, this replaces one sale from the fish bucket pool, preferring the pufferfish bucket. 每名新流浪商人有 10% 概率将河豚桶所在的稀有交易位替换为 32 个绿宝石换 1 颗原石，最多 5 次。启用实验性交易平衡时，替换鱼桶所在商品池的一项交易，优先替换河豚桶。
- Each new trade list has an independent 10% chance of offering one Mora for 32 emeralds, up to five times. 每份新交易列表有 10% 概率出现 32 绿宝石换 1 摩拉，最多 5 次。
- A separate 10% roll offers one flawed gem for 32 emeralds or one normal gem for 64 emeralds, with equal probability. One purchase. 另有独立的 10% 概率出售一枚宝石，有瑕 32 绿宝石、普通 64 绿宝石，两档等概率，限购 1 次。
- After selecting purity, the trader picks the universal/Overworld pool or the other-dimensions pool with equal probability, then picks a type uniformly. If one pool is empty, the other is used. 先选纯度，再按 50% 概率选择主世界及通用组或非主世界组，组内等概率抽取。若一组为空则从另一组抽取。
- Minimum purities are respected. Endersurge starts at flawless and cannot appear in these two trader tiers. 所有交易遵守宝石本身的最低纯度。影激宝石最低无瑕，仍可出现在每日商店和对应的过滤条件中。

## Create attribute filters / 机械动力属性过滤器

Insert a gem into an **Attribute Filter** and select its `#apoth:gem/<purity>` tag. Whitelist the tag to accept every gem of that purity or blacklist it to reject them. Create converts the six old `minecraft:apothgem/` IDs when reading an attribute filter, even inside a list filter. The tooltip and the next save use the new ID. The slot, whitelist or blacklist and inversion stay intact. Existing recipes can still use the old IDs.

在**属性过滤器**中放入宝石样品，选择 `#apoth:gem/<纯度>` 标签。白名单允许该纯度的所有宝石通过，黑名单则拦截它们。读取旧属性过滤器时，六档 `minecraft:apothgem/` 标签会自动转换，嵌套在列表过滤器中的也一样。提示和下次保存均使用新标签，原有槽位、黑白名单和反选设置保持不变。旧配方仍可使用原标签。

| Tag / 标签 | Purity / 纯度 | Eligible types in CIR / CIR 合法种类 |
| --- | --- | ---: |
| `#apoth:gem/cracked` | Cracked / 碎裂 | 13 |
| `#apoth:gem/chipped` | Chipped / 开裂 | 13 |
| `#apoth:gem/flawed` | Flawed / 有瑕 | 21 |
| `#apoth:gem/normal` | Normal / 普通（部分汉化为正常） | 22 |
| `#apoth:gem/flawless` | Flawless / 无瑕 | 23 |
| `#apoth:gem/perfect` | Perfect / 完美 | 23 |

These are stack-aware tags. All variants share the item ID `apotheosis:gem`. The add-on checks the gem and purity components in `ItemStack.getTags()` and `ItemStack.is(TagKey)`. Standard recipe ingredients expand into NeoForge component predicates. Mods that read only the item registry or flatten stacks into item IDs cannot distinguish these variants.

这些标签按物品堆的宝石种类和纯度组件判定。普通配方原料会展开为 NeoForge 组件条件。只读取物品注册表、忽略组件的功能无法区分这六档。KubeJS 脚本可用以下写法判断一组宝石。

```js
Ingredient.of('#apoth:gem/perfect').test(stack)
```

## Build and checks / 构建与检查

Use Python 3.11+ and JDK 21. Provide a classpath file containing one platform-separated line with a mapped, NeoForge-patched Minecraft 1.21.1 development classpath, including MixinExtras. Point `--mods` at the installed Teyvat Delight, Apotheosis and Placebo JARs. The offline checks also inspect Create 6.0.10. Add `--kubejs` to the check command to include local gem overrides.

用 Python 3.11 及以上版本和 JDK 21 构建。类路径文件写入一行 NeoForge 1.21.1 开发环境类路径，包含 MixinExtras，按系统分隔符连接。模组目录应包含提瓦特乐事、神化和 Placebo。离线检查还需机械动力 6.0.10，可选传入 `--kubejs` 读取本地宝石配置。

```sh
python build.py --mods /path/to/mods --jdk /path/to/jdk-21 --classpath-file /path/to/classpath.txt
python tests/check.py --mods /path/to/mods --jdk /path/to/jdk-21 --gson /path/to/gson-2.10.1.jar
```

The checks inspect bytecode and simulate item stacks, filters, trade rolls and missing items. Live in-game validation is still needed. 离线检查覆盖调用位置、物品堆过滤、交易抽取及缺少物品的情况。仍需实机验证。

### Server GameTest / 服务端集成测试

`tests/gametest` is a separate test mod. Compile its `java` sources with the development classpath and the add-on classes. Copy its `resources` into the test output directory. Load both class directories in an isolated NeoForge 1.21.1 GameTest server with `-Dneoforge.enabledGameTestNamespaces=cir_daily_test` and stock Teyvat Delight settings. The fixture expects four ordinary commissions and a 10-Primogem bonus. The tests verify shop purchases, isolated menu snapshots, payout thresholds, inventory space, the weekly clock and save data. They also check a 46-player sampling queue, the vanilla scoreboard and statistics files, and Carpet bots and shadows when Carpet is installed. It also checks villager trades, dish rotation, save data and restocking, and both wandering trader pools. The test checks book components and slot selection, plus the availability, cost and rewards of optional AE2 and Create deliveries. Create, Cataclysm and Twilight Forest enable additional assertions when installed.

`tests/gametest` 为独立测试模组，不随附属发布。将其 `java` 源码与开发类路径和附属编译结果一起编译，复制 `resources` 到测试输出目录。在独立的 NeoForge 1.21.1 GameTest 服务端加载两个模组，使用提瓦特乐事默认配置和参数 `-Dneoforge.enabledGameTestNamespaces=cir_daily_test`。测试用临时假人验证委托发放、伤害计数、提交和奖励。测试覆盖常规商店库存和售价、同一凯瑟琳的双玩家进度隔离、满包重试、重复领奖、周一切换、活跃时长和存档重载。另有 46 人轮询、原版计分板、统计文件及可选 Carpet 假人和接管状态的检查。村民交易测试覆盖价格、概率、换菜、存档读写和补货，以及流浪商人的常规和实验性交易表。同时检查附魔书属性和预览槽位，以及奇点与精密构件两项可选委托的激活条件和结算。安装对应模组后还会验证机械动力属性过滤器、灾变灼烧和暮色霜冻。

## Credits / 致谢

An unofficial add-on for Teyvat Delight and Apotheosis, with optional Create support. MIT licensed. The upstream mods retain their own licenses. Code and cover artwork were created with AI assistance.

本项目是非官方联动模组，使用 MIT 协议。上游模组保留各自的许可。代码和封面使用了 AI 辅助。
