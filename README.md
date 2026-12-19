# 提瓦特乐事-神化商店

**Teyvat Delight – Apotheosis Shop** brings Apotheosis gems and affix gear to Katheryne's daily shop. Wandering traders can sell Mora and gems, and Create attribute filters can sort gems by purity.

在凯瑟琳的每日商店购买神化宝石和词缀装备。流浪商人也可能出售摩拉和宝石，并支持使用机械动力的属性过滤器按纯度分拣宝石。

<p align="center"><img src="src/main/resources/shop-cover.png" width="420" alt="提瓦特乐事-神化商店"></p>

[Download / 下载](https://github.com/CIR-Server/Teyvat-Delight-Apotheosis-Shop/releases/latest) · [Changelog / 更新日志](CHANGELOG.md) · [Gem list / 逐项宝石清单](gem-tags.json)

## Installation / 安装

Minecraft 1.21.1, Java 21, NeoForge 21.1.267+ in the 21.1 series, **Teyvat Delight 1.2.1** and **Apotheosis 8.9.0** with their dependencies. Create and KubeJS are optional. Keep only one `cir_daily_shop` JAR. Install the add-on on the server and on clients that select gem attributes in Create. Restart after installation.

需要 Minecraft 1.21.1、Java 21、NeoForge 21.1.267 及以上的 21.1 系列版本、提瓦特乐事 1.2.1、神化 8.9.0 及各自的前置。机械动力和 KubeJS 可选。旧版 CIR Daily Shop 沿用相同模组 ID，请只保留一个版本。多人游戏由服务端生成交易。使用属性过滤器的客户端也要安装本模组，安装后重启。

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

## Wandering trader / 流浪商人

- Each new trade list has an independent 10% chance of offering one Mora for 32 emeralds, up to five times. 每份新交易列表有 10% 概率出现 32 绿宝石换 1 摩拉，最多 5 次。
- A separate 10% roll offers one flawed gem for 32 emeralds or one normal gem for 64 emeralds, with equal probability. One purchase. 另有独立的 10% 概率出售一枚宝石，有瑕 32 绿宝石、普通 64 绿宝石，两档等概率，限购 1 次。
- After selecting purity, the trader picks the universal/Overworld pool or the other-dimensions pool with equal probability, then picks a type uniformly. If one pool is empty, the other is used. 先选纯度，再按 50% 概率选择主世界及通用组或非主世界组，组内等概率抽取。若一组为空则从另一组抽取。
- Minimum purities are respected. Endersurge starts at flawless and cannot appear in these two trader tiers. 所有交易遵守宝石本身的最低纯度。影激宝石最低无瑕，仍可出现在每日商店和对应的过滤条件中。

## Create attribute filters / 机械动力属性过滤器

Insert a gem as the sample in an **Attribute Filter**, then choose the tag under `minecraft:apothgem/`. Select a whitelist to pass that purity or a blacklist to reject it. The type of gem can change. The selected purity stays the same.

在**属性过滤器**中放入宝石样品，选择包含 `minecraft:apothgem/` 的标签属性。白名单允许该纯度的所有宝石通过，黑名单则拦截它们。示例写法省略了默认命名空间 `minecraft:`。

| Tag / 标签 | Purity / 纯度 | Eligible types in CIR / CIR 合法种类 |
| --- | --- | ---: |
| `#apothgem/cracked` | Cracked / 碎裂 | 13 |
| `#apothgem/chipped` | Chipped / 开裂 | 13 |
| `#apothgem/flawed` | Flawed / 有瑕 | 21 |
| `#apothgem/normal` | Normal / 普通（部分汉化为正常） | 22 |
| `#apothgem/flawless` | Flawless / 无瑕 | 23 |
| `#apothgem/perfect` | Perfect / 完美 | 23 |

These are stack-aware tags. All variants share the item ID `apotheosis:gem`. The add-on checks the gem and purity components in `ItemStack.getTags()` and `ItemStack.is(TagKey)`. Standard recipe ingredients expand into NeoForge component predicates. Mods that read only the item registry or flatten stacks into item IDs cannot distinguish these variants.

这些标签按物品堆的宝石种类和纯度组件判定。普通配方原料会展开为 NeoForge 组件条件。只读取物品注册表、忽略组件的功能无法区分这六档。KubeJS 脚本可用以下写法判断一组宝石。

```js
Ingredient.of('#apothgem/perfect').test(stack)
```

## Build and checks / 构建与检查

Use Python 3.11+ and JDK 21. Provide a classpath file containing one platform-separated line with a mapped, NeoForge-patched Minecraft 1.21.1 development classpath, including MixinExtras. Point `--mods` at the installed Teyvat Delight, Apotheosis and Placebo JARs. The offline checks also inspect Create 6.0.10. Add `--kubejs` to the check command to include local gem overrides.

用 Python 3.11 及以上版本和 JDK 21 构建。类路径文件写入一行 NeoForge 1.21.1 开发环境类路径，包含 MixinExtras，按系统分隔符连接。模组目录应包含提瓦特乐事、神化和 Placebo。离线检查还需机械动力 6.0.10，可选传入 `--kubejs` 读取本地宝石配置。

```sh
python build.py --mods /path/to/mods --jdk /path/to/jdk-21 --classpath-file /path/to/classpath.txt
python tests/check.py --mods /path/to/mods --jdk /path/to/jdk-21 --gson /path/to/gson-2.10.1.jar
```

The checks inspect bytecode and simulate item stacks, filters, trade rolls and missing items. Live in-game validation is still needed. 离线检查覆盖调用位置、物品堆过滤、交易抽取及缺少物品的情况。仍需实机验证。

## Credits / 致谢

An unofficial add-on for Teyvat Delight and Apotheosis, with optional Create support. MIT licensed. The upstream mods retain their own licenses. Code and cover artwork were created with AI assistance.

本项目是非官方联动模组，使用 MIT 协议。上游模组保留各自的许可。代码和封面使用了 AI 辅助。
