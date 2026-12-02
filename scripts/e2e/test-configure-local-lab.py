import pathlib
import socket
import unittest
from unittest.mock import patch
from importlib.machinery import SourceFileLoader

lab = SourceFileLoader("naxa_lab", str(pathlib.Path(__file__).with_name("configure-local-lab.py"))).load_module()
SAMPLE = """project_id = "default"
[api]
port = 54321
[db]
port = 54322
shadow_port = 54320
[db.pooler]
port = 54329
[studio]
port = 54323
[inbucket]
port = 54324
smtp_port = 54325
pop3_port = 54326
[analytics]
port = 54327
[edge_runtime]
inspector_port = 8083
[auth]
enable_refresh_token_rotation = false
refresh_token_reuse_interval = 20
"""
class Isolation(unittest.TestCase):
    def setUp(self):
        # Never probe the real lab ranges while a concurrent job starts Docker.
        ranges = {key: 27000 + i * 1000 for i, key in enumerate(lab.RANGES)}
        patcher = patch.dict(lab.RANGES, ranges)
        patcher.start()
        self.addCleanup(patcher.stop)
    def test_all_profiles_disjoint_and_valid(self):
        seen = set()
        names = set()
        for profile in lab.RANGES:
            rendered, name, ports = lab.configure(SAMPLE, profile)
            cfg = lab.tomllib.loads(rendered)
            self.assertNotIn(name, names)
            self.assertEqual(len(ports), 10)
            self.assertFalse(seen.intersection(ports))
            seen.update(ports)
            names.add(name)
            self.assertEqual(cfg["project_id"], name)
            if not profile.endswith("sm01"):
                self.assertTrue(cfg["auth"]["enable_refresh_token_rotation"])
                self.assertEqual(cfg["auth"]["refresh_token_reuse_interval"], 10)
    def test_occupied_port_is_not_reused(self):
        with socket.socket() as sock:
            try:
                sock.bind(("0.0.0.0", lab.RANGES["four-native"]))
            except OSError:
                self.skipTest("first port already occupied")
            _, _, ports = lab.configure(SAMPLE, "four-native")
            self.assertNotIn(lab.RANGES["four-native"], ports)
    def test_missing_database_port_fails(self):
        with self.assertRaises((KeyError, ValueError)):
            lab.configure(SAMPLE.replace("port = 54322\n", ""), "four-native")
if __name__ == "__main__":
    unittest.main()
