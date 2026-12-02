#!/usr/bin/env python3
"""Configure only disposable Supabase CLI 2.x labs; never touch a remote project."""
import pathlib
import re
import secrets
import socket
import sys
import tomllib

RANGES = {
    "four-sm01": 21000, "four-native": 22000, "four-application": 23000,
    "standalone-sm01": 24000, "standalone-native": 25000, "standalone-application": 26000,
    "four-native-v2": 27000, "standalone-native-v2": 28000,
}
PORT_RE = re.compile(r"(?m)^([ \t]*(?:port|shadow_port|smtp_port|pop3_port|inspector_port)[ \t]*=[ \t]*)(\d+)([ \t]*(?:#.*)?)$")

def configure(source, profile):
    start = RANGES[profile]
    name = "naxa-" + profile + "-" + secrets.token_hex(6)
    result, count = re.subn(r"(?m)^project_id\s*=.*$", 'project_id = "' + name + '"', source)
    if count != 1:
        raise ValueError("Expected exactly one project_id")
    if not profile.endswith("sm01"):
        for key, value in [("enable_refresh_token_rotation", "true"), ("refresh_token_reuse_interval", "10")]:
            result, count = re.subn(r"(?m)^" + key + r"\s*=.*$", key + " = " + value, result)
            if count != 1:
                raise ValueError("Missing unique " + key)
    reserved = []
    chosen = []
    def allocate(match):
        for port in range(start, start + 500):
            sock = socket.socket()
            try:
                sock.bind(("0.0.0.0", port))
            except OSError:
                sock.close()
                continue
            reserved.append(sock)
            chosen.append(port)
            return match[1] + str(port) + match[3]
        raise RuntimeError("No free port in dedicated lab range")
    try:
        result = PORT_RE.sub(allocate, result)
        cfg = tomllib.loads(result)
        if cfg["project_id"] != name or len(chosen) != len(set(chosen)):
            raise ValueError("Lab identity or port collision")
        for key in ("api", "db"):
            if cfg[key]["port"] not in chosen:
                raise ValueError("Port not isolated: " + key)
        if cfg["db"]["shadow_port"] not in chosen:
            raise ValueError("Shadow port not isolated")
        if not profile.endswith("sm01") and (cfg["auth"]["enable_refresh_token_rotation"] is not True or cfg["auth"]["refresh_token_reuse_interval"] != 10):
            raise ValueError("Auth configuration mismatch")
        return result, name, chosen
    finally:
        for sock in reserved:
            sock.close()

if __name__ == "__main__":
    path = pathlib.Path(sys.argv[1])
    if path.parts[-2:] != ("supabase", "config.toml") or len(sys.argv) != 3:
        raise SystemExit("Expected supabase/config.toml and known lab profile")
    result, name, ports = configure(path.read_text(), sys.argv[2])
    path.write_text(result)
    print("NAXA_LOCAL_LAB", name, "ports", ",".join(map(str, ports)))
