import importlib.util
import json
from pathlib import Path
import tempfile
from types import SimpleNamespace
import unittest
from unittest.mock import Mock
from uuid import uuid4

import cir_online_time as bridge


class OnlineTimeTest(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.world = Path(tmp.name)
        self.stats = self.world / "stats"
        self.stats.mkdir()
        self.players = {}
        self.commands = []
        self.messages = []
        self.server = SimpleNamespace(execute=self.commands.append, get_plugin_instance=lambda _: self.helper)
        self.source = SimpleNamespace(get_server=lambda: self.server, reply=self.messages.append)
        self.config = SimpleNamespace(get_world_path=lambda: self.world, save_world_on_scoreboard=True)
        self.original = Mock()
        self.helper = SimpleNamespace(
            constants=SimpleNamespace(ScoreboardName="StatsHelper"), config=self.config, flag_unload=False,
            build_scoreboard=self.original, get_player_list=Mock(side_effect=lambda _: list(self.players.items())),
            trigger_save_all=Mock(), show_scoreboard=lambda server: server.execute("scoreboard objectives setdisplay sidebar StatsHelper")
        )
        bridge.on_load(self.server, None)
        self.addCleanup(bridge.on_unload, self.server)

    def player(self, name, value):
        uuid = self.players.setdefault(name, str(uuid4()))
        path = self.stats / (uuid + ".json")
        path.write_text(json.dumps({"stats": {"minecraft:custom": {"cir_daily_shop:online_time": value}}}), encoding="utf-8")
        return path

    def display(self):
        self.helper.build_scoreboard(self.source, "custom", "onlineTime")

    def test_offline_and_malformed_stats(self):
        self.player("Active", 7200)
        self.player("Offline", 90000)
        self.player("Damaged", 0).write_text("{", encoding="utf-8")
        self.player("Empty", 0)
        self.player("Negative", -1)
        self.player("Huge", 2147483648)
        self.player("Boolean", True)
        self.player("@a", 123)
        self.players["Invalid"] = "../world"
        self.display()
        self.helper.trigger_save_all.assert_called_once_with(self.server)
        self.helper.get_player_list.assert_called_once_with(False)
        self.assertEqual(self.commands[0], "scoreboard objectives remove StatsHelper")
        prefix = "scoreboard objectives add StatsHelper minecraft.custom:cir_daily_shop.online_time "
        self.assertTrue(self.commands[1].startswith(prefix))
        self.assertEqual(json.loads(self.commands[1][len(prefix):])["text"], "活跃在线榜")
        self.assertEqual(self.commands[2:], [
            "scoreboard players set Active StatsHelper 7200",
            "scoreboard players set Offline StatsHelper 90000",
            "scoreboard players set Empty StatsHelper 0",
            "scoreboard objectives setdisplay sidebar StatsHelper",
        ])

    def test_missing_stats_does_not_replace_existing_board(self):
        self.display()
        self.assertEqual(len(self.messages), 1)
        self.stats.rmdir()
        self.display()
        self.assertEqual(len(self.messages), 2)
        self.assertFalse(self.commands)

    def test_unrelated_commands_and_reload(self):
        bridge.on_load(self.server, None)
        self.helper.build_scoreboard(self.source, "custom", "play_time", "Test", True)
        self.original.assert_called_once_with(self.source, "custom", "play_time", "Test", True)
        self.assertFalse(self.commands)
        bridge.on_unload(self.server)
        self.assertIs(self.helper.build_scoreboard, self.original)
        bridge.on_load(self.server, None)
        self.helper.build_scoreboard = Mock()
        bridge.on_unload(self.server)
        self.assertIsNot(self.helper.build_scoreboard, self.original)

    def test_one_build_at_a_time_and_explicit_title(self):
        self.player("Alice", 61)
        self.helper.trigger_save_all.side_effect = lambda _: self.display()
        self.display()
        self.assertEqual(len(self.commands), 4)
        self.assertEqual(len(self.messages), 1)
        self.config.save_world_on_scoreboard = False
        self.helper.build_scoreboard(self.source, "custom", "onlineTime", "Seconds", True)
        self.assertEqual(len(self.commands), 8)
        self.helper.get_player_list.assert_called_with(True)
        self.assertIn("Seconds", self.commands[5])
        self.helper.trigger_save_all.assert_called_once()

    @unittest.skipUnless(importlib.util.find_spec("stats_helper"), "Set PYTHONPATH to Stats Helper 7.5.1")
    def test_real_command_tree(self):
        import stats_helper as helper
        from stats_helper.config import Config

        bridge.on_unload(self.server)
        self.helper = helper
        self.player("Alice", 9500)
        self.player("BotTwo", 22)
        helper.PLUGIN_ID = "stats_helper"
        helper.config = Config()
        helper.config.server_path = str(self.world)
        helper.config.world_folder = "."
        helper.config.save_world_on_scoreboard = False
        Config.set_instance(helper.config)
        helper.uuid_list = self.players
        self.server.register_command = Mock()
        helper.register_command(self.server)
        bridge.on_load(self.server, None)
        self.server.register_command.assert_called_once()
        root = self.server.register_command.call_args[0][0]
        callbacks = root._entry_execute(self.source, "!!stats scoreboard custom onlineTime")
        self.assertEqual(len(callbacks), 1)
        invoker = SimpleNamespace(invoke_sync=lambda func, args: func(*args))
        thread = callbacks[0].scheduled_callback.invoke(invoker)
        thread.join(timeout=4)
        self.assertFalse(thread.is_alive())
        self.assertEqual(len(self.commands), 4)
        self.assertIn("minecraft.custom:cir_daily_shop.online_time", self.commands[1])
        self.assertEqual(self.commands[2], "scoreboard players set Alice StatsHelper 9500")
        self.assertEqual(self.commands[-1], "scoreboard objectives setdisplay sidebar StatsHelper")


if __name__ == "__main__":
    unittest.main()
