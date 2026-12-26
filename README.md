# teyvat_shop · 提瓦特乐事-神化商店

[English](#english) · [简体中文](#简体中文) · [CurseForge](https://www.curseforge.com/minecraft/mc-mods/teyvat-delight-apotheosis-shop) · [Changelog / 更新日志](CHANGELOG.md) · [Issues / 问题反馈](https://github.com/CIR-Server/Teyvat-Delight-Apotheosis-Shop/issues)

<p align="center"><img src="src/main/resources/shop-cover.png" width="300" alt="Teyvat Delight – Apotheosis Shop / 提瓦特乐事·神化商店"></p>

Earn Primogems and Mora through Katheryne’s commissions and weekly missions. Spend them on Apotheosis gems, Mythic gear, and materials for your next machine.

在凯瑟琳处接取每日委托和每周任务，赚取原石与摩拉，换购神化宝石、金色词缀装备和自动化所需的材料。

[Stable release 1.2.1 / 下载正式版](https://github.com/CIR-Server/Teyvat-Delight-Apotheosis-Shop/releases/tag/v1.2.1) · [1.3.0beta / 下载测试版](https://github.com/CIR-Server/Teyvat-Delight-Apotheosis-Shop/releases/tag/v1.3.0beta) · [委托表](COMMISSIONS.zh-CN.md)

> **Beta upgrade.** Replace earlier copies of `teyvat_shop-1.3.0beta.jar` on both the server and clients. The scouting protocol has changed. Restart both sides after replacing the file.
>
> **测试版升级。** 强敌侦查的同步协议已更新。使用过同名测试包的玩家和服主，请用本次发布的 `teyvat_shop-1.3.0beta.jar` 覆盖客户端和服务端的旧文件，然后重启两端。

## English

[Installation](#installation) · [Guild dialogue](#guild-dialogue) · [Daily commissions](#daily-commissions) · [Weekly missions](#weekly-missions) · [Cards](#cards) · [Shops](#shops) · [Traders](#traders) · [Gem filters](#gem-filters) · [Server tools](#server-tools)

This guide covers the **1.3.0beta**. The new dialogue and expeditions require the updated add-on on both client and server. Two players can visit the same Katheryne and see different requests and daily offers. Purchases and progress are tracked separately for each player.

**Back up your world before upgrading.** The first upgrade from a version before the 1.2.0 release (including beta-3) resets Katheryne commissions, shop stock, purchase limits, wish records and beta weekly progress for all players. Player inventories are preserved.

### Installation

| Required | Version |
| --- | --- |
| Minecraft Java Edition | 1.21.1 with Java 21 |
| NeoForge | 21.1.267 or later in the 21.1 series |
| [Teyvat’s Delight](https://www.curseforge.com/minecraft/mc-mods/teyvats-delight/files/10050362) | 1.2.1 only, with Farmer’s Delight 1.3.2+ |
| [Apotheosis](https://www.curseforge.com/minecraft/mc-mods/apotheosis) | 8.9.0 or later in the 8.x series, with its dependencies |

Install the same add-on version on the server and clients, then restart. Remove the previous `cir_daily_shop` JAR when installing `teyvat_shop`. Existing statistics and equipment tags are preserved. Katheryne’s shop loader recognizes the old mod ID in offer conditions. The weekly interface and Create filters use client-side resources. English, Simplified Chinese, and Traditional Chinese are included.

**Optional integrations** include Create, Applied Energistics 2 (AE2), ExtendedAE, ExtendedAE Plus, and KubeJS. You can play without any of them.

### Guild dialogue

Right-click Katheryne without a usable card. Choose **Daily Commissions** or **Weekly Missions** to open the task page. **Daily Shop** opens a separate page with the daily and regular stores, plus any other stores you have unlocked. Press **Esc** to return to the dialogue. Choose **Goodbye** for a personal farewell. **Ask Katheryne** includes help with specialties, cooking, elemental damage, commission rerolls and shop locks. The elemental guide covers Cryo, Pyro, Electro and Anemo separately. Choose **How do I gather specialties?** for special harvests such as cooling Embercore Flowers. Choose **How do I grow specialties?** for seeds, crops, minerals and recipes for all four fields.

**Expeditions** offers three gathering routes and three local specialties at **04:00 server time** each day. You can send two teams at a time. Choose a product, confirm the assignment, then return to any Katheryne to collect it. Time passes offline. Each team stays assigned until you collect its result, even after the board changes. Shop and reset cards leave expeditions alone.

| Route | Real time | Return |
| --- | --- | --- |
| Gathering, including Sweet Flower, Mint and Noctilucous Jade | 12 hours | 3–8 items |
| Local specialty | 20 hours | 1–4 items on success, 25% chance of returning empty-handed |

Results are revealed on collection. A full inventory keeps the reward for a later attempt. Collection frees the team, and the same route can only be used once per board.

**Scout Enemies** searches every loaded area in your current dimension. The list shows a spinner while the guild checks bosses and registered Apotheosis invaders. Results are sorted by distance and split across pages. When the scan finishes, a five-minute cooldown (6,000 game ticks) starts for you in that dimension. Reopen the page to use the same report during the countdown. Scouting never loads chunks.

Select a target to mark its position. Choose **Track target** and confirm payment of **5 Mora** to update that position every 100 ticks and show a thin beam visible only to you, from the bottom of the dimension to its build limit. Invader beams match their Apotheosis rarity. Boss beams are red. Both modes expire 6,000 game ticks after the first mark. Death or disappearance ends the mark. Only a natural despawn refunds the fee. A kill, chunk unload, manual cancellation, switching targets, leaving the dimension, disconnecting or expiry does not qualify.

### Daily commissions

Hover over a commission name to read its full description. Hover over **Incomplete** for the objectives, progress and rewards.

The add-on contributes up to 31 repeatable commissions. See the [full Chinese commission list](COMMISSIONS.zh-CN.md) for the stories, objectives and rewards. With the default settings, Katheryne offers **four distinct commissions per game day**, including the welcome commission when available. Completed rows stay on the board until refresh. Claiming the top-bar bonus advances the weekly mission and leaves the daily counter unchanged. Complete four and claim **10 extra Primogems** from the bar at the top. Daily commissions follow the in-game schedule set by Teyvat’s Delight. Turn in deliveries through Katheryne’s commission menu.

| Objective | Requirement | Primogems |
| --- | --- | ---: |
| Deal 50 Cryo damage | Damage must be credited to you | 3 by default |
| Deal 50 Pyro damage | Only the fire portion counts | 3 by default |
| Deal 50 lightning damage | Channeling strikes, Cataclysm lightning and Apotheosis Thunderstruck splash count. Physical hits and natural lightning are excluded. | 3 by default |
| Knock back 5 distinct enemies with Anemo | Use Wind Burst gusts or your own Wind Charges. A mace’s innate knockback does not count. | 3 by default |
| Submit 64 gold ingots | Deliver the full stack at once | 10 |
| Submit 1 Enchanted Book | Exactly one vanilla enchantment, any level | 3 |
| Submit 10 Singularities | AE2 installed, `ae2:singularity` only | 10 |
| Submit 8 Precision Mechanisms | Create installed, finished items only | 10 |
| Deal at least 100 damage in one hit | Final damage from one hit after mitigation and absorption | 5 |
| Inflict Poison, Slowness or Weakness | Three separate commissions. An enemy must actually receive the effect | 3 by default |
| Defeat an Apotheosis Invader | Uses the same kill credit as the weekly mission | 5 |
| Obtain a music disc | Increase your count of any one disc. You keep it | 3 by default |
| Plant seeds 10 times | Successful seed placements in either hand | 3 by default |
| Deliver 2 Diamonds or 8 Gunpowder | Separate commissions | 3 by default |
| Deliver 16 Slimeballs | One delivery | 5 |
| Deliver 8 Milk Bottles | Farmer’s Delight installed | 3 by default |
| Deliver 4 Electron Tubes | Create installed | 10 |
| Deliver 4 Silicon, 1 Logic Processor or 1 Calculation Processor | Three separate AE2 commissions | 3 by default |
| Deliver an Iron Pickaxe, Iron Axe, Golden Sword or Golden Shovel | One specific item per commission | 3 by default |
| Deliver an Iron Helmet, Iron Chestplate, Golden Helmet or Golden Boots | One specific piece per commission | 5 |

The eight gear deliveries use the main inventory and hotbar. Worn armor and offhand items are protected. Put valuable matching gear in storage before turning in a commission.

Only elemental damage credited to you counts, after damage reduction. A flaming arrow earns progress for the burn alone. Apotheosis cold and fire damage, Fire Aspect, Flame, and supported frost and burn effects from Twilight Forest and Cataclysm qualify. Fractional damage carries over within the commission.

<details>
<summary>Why do I still see one commission or a 6-Primogem bonus?</summary>

The add-on changes the stock combination of one commission and four slots to four commissions. It raises the standard six-Primogem reward every four completions to ten. Custom settings can change these values. A bonus already saved keeps its value until the next cycle. The add-on applies these changes in memory and leaves the parent mod’s files untouched.

</details>

### Weekly missions

The action bar shows progress and completion for all missions except active playtime.

Completing a mission adds points immediately. Open **Weekly Missions** and claim **10 Primogems per point** for each completed mission. At **10 points**, claim your weekly bonus of **160 Primogems, 100 Mora, 10 of one random Local Specialty and one Black Gold Card**. The specialty comes from the daily shop pool. You can keep earning points after claiming. All seven missions add up to **17 points and 330 Primogems** including the weekly bonus, before daily rewards.

| Goal | Points | Reward |
| --- | ---: | ---: |
| Claim the top-bar daily commission bonus 5 times | 3 | 30 Primogems + 5 Shop Refresh Cards |
| Collect food from a Farmer’s Delight Cooking Pot 10 times, directly or from the output slot. Each stack counts once | 1 | 10 Primogems |
| Deliver 16 of this week’s ingredient from Teyvat’s Delight | 1 | 10 Primogems |
| Deliver 5 of the requested wild Local Specialty | 2 | 20 Primogems |
| Defeat 5 Apotheosis invaders | 2 | 20 Primogems + 1 Reset Card |
| Play actively for 2 hours | 3 | 30 Primogems + 1 Shop Refresh Card |
| Reach 6 active hours, including the first 2 | 5 | 50 Primogems + 4 Shop Refresh Cards |

**One way to reach 10 points** is to claim five daily bonuses, defeat five invaders, deliver five specialties, and play actively for two hours. Multiple successful bonus claims on the same day count.

- **Reset** — Monday at 04:00 in the server’s system time zone. Your ingredient (Salt, Pepper, Cheese, Sausage, or Jam), requested specialty, and prize stay fixed for the week. Reopening the menu keeps your rolls.
- **Active time** — Both milestones use real time. Spectators, fake players, and Carpet shadows are excluded. After ten minutes without movement or interaction, the clock pauses until you move or interact again.
- **Inventory space** — Make room for the full reward before claiming a mission or the weekly bonus. If your inventory is full, free up space and try again.

### Cards

**Dawei’s Black Gold Card** (`teyvatshop:dawei_black_gold_card`) comes from the 10-point weekly bonus or buried treasure. Each buried treasure chest rolls once at 10%, plus 2 percentage points per positive Luck, capped at 50%. A chest can give at most one card.

- Hold the card in your main hand and affix gear in your offhand. Right-click in the air and select one stat. **Adjust value** changes only the original stat. **Replace stat** cycles through up to two compatible alternatives and back to the original. The server rolls each alternative once when you open the editor and fixes its value at 40%–100% of the roll range for that rarity. Only confirming a change consumes one card. Overcharged stats are protected.
- Craft one card with one valid Apotheosis gem to raise it to Perfect purity. A Perfect gem cannot consume a card.

**Reset Card** (`teyvatshop:reset_card`) comes with each claim of the five-invader weekly mission. **Claim outstanding rewards first.** Right-click Katheryne with a card in your main hand to draw a new set of daily commissions, advance your missions by one week and refresh both stores. This clears pending rewards and purchase history and resets the limits of unlocked offers. You keep your inventory and lifetime statistics. Your reset has no effect on other players or the world clock.

You may collect multiple Reset Cards. You can spend one per player per calendar week. The regular Monday 04:00 reset in the server’s time zone still applies. A failed attempt keeps the card.

**Shop Refresh Card** (`teyvatshop:shop_refresh_card`) refreshes both shops without changing commissions or weekly progress. Use it on a wandering trader to restock sold-out offers except gems.

**Shop Lock Card** (`teyvatshop:shop_lock_card`) costs **10 Mora** in the regular shop, limited to **one per refresh**. A vanilla village chest can also contain one card. The chance starts at 0.5% and increases by 0.1 percentage points per positive Luck, up to 2.5%. Luck never increases the quantity.

Select the lock beside **Buy** in the Daily Shop, then confirm to spend one card. You can still buy the offer. The item and its remaining stock survive day changes, the Shop Refresh Card and the Reset Card. A paid lock replaces the Perfect gem countdown and lasts until the offer sells out. The usual refresh can then restock the offer. Both cards also preserve an unseen Perfect gem while its automatic lock is active.

### Shops

**Daily Shop** replaces the first three default equipment pools. Your rolls and purchase limits stay the same when you reopen the menu.

| Daily offer | Price | Limit per refresh |
| --- | --- | ---: |
| Normal (49%) or Flawless (49%) gem | 32 Primogems + 10 Mora | 2 |
| Perfect gem (2%) | 64 Primogems + 4 Stella Quantum Gems, or 4 Netherite Ingots if the gems are unavailable | 1 |
| Mythic gear, revealed after 40 ticks | 16–64 Primogems, plus 1 Heavy Core for the Mace | 1 |
| Diamond gear or a batch of CIR materials | 16 Primogems + 10 Mora | 2 |
| 8 rarity materials of one kind | See below | 2 |

**Slot 4** rolls one material per refresh. Both batches contain the same material.

| Material | Chance | Price per 8 |
| --- | ---: | --- |
| Luminous Crystal Shard | 45% | 6 Primogems + 5 Mora |
| Arcane Sands | 35% | 12 Primogems + 10 Mora |
| Godforged Pearl | 20% | 24 Primogems + 20 Mora |

**Gems.** Types whose minimum purity is above Cracked have double weight. A Perfect gem stays in stock across daily resets until you view it for two seconds. Unless you spend a Shop Lock Card, after 10 more in-game minutes the first slot rerolls across all purities and its limit resets.

**Mythic gear.** Standard gear has 1–3 empty sockets (58%, 16 Primogems) or four (30%, 24 Primogems). Netherite (7.5%) and Warden gear (2.5%) have four sockets and cost 48 Primogems. Without Deeper and Darker, the Warden roll becomes standard four-socket gear. A Mace (2%) costs 64 Primogems and 1 Heavy Core. It has four sockets, critical chance, critical damage and extra entity interaction range.

**Materials.** If the pack registers both `kubejs:eternal_certus_gem` and `kubejs:redstone_reinforce_gem`, the third slot rolls one of four batches. These are 1 Eternal Certus Gem, 16 Redstone Reinforcement Gems, 16 Degeneration Gems or 8 Ancient Debris Dust. Missing Degeneration Gems become 8 Ghast Tears. Missing dust becomes 8 Netherite Scrap. Otherwise the slot offers diamond gear with equal odds of Common, Uncommon, Rare or Epic rarity.

**Regular Shop** adds up to six integration materials. Each player can buy **10 batches of each item per shop day**. Only registered items appear, and existing offers for the same items keep their settings.

| Optional mod | One batch | Mora |
| --- | --- | ---: |
| AE2 | 8 Certus Quartz Crystals | 2 |
| AE2 | 4 Fluix Crystals | 2 |
| Create | 4 Rose Quartz | 2 |
| Create | 8 Andesite Alloy | 2 |
| ExtendedAE | 4 Entro Crystals | 4 |
| ExtendedAE Plus | 2 Lattra Crystals | 4 |

**Regional Exclusives** appear below the other regular offers. Each price is in Mora for one batch. Each player can buy up to 10 batches per item per shop day, except for the horn (1) and the powder snow bucket (2).

| Katheryne’s biome | Offer 1 | Offer 2 | Offer 3 |
| --- | --- | --- | --- |
| Cold | 16 Snow Blocks · 1 | 4 Blue Ice · 3 | 2 Campfires · 2 |
| Temperate | 2 Raw Iron · 2 | 2 Coal · 1 | 2 Raw Gold · 2 |
| Hot | 16 Smooth Sandstone · 1 | 8 Glazed Terracotta of one random color · 2 | 2 Dead Bushes · 1 |
| Mountain or plateau | 16 Emeralds · 2 | 1 random Goat Horn · 5 | 1 Powder Snow Bucket · 2 |

The shop checks the biome at Katheryne’s feet. Mountain and plateau tags take precedence. Other biomes use base temperature, with cold below 0.15 and hot at 1.0 or above. The color and horn sound stay the same until the shop refreshes. Visiting another Katheryne in the same region does not reset your stock.

### Traders

| Villager | Chance when the relevant offer appears | Base trade |
| --- | --- | --- |
| Apprentice cleric | 25% to replace the gold ingot trade | 24–36 emeralds for 2 Mora |
| Apprentice farmer | 50% to replace one newly unlocked offer | 3 emeralds for 1 Pepper |
| Expert farmer | 50% to replace one suspicious stew offer | 4 emeralds for a 2★ dish or 8 for a 3★ dish |
| Master farmer | 10% when changing a 3★ dish | 24 emeralds for a 4★ dish until the next dawn |

Each farmer stocks **two servings per restock**, shared by all players. A trade buys one serving. Changing the dish does not refill the stock. Cleric Mora and farmer Pepper keep the purchase limits of the offers they replace.

Farmers exclude drinks and character specialties. **Master farmers** change their existing dish once on promotion. A 2★ menu stays at 2★. Prices follow the current dish's rating, with normal villager discounts and demand adjustments.

<details>
<summary>When does the menu change?</summary>

The dish first appears on day 1. On the first daytime restock, the chance to change dishes is 10% on day 7, 20% on day 8, then 30% from day 9 onward. No restock means no roll. After a change, the next seven full game days are protected. Promotion overrides this wait. A 4★ special returns to a different 3★ dish at dawn without an extra restock. Only one stew slot can change, even if the farmer offers two.

</details>

**Wandering traders** roll each offer independently.

- **Primogem (25%)** — 32 emeralds for 1 Primogem, up to 5 purchases. Each trader rolls once. A successful roll replaces one random rare trade. With experimental trade rebalance enabled, both rare sales are eligible and common fish buckets stay in place.
- **Mora (50%)** — 16 emeralds for 2 Mora, up to 5 purchases. The trader drops one random plant or sapling sale and adds Mora in a new slot. If there are no plants, Mora takes an extra slot. Existing 32-emerald Mora offers convert on load and retain their purchase count.
- **Apotheosis gem (10%)** — 32 emeralds for a Flawed gem or 64 for a Normal gem, one purchase. Both purities are equally likely. The trader picks between the universal/Overworld pool and the other-dimensions pool with equal odds. If one pool is empty, the other is used.

Primogems, Primogem Blocks, Primogem Knives and Dawei’s Black Gold Card use the animated Perfect gem name color. Mora, Mora Blocks and Reset Cards use Mythic gold. Shop Refresh Cards and Shop Lock Cards use Apotheosis purple. All four cards appear in the Teyvat’s Delight creative tab. Explicit name colors take priority.

### Gem filters

Insert a gem into a Create **Attribute Filter** and select `#apoth:gem/perfect` to collect all Perfect gems on one belt, regardless of type. Use the deny list to exclude that purity. See the [gem catalog](gem-tags.json) for eligible types and the [six purity tags](#purity-tags-纯度标签) below.

Create automatically converts old `#minecraft:apothgem/…` attributes when reading a filter, including filters nested inside **List Filters**. Slots, allow or deny settings, and inversion are preserved. Existing recipes can still use the old IDs.

### Server tools

The lifetime **Active Playtime** statistic counts seconds across weeks. A vanilla scoreboard starts counting when you create the objective. To include historical statistics and offline players, install the [MCDR bridge](integrations/mcdr/README.md) with Stats Helper 7.5.1 and run `!!stats scoreboard custom onlineTime`. See [scoreboard commands](#scoreboard-and-data-计分板与存档).

---

## 简体中文

[安装](#安装) · [协会对话](#协会对话) · [每日委托](#每日委托) · [每周任务](#每周任务) · [卡片](#卡片) · [凯瑟琳商店](#凯瑟琳商店) · [村民与流浪商人](#村民与流浪商人) · [宝石分拣](#宝石分拣) · [活跃在线榜](#活跃在线榜)

本指南对应 **1.3.0beta 测试版**。新对话和派遣需要服务端、客户端同时更新本附属。即使两名玩家找的是同一位凯瑟琳，各自的委托、每日商品、限购次数和任务进度也互不影响。

**升级前请备份存档。** 从 1.2.0 正式版之前的版本（含 beta-3）首次升级到正式版时，会一次性重置所有玩家的凯瑟琳委托、商店库存、限购记录、祈愿记录及测试版每周进度。玩家背包保留。

### 安装

| 必需项 | 版本 |
| --- | --- |
| Minecraft Java 版 | 1.21.1，使用 Java 21 |
| NeoForge | 21.1 系列，最低 21.1.267 |
| [提瓦特乐事](https://www.curseforge.com/minecraft/mc-mods/teyvats-delight/files/10050362) | 指定 1.2.1，另需农夫乐事 1.3.2 及以上版本 |
| [神化](https://www.curseforge.com/minecraft/mc-mods/apotheosis) | 8.x 系列，最低 8.9.0，另需安装其前置模组 |

请在服务端和客户端安装同一版本的附属，重启后生效。安装 `teyvat_shop` 时请移除原来的 `cir_daily_shop` 文件。保留统计项和装备标签。商店读取商品条件时自动识别旧模组 ID。每周任务界面和机械动力过滤器需要客户端资源，支持简体中文、繁体中文和英文。

**可选联动**包括机械动力、应用能源 2（AE2）、ExtendedAE、ExtendedAE Plus 和 KubeJS。未安装这些模组也能使用基础功能。

### 协会对话

不持可用卡片时，右键凯瑟琳打开对话。选择「每日委托」或「每周任务」进入任务页，选择「每日商店」进入商店页，可切换到常规商店和已解锁的其他商店。按 **Esc** 回到对话，选「再见」时凯瑟琳会叫出你的游戏名。在「询问凯瑟琳」里，选「特产怎么采集？」可查看烬芯花冷却、潜行采蒲公英籽等技巧。选「特产怎么种植？」可查留种、选田和种矿方法，再选「专用田怎么合成？」可查看四种田地的工作台配方。元素委托按冰、火、雷、风分开解答。这里也能查询烹饪、委托刷新和商品锁定等玩法。

**探索派遣** 每天按服务器当地时间 **04:00** 更新，普通采集与特产各列出 3 种。选择物品并确认派遣，每人最多同时派出 2 支队伍。离线也计时，完成后可以找任意一位凯瑟琳领取。换日保留已出发和待领取的队伍，商店刷新卡和重置卡都不改变派遣进度。

| 路线 | 现实用时 | 收获 |
| --- | --- | --- |
| 普通采集，含甜甜花、薄荷和夜泊石 | 12 小时 | 3～8 个 |
| 地区特产 | 20 小时 | 成功带回 1～4 个，有 25% 的概率空手而归 |

领取时才会揭晓结果。背包装不下时，奖励保留到下次领取。领取后队伍才能再次出发，每条路线每轮只能派遣一次。

**强敌侦查** 覆盖当前维度全部已加载区域，不会加载新区块。右侧显示「追踪中」和加载动画，完成后按距离分页列出首领和神化入侵者。入侵者须属于神化注册的类型且带有入侵者标记。扫描完成后开始冷却 6000 游戏刻（正常速度下 5 分钟），每名玩家在各维度独立计时。冷却期间仍可翻看上次结果，剩余时间显示在列表底部和对话入口。

选中目标即可标记坐标和距离。点击「追踪标记」并确认支付 **5 摩拉**，坐标每 100 游戏刻更新一次，目标所在位置会显示一道仅自己可见、贯穿整个建筑高度的细光束。神化入侵者使用对应品质的光束颜色，首领使用红色。两种标记均从首次标记起算，最多保留 6000 游戏刻（正常速度下 5 分钟）。目标死亡或消失会解除标记。只有自然刷退才返还费用，击杀、区块卸载、取消、换目标、切换维度、离线和超时均不退款。

### 每日委托

将鼠标移到委托名称上可阅读完整简介，移到右侧「未完成」上可查看任务目标、进度和奖励。

本附属提供最多 31 项可重复委托。[完整委托表](COMMISSIONS.zh-CN.md)列出了每项委托的名称、简介、目标和奖励。委托沿用提瓦特乐事的游戏内刷新时间，交付类任务在凯瑟琳的委托界面提交。默认设置下，每个游戏日会显示 **4 项不同的委托**，欢迎任务和当天已结算任务都占用名额。领取顶部奖励只增加每周全清领取次数。结算 4 项后，点击页面顶部的奖励栏，额外领取 **10 原石**。

| 新增委托目标 | 完成条件 | 原石 |
| --- | --- | ---: |
| 累计造成 50 点冰元素伤害 | 伤害须能归属到玩家 | 默认 3 |
| 累计造成 50 点火元素伤害 | 只计算火焰伤害部分 | 默认 3 |
| 造成50点雷电/闪电伤害 | 计入引雷三叉戟的闪电、灾变武器的雷击和神化雷鸣溅射。自然雷击和物理直伤不计 | 默认 3 |
| 使用风元素击退5名敌人 | 风爆附魔产生的气浪、自己投出的风弹均可。重锤本身的击退不计，同一目标只计一次 | 默认 3 |
| 提交 64 个金锭 | 一次交齐 | 10 |
| 提交 1 本附魔书 | 只含一条原版魔咒，等级不限 | 3 |
| 提交 10 个普通奇点 | 需安装 AE2，仅限 `ae2:singularity` | 10 |
| 提交 8 个精密构件 | 需安装机械动力，半成品不计 | 10 |
| 单次造成至少 100 点伤害 | 按单次减伤、吸收后结算值计算 | 5 |
| 对敌人施加中毒、缓慢或虚弱 | 三项独立委托，效果须成功生效 | 默认 3 |
| 击败 1 名神化入侵者 | 与每周任务共用击杀判定 | 5 |
| 获得 1 张唱片 | 让某种唱片持有量增加，唱片归玩家保留 | 默认 3 |
| 播种 10 次 | 主手或副手成功播下种子 | 默认 3 |
| 提交 2 颗钻石或 8 个火药 | 两项独立委托 | 默认 3 |
| 提交 16 个黏液球 | 一次交齐 | 5 |
| 提交 8 个奶瓶 | 需安装农夫乐事 | 默认 3 |
| 提交 4 个电子管 | 需安装机械动力 | 10 |
| 提交 4 个硅、1 个逻辑处理器或 1 个运算处理器 | 需安装 AE2，三项独立委托 | 默认 3 |
| 提交铁镐、铁斧、金剑或金锹 | 每项委托指定其中 1 件 | 默认 3 |
| 提交铁头盔、铁胸甲、金头盔或金靴子 | 每项委托指定其中 1 件 | 5 |

这八项装备委托只从物品栏和快捷栏扣除物品，保留身上穿戴的护甲及副手物品。提交前请先将同种贵重装备存入箱子。

元素委托只累计能归属到玩家的实际元素伤害，按减伤后的数值计算，同一委托保留小数。火矢只计燃烧伤害，箭矢命中的物理伤害不计。支持神化冰霜和火焰附伤、火焰附加、火矢，以及暮色森林的霜冻和灾变的深渊灼烧等效果。

<details>
<summary>为什么仍然只领到一项委托，或全清奖励还是 6 原石？</summary>

附属将本体「每日发放 1 项、上限 4 项」的默认组合调整为发放 4 项，将「每结算 4 项奖励 6 原石」的默认奖励提高至 10 原石。整合包自定义的设置可能不同。已保存的奖励保留原值，下一轮才会更新。修改只在内存中生效，保留本体配置文件。

</details>

### 每周任务

除两项活跃时长任务外，其余任务的进度和达标提示都会显示在动作栏。

任务完成后立即计分，在「每周任务」界面按**每分 10 原石**逐项领取奖励。累计 **10 分**后，还可领取一次 **160 原石、100 摩拉、10 个同种随机特产和 1 张大伟黑金卡**。特产从每日商店的特产池中抽取。领完周奖仍可继续做其余任务，七项全做共 17 分，加上周奖共得 **330 原石**，每日委托收益另计。

| 任务目标 | 积分 | 奖励 |
| --- | ---: | ---: |
| 成功领取每日委托页顶部的全清奖励 5 次 | 3 | 30 原石 + 5 张商店刷新卡 |
| 从农夫乐事厨锅中成功取餐 10 次。手持容器直接取餐、从成品槽取出均可，每次取餐只计一次 | 1 | 10 原石 |
| 提交 16 份本周指定的提瓦特乐事材料 | 1 | 10 原石 |
| 提交 5 个本周指定的野外特产 | 2 | 20 原石 |
| 击败 5 名神化入侵者 | 2 | 20 原石 + 1 张重置卡 |
| 累计活跃 2 小时 | 3 | 30 原石 + 1 张商店刷新卡 |
| 累计活跃 6 小时，包含前 2 小时 | 5 | 50 原石 + 4 张商店刷新卡 |

**凑够 10 分的一种方法**是领取 5 次全清奖励、击败 5 名入侵者、提交 5 个指定特产，再累计活跃 2 小时。同一天多次成功领取全清奖励，每次都计数。

- **刷新时间**以服务端系统时区为准，每周一凌晨 4 点重置。指定材料从盐、胡椒、奶酪、香肠、果酱中抽取一种。每人本周的材料、指定特产和奖励特产在重开界面后保持不变。
- **活跃时间**按现实时间累计。旁观模式、假人和 Carpet 的 `shadow` 状态均不计时。连续 10 分钟没有移动或交互后暂停，再次移动或交互时恢复。
- **背包空间**需要能装下本次领取的全部奖励。若空间不足，腾出位置后可再次领取。

### 卡片

**大伟黑金卡**（`teyvatshop:dawei_black_gold_card`）可从每周 10 分总奖励或埋藏的宝藏中获得。每个宝箱只抽一次，基础概率 10%，每点正幸运增加 2 个百分点，最高 50%，最多 1 张。

- 主手持卡、副手持神化装备，对空右键。选中一条属性后，点「调整数值」可拖动滑杆调整原属性。点「修改属性」后，用「刷新属性」在两个候选和原属性之间循环。打开界面时，服务端为每条原属性随机抽取最多两种合法候选，档位固定在当前品质的 40%–100%，无法调节。确认有效修改才消耗 1 张卡。超过常规上限的强化属性受保护。
- 将 1 张黑金卡与 1 颗有效的神化宝石无序合成，可获得同种完美宝石。已达完美品质的宝石不会消耗卡片。

**重置卡**（`teyvatshop:reset_card`）随每周「击败 5 名神化入侵者」的奖励一起领取。**请先领取尚未结算的奖励。** 主手持卡右键凯瑟琳，会重新抽取你的每日委托，将每周任务推进到下周的同一天，同时刷新两类商店，清除待领奖励、购买记录，重置未锁定商品的限购。玩家背包、累计统计、其他玩家进度和世界时间保持不变。

重置卡可以多次获得，每人每个自然周只能使用 1 张，失败不扣卡。仍按服务器系统时区在每周一凌晨 4 点正常重置。

**商店刷新卡**（`teyvatshop:shop_refresh_card`）右键凯瑟琳可刷新两类商店，保留委托和每周任务进度。对流浪商人使用可补满已售罄的非宝石交易。

**锁定卡**（`teyvatshop:shop_lock_card`）在常规商店售价 **10 摩拉**，每次商店刷新限购 **1 张**。原版村庄宝箱有 0.5% 的概率出现 1 张，每点正幸运增加 0.1 个百分点，最高 2.5%。每箱最多 1 张。

点击每日商店「交易」左侧的小锁，确认后消耗 1 张锁定卡。锁定期间仍可购买。跨游戏日、使用商店刷新卡或重置卡都会保留锁定商品及剩余购买次数。锁定卡可取代完美宝石的倒计时。商品售罄后自动解锁，下次刷新时补货。两种刷新操作也会保留尚未查看、处于自动锁定状态的完美宝石。

### 凯瑟琳商店

**每日商店**替换默认的前三个装备池。反复打开界面不会重抽商品或重置限购次数。

| 每日商品 | 售价 | 每轮限购 |
| --- | --- | ---: |
| 普通（49%）或无瑕（49%）宝石 | 32 原石 + 10 摩拉 | 2 次 |
| 完美宝石（2%） | 64 原石 + 4 颗星辉量子宝石，缺少该物品时改用 4 个下界合金锭 | 1 次 |
| 神话装备，40 刻后揭晓 | 16–64 原石，重锤另需 1 个沉重核心 | 1 次 |
| 随机词缀钻石装备或 CIR 材料 | 16 原石 + 10 摩拉 | 2 次 |
| 同种神化珍宝材料 ×8 | 见下表 | 2 次 |

**第四栏**每轮只抽取一种珍宝材料，两份商品的种类和售价相同。

| 珍宝材料 | 出现概率 | 每份 8 个的售价 |
| --- | ---: | --- |
| 蓝色 · 发光水晶碎片 | 45% | 6 原石 + 5 摩拉 |
| 紫色 · 玄奥沙 | 35% | 12 原石 + 10 摩拉 |
| 橙色 · 神铸珍珠 | 20% | 24 原石 + 20 摩拉 |

**宝石**　最低纯度高于碎裂的宝石种类有双倍权重。完美宝石锁定期间不随每日商店刷新。连续看到商品 2 秒后解除自动锁定。若未使用锁定卡，再过 10 分钟游戏时间，第一格从全部三种纯度中重新抽取并重置限购。

**神话装备**　普通装备分为 1–3 孔（58%，16 原石）和 4 孔（30%，24 原石）。下界合金（7.5%）和监守者装备（2.5%）均为 4 孔，售价 48 原石。未安装幽邃黑暗时，监守者档改为普通四孔装备。重锤（2%）售价 64 原石加 1 个沉重核心，固定四孔，必带暴击率、暴击伤害和实体交互距离。

**材料**　同时注册 `kubejs:eternal_certus_gem` 和 `kubejs:redstone_reinforce_gem` 时，第三格随机出售 1 个永恒赛特斯宝石、16 个红石强化石、16 颗退化宝石或 8 份远古残骸粉。缺少退化宝石时改售 8 个恶魂之泪，缺少远古残骸粉时改售 8 个下界合金碎片。若前两种基础材料未同时注册，第三格回退为随机词缀钻石装备，普通至史诗四档等概率。

**常规商店**最多新增六种联动材料，每人每种商品每个商店日限购 **10 份**。只上架已注册的物品，保留整合包已有的同类商品设置。

| 可选模组 | 每份商品 | 摩拉 |
| --- | --- | ---: |
| AE2 | 赛特斯石英水晶 ×8 | 2 |
| AE2 | 福鲁伊克斯水晶 ×4 | 2 |
| 机械动力 | 玫瑰石英 ×4 | 2 |
| 机械动力 | 安山合金 ×8 | 2 |
| ExtendedAE | 恩特罗水晶 ×4 | 4 |
| ExtendedAE Plus | 莱卓罗水晶 ×2 | 4 |

**地区限定**位于常规商店底部。下表各项末尾的数字为每份摩拉售价。每人每个商店日每种限购 10 份，山羊角限购 1 份，细雪桶限购 2 份。

| 凯瑟琳所在群系 | 商品一 | 商品二 | 商品三 |
| --- | --- | --- | --- |
| 寒冷 | 雪块 ×16 · 1 | 蓝冰 ×4 · 3 | 篝火 ×2 · 2 |
| 常规 | 粗铁 ×2 · 2 | 煤炭 ×2 · 1 | 粗金 ×2 · 2 |
| 炎热 | 平滑砂岩 ×16 · 1 | 随机同色带釉陶瓦 ×8 · 2 | 枯死的灌木 ×2 · 1 |
| 高原山地 | 绿宝石 ×16 · 2 | 随机山羊角 ×1 · 5 | 细雪桶 ×1 · 2 |

以凯瑟琳脚下的生物群系为准。优先识别山地和高原标签，其他群系按基础温度划分，低于 0.15 为寒冷，达到 1.0 为炎热，其余为常规。商店刷新前陶瓦颜色和山羊角音色保持不变。同一玩家在同类地区找另一位凯瑟琳也不会重置限购。

### 村民与流浪商人

| 村民 | 触发条件与概率 | 基础交易 |
| --- | --- | --- |
| 学徒牧师 | 出现金锭换绿宝石时，25% 概率替换 | 24–36 个绿宝石换 2 枚摩拉 |
| 学徒农民 | 50% 概率替换一项新解锁的交易 | 3 个绿宝石换 1 个胡椒 |
| 专家农民 | 出现谜之炖菜时，50% 概率替换其中一项 | 二星料理 4 个绿宝石，三星料理 8 个绿宝石 |
| 大师农民 | 三星料理换菜时有 10% 概率升级为四星 | 四星料理 24 个绿宝石，供应至次日黎明 |

每位农民的料理**每次补货限购 2 份**，所有玩家共享库存，每次交易买 1 份。换菜本身不会补货。牧师的摩拉和农民的胡椒沿用被替换交易的限购次数。

菜池排除饮品和角色特色料理。已有料理的农民**升至大师时立即换菜一次**。二星菜只会换成其他二星菜。基础价格随当前料理星级调整，仍受原版村民折扣和供需影响。

<details>
<summary>农民什么时候换菜？</summary>

上架当天算第 1 个游戏日。第 7 天白天首次补货时有 10% 概率换菜，第 8 天为 20%，第 9 天起为 30%。当天没有补货就不抽取。换菜后，接下来 7 个完整游戏日保持不变，之后从 10% 重新开始。晋升大师可提前触发换菜。四星料理次日换回另一道三星料理，不额外补货。即使原本有两项谜之炖菜，也只判定一次，最多替换一项。

</details>

**流浪商人**的三项交易独立抽取。

- **原石（25%）** — 32 个绿宝石换 1 原石，限购 5 次。每位商人只判定一次，命中后从全部稀有交易中随机替换一格。开启实验性交易平衡时，两格稀有交易均可被选中，普通交易中的鱼桶保留。
- **摩拉（50%）** — 16 个绿宝石换 2 摩拉，限购 5 次。随机移除一项植物或树苗交易，单独新增摩拉交易。没有植物或树苗时直接追加。旧版 32 个绿宝石换 1 摩拉的交易会在加载时更新，保留已购买次数。
- **神化宝石（10%）** — 32 个绿宝石换 1 枚有瑕宝石，或 64 个绿宝石换 1 枚普通宝石，两档等概率，限购 1 次。符合纯度要求的通用及主世界宝石为一组，其他维度宝石为一组，两组各占 50%。若一组为空则从另一组抽取。

原石、原石块、原石刀和大伟黑金卡的名称使用完美宝石的动态彩虹色，摩拉、摩拉块和重置卡使用神话金色。商店刷新卡和锁定卡使用神化紫色。四种卡都可在提瓦特乐事创造物品栏找到。已明确设置的名称颜色优先。

### 宝石分拣

将一枚宝石放进机械动力的**属性过滤器**，选择 `#apoth:gem/perfect`，就能把所有种类的完美宝石分到同一条传送带上。也可用黑名单排除某档纯度。[宝石清单](gem-tags.json)列出了支持的种类，文末附[六档纯度标签](#purity-tags-纯度标签)。

旧版 `#minecraft:apothgem/…` 属性在读取时自动转换，嵌套在**列表过滤器**中的属性过滤器同样适用。保留原槽位、黑白名单和反选设置。旧配方仍可使用旧标签。

### 活跃在线榜

「活跃在线榜」按现实秒数累计，超过六小时和跨周后仍会继续记录。[原版计分板](#scoreboard-and-data-计分板与存档)从创建目标后开始计数。要显示历史统计和离线玩家，请为 Stats Helper 7.5.1 安装 [MCDR 配套脚本](integrations/mcdr/README.md)，然后执行 `!!stats scoreboard custom onlineTime`。

---

## Reference / 技术参考

### Purity tags 纯度标签

| Tag / 标签 | Purity / 纯度 | Types in the [CIR catalog](gem-tags.json) / CIR 清单种类数 |
| --- | --- | ---: |
| `#apoth:gem/cracked` | Cracked / 碎裂 | 13 |
| `#apoth:gem/chipped` | Chipped / 开裂 | 13 |
| `#apoth:gem/flawed` | Flawed / 有瑕 | 21 |
| `#apoth:gem/normal` | Normal / 普通 | 22 |
| `#apoth:gem/flawless` | Flawless / 无瑕 | 23 |
| `#apoth:gem/perfect` | Perfect / 完美 | 23 |

All Apotheosis gems share `apotheosis:gem`. The add-on checks components on each stack, so an item ID alone cannot tell purities apart. Standard recipe ingredients use component predicates. In KubeJS, test a stack with `Ingredient.of('#apoth:gem/perfect').test(stack)`.

所有神化宝石共用 `apotheosis:gem` 物品 ID。附属按物品堆的宝石种类和纯度组件判定，普通配方原料会展开为组件条件。只读取物品 ID 的模组无法区分纯度。KubeJS 可用上面的写法判断物品堆。

### Scoreboard and data 计分板与存档

```mcfunction
/scoreboard objectives add onlineTime minecraft.custom:cir_daily_shop.online_time {"text":"Active Playtime"}
/scoreboard objectives setdisplay sidebar onlineTime
```

- `minecraft:custom` → `cir_daily_shop:online_time` holds lifetime active seconds. The server samples up to two players per tick, normally once per player every 20 ticks. 该统计按秒保存累计活跃时长，每刻最多采样两人，通常每人每 20 刻一次。
- `data/teyvatshop_expeditions.dat` stores daily routes, return times and unclaimed results by player UUID. 按玩家 UUID 保存每日路线、返回时间和未领取的派遣结果。
- `data/cir_daily_shop_weekly.dat` stores weekly progress and rolls by player UUID. 按玩家 UUID 保存周任务进度和抽取结果。
- `data/cir_daily_shop_farmer_dishes.dat` tracks only expert and master farmers with a dish offer. 只登记已有本附属料理交易的专家和大师农民。
- `cir_online_time.py` is an optional [MCDR plugin](integrations/mcdr/README.md). 将配套脚本放入 MCDR 的 `plugins` 文件夹，游戏的 `mods` 文件夹只需安装附属 JAR。

<details>
<summary>Pack configuration / 整合包配置</summary>

The daily shop checks for enabled gold, iron, and diamond equipment pools in that order before replacing the first three offers. The new rarity material slot follows the third offer. Later offers keep their order. The regular shop skips items already listed, including disabled offers. The two equipment pools can be inspected in [mythic_gear.json](src/main/resources/data/cir_daily_shop/tags/item/mythic_gear.json) and [diamond_gear.json](src/main/resources/data/cir_daily_shop/tags/item/diamond_gear.json).

每日商店前三栏须依次为启用的金、铁、钻石默认装备池，才会自动替换。在第三栏之后插入珍宝材料，其余商品依次顺延。常规商店跳过已配置的同类商品，包括已禁用项。上方两个文件分别列出神话品质装备池和钻石装备池。

</details>

<details>
<summary>Build and tests / 构建与测试</summary>

Use Python 3.11+ and JDK 21. Supply a single-line, platform-separated development classpath for mapped, NeoForge-patched Minecraft 1.21.1 including MixinExtras. The mod directory must include Teyvat’s Delight, Apotheosis, Apothic Enchanting, and Placebo. Offline checks also inspect Create 6.0.10. Pass `--kubejs` to include local gem overrides.

使用 Python 3.11 及以上版本和 JDK 21。类路径文件写入一行含 MixinExtras 的 NeoForge 1.21.1 开发环境类路径，使用系统分隔符。模组目录需含提瓦特乐事、神化、神化附魔和 Placebo。离线检查还需机械动力 6.0.10，可选传入 `--kubejs` 读取本地宝石覆盖配置。

```sh
python build.py --mods /path/to/mods --jdk /path/to/jdk-21 --classpath-file /path/to/classpath.txt
python tests/check.py --mods /path/to/mods --jdk /path/to/jdk-21 --gson /path/to/gson-2.10.1.jar
```

[Server GameTests](tests/gametest) run as a separate test mod. Compile its Java sources against the development classpath and add-on classes, copy the test resources into the output, and load both class directories on an isolated NeoForge 1.21.1 GameTest server. Use stock Teyvat’s Delight settings and `-Dneoforge.enabledGameTestNamespaces=cir_daily_test`. The suite covers purchase limits, multiplayer isolation, mission payouts, save data, playtime, trades, and installed integrations. Check the client interface in game separately.

服务端 GameTest 是独立测试模组。用开发类路径和附属编译结果编译测试源码，复制测试资源到输出目录，在独立 NeoForge 1.21.1 GameTest 服务端加载两个类目录，使用提瓦特乐事默认配置和上述启动参数。测试覆盖限购、多人数据隔离、任务奖励、存档、活跃时长、交易及已安装的联动模组。客户端界面需另行实机检查。

</details>

## Credits / 致谢

An unofficial add-on by Real_Infinistar for Teyvat’s Delight and Apotheosis. Distributed under the [MIT License](LICENSE). Upstream mods retain their own licenses. The code and cover art were created with AI assistance.

本项目由 Real_Infinistar 制作，是提瓦特乐事与神化的非官方附属，采用 [MIT 协议](LICENSE)。上游模组保留各自的许可。代码与封面使用了 AI 辅助。
