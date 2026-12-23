# 活跃在线榜 / Active time

## 安装

1. 在游戏服务端安装带有活跃在线统计的神化商店版本。确认 MCDR 已加载 [Stats Helper 7.5.1](https://mcdreforged.com/zh-CN/plugin/stats_helper)，可用 `!!MCDR plugin install stats_helper` 安装。
2. 将 [cir_online_time.py](cir_online_time.py) 单独复制到 MCDR 的 `plugins/` 目录。重启 MCDR 或执行 `!!MCDR plugin load cir_online_time.py`。此文件不放入 Minecraft 的 `mods/` 目录。
3. 确认 Stats Helper 的 `config/StatsHelper/config.json` 中 `server_path` 和 `world_folder` 指向正确存档。建议保留默认的 `save_world_on_scoreboard: true`，刷新榜单前由 Stats Helper 执行一次 `save-all`。关闭此选项会使用上次保存时的数据。
4. 让玩家正常活动并生成统计，在聊天栏输入 `!!stats scoreboard custom onlineTime`。名称区分大小写。使用 `!!stats scoreboard hide` 隐藏，使用 `!!stats scoreboard show` 再次显示。

榜单以**现实秒**显示累计活跃时间，7,200 代表 2 小时。周任务重置后榜单继续累计。榜单使用 Stats Helper 维护的玩家名和 UUID 列表，包含有统计记录的离线玩家，沿用原有黑名单和 `-bot` 参数。切换到其他 Stats Helper 榜单时会替换当前侧边栏。

兼容脚本沿用原有命令入口，仅为 Stats Helper 的 `custom onlineTime` 计分板请求映射统计键和计分标准。其余计分板及 `query`、`rank` 保持原样。脚本不改写插件文件、配置和玩家存档。卸载脚本后恢复原有处理程序。适配范围是 Stats Helper 7.5.1 至 7.6 之前的版本，已验证 7.5.1。

## Installation

Install a server build of this add-on that records active time and [Stats Helper 7.5.1](https://github.com/TISUnion/StatsHelper). Copy only [cir_online_time.py](cir_online_time.py) to MCDR’s `plugins/` directory. Restart MCDR or run `!!MCDR plugin load cir_online_time.py`. Verify the world path in `config/StatsHelper/config.json`. Leave `save_world_on_scoreboard` enabled for up-to-date scores.

Run `!!stats scoreboard custom onlineTime` to display lifetime active seconds. The bridge uses Stats Helper’s normal command route, name filters, known offline players and existing sidebar. It adapts this scoreboard in memory, leaving other boards and queries unchanged. The player statistic is stored under `stats → minecraft:custom → cir_daily_shop:online_time` in each player’s statistics file.

## 原版计分板 / Vanilla scoreboard

无需 MCDR 也可手动创建独立的实时计分板。新建的原版计分项从创建后开始计分。使用上方的 MCDR 指令可从玩家统计文件补入历史数据。

These commands create a separate live objective. Use the MCDR command above to populate the Stats Helper sidebar with previously saved totals.

```mcfunction
/scoreboard objectives add onlineTime minecraft.custom:cir_daily_shop.online_time {"text":"活跃在线榜"}
/scoreboard objectives setdisplay sidebar onlineTime
```

## 测试 / Tests

Run `python -B -m unittest discover -s tests -v` from this directory with MCDReforged installed. Add a Stats Helper 7.5.1 checkout to `PYTHONPATH` to exercise the real command tree. The tests use a temporary world and capture console commands without connecting to Minecraft.
