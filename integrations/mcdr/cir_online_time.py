"""Stats Helper bridge for !!stats scoreboard custom onlineTime."""

from functools import wraps
import json
from pathlib import Path
import re
from threading import Lock
from uuid import UUID

from mcdreforged.api.all import RTextBase

PLUGIN_METADATA = {
    "id": "cir_online_time",
    "version": "1.0.0",
    "name": "CIR Active Time",
    "dependencies": {"mcdreforged": ">=2.1.0", "stats_helper": ">=7.5.1 <7.6"},
}

_STAT = "cir_daily_shop:online_time"
_CRITERION = "minecraft.custom:cir_daily_shop.online_time"
_lock = Lock()
_hook = None


def _scores(folder, players):
    for name, raw_uuid in players:
        # Only pass literal Minecraft names and integers to the console.
        if not isinstance(name, str) or not re.fullmatch(r"[A-Za-z0-9_]{1,16}", name):
            continue
        try:
            path = folder / (str(UUID(str(raw_uuid))) + ".json")
            value = json.loads(path.read_text(encoding="utf-8"))["stats"]["minecraft:custom"][_STAT]
        except (OSError, ValueError, TypeError, KeyError):
            continue
        if type(value) is int and 0 <= value <= 2147483647:
            yield name, value


def _show(helper, source, title, list_bot):
    server = source.get_server()
    folder = Path(helper.config.get_world_path()) / "stats"
    if not folder.is_dir():
        source.reply("[CIR] 无法读取统计目录，请检查 Stats Helper 的存档路径。")
        return
    if helper.config.save_world_on_scoreboard:
        helper.trigger_save_all(server)
    rows = list(_scores(folder, helper.get_player_list(list_bot)))
    if helper.flag_unload or _hook is None:
        return
    if not rows:
        source.reply("[CIR] 尚无活跃在线统计，请确认服务端已启用相应版本的神化商店并保存统计。")
        return
    objective = helper.constants.ScoreboardName
    label = RTextBase.from_any("活跃在线榜" if title is None else title).to_json_str()
    server.execute(f"scoreboard objectives remove {objective}")
    server.execute(f"scoreboard objectives add {objective} {_CRITERION} {label}")
    for name, seconds in rows:
        server.execute(f"scoreboard players set {name} {objective} {seconds}")
    helper.show_scoreboard(server)


def on_load(server, old_module):
    # Stats Helper 7.5 hard-codes minecraft: both in file lookups and in criteria.
    # Adapt its scoreboard callback after normal command parsing and permission checks.
    # Do not register another !!stats root or modify the installed plugin on disk.
    global _hook
    if _hook is not None:
        return
    helper = server.get_plugin_instance("stats_helper")
    original = helper.build_scoreboard

    @wraps(original)
    def build(source, cls, target, title=None, list_bot=False):
        if (cls, target) != ("custom", "onlineTime"):
            return original(source, cls, target, title, list_bot)
        if not _lock.acquire(blocking=False):
            source.reply("[CIR] 活跃在线榜正在刷新，请稍候。")
            return
        try:
            _show(helper, source, title, list_bot)
        finally:
            _lock.release()

    _hook = helper, original, build
    helper.build_scoreboard = build


def on_unload(server):
    global _hook
    if _hook is not None:
        helper, original, build = _hook
        if helper.build_scoreboard is build:
            helper.build_scoreboard = original
        _hook = None
