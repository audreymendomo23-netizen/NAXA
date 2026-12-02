#!/usr/bin/env python3
"""Compare documented GoTrue v2 with legacy on a disposable NAXA CI stack.
Never changes hosted configuration, existing container or database schema.
"""
import json
import os
import pathlib
import re
import subprocess
import sys
import tempfile
import time
import tomllib
import urllib.parse
import urllib.request

def command(*args):
    return subprocess.run(args, check=True, stdout=subprocess.PIPE, stderr=subprocess.PIPE, text=True).stdout.strip()

def main():
    config = pathlib.Path(sys.argv[1]).resolve()
    root = pathlib.Path(os.environ["RUNNER_TEMP"]).resolve()
    if not config.is_relative_to(root) or config.parts[-2:] != ("supabase", "config.toml"):
        raise ValueError("not a disposable CI config")
    project = tomllib.loads(config.read_text())["project_id"]
    if not re.fullmatch(r"naxa-(four|standalone)-native-v2-[0-9a-f]{12}", project):
        raise ValueError("not an isolated v2 project")
    for key, scheme in (("API_URL", "http"), ("DB_URL", "postgresql")):
        url = urllib.parse.urlsplit(os.environ[key])
        if url.scheme != scheme or url.hostname not in ("127.0.0.1", "localhost"):
            raise ValueError("local endpoint required")
    original = "supabase_auth_" + project
    info = json.loads(command("docker", "inspect", original))[0]
    if info["Name"] != "/" + original or not info["State"]["Running"]:
        raise ValueError("unexpected Auth container")
    networks = list(info["NetworkSettings"]["Networks"])
    if len(networks) != 1 or project not in networks[0]:
        raise ValueError("unexpected Auth network")
    env = dict(item.split("=",1) for item in info["Config"]["Env"] if "=" in item)
    db = urllib.parse.urlsplit(env["GOTRUE_DB_DATABASE_URL"])
    if db.hostname != "supabase_db_" + project:
        raise ValueError("Auth database is not the isolated lab")
    env.update(GOTRUE_SECURITY_REFRESH_TOKEN_ALGORITHM_VERSION="2",
               GOTRUE_SECURITY_REFRESH_TOKEN_UPGRADE_PERCENTAGE="100",
               GOTRUE_SECURITY_REFRESH_TOKEN_ALLOW_REUSE="false",
               GOTRUE_SECURITY_REFRESH_TOKEN_ROTATION_ENABLED="true",
               GOTRUE_SECURITY_REFRESH_TOKEN_REUSE_INTERVAL="10",
               GOTRUE_API_HOST="0.0.0.0", GOTRUE_API_PORT="9999")
    if any("\n" in value or "\r" in value for value in env.values()):
        raise ValueError("unexpected multiline local config")
    name = original + "-v2-probe"
    started = False
    try:
        with tempfile.TemporaryDirectory(dir=root) as directory:
            file = pathlib.Path(directory) / "local.env"
            fd = os.open(file, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
            with os.fdopen(fd,"w") as handle:
                handle.write("\n".join(k+"="+v for k,v in env.items())+"\n")
            command("docker","run","--rm","--detach","--name",name,
                    "--network",networks[0],"--publish","127.0.0.1::9999",
                    "--env-file",str(file),info["Image"])
            started = True
        address = command("docker","port",name,"9999/tcp")
        if not re.fullmatch(r"127\.0\.0\.1:\d+",address):
            raise ValueError("unexpected sidecar binding")
        endpoint = "http://"+address
        for _ in range(45):
            try:
                with urllib.request.urlopen(endpoint+"/health",timeout=2) as response:
                    if response.status == 200:
                        break
            except OSError:
                time.sleep(1)
        else:
            raise RuntimeError("local v2 Auth not ready")
        print("B00_NATIVE_V2_SIDECAR_READY — local image "+info["Image"],flush=True)
        child_env = dict(os.environ,B00_DIRECT_AUTH_URL=endpoint,B00_REQUIRE_V2="1")
        subprocess.run(["node","scripts/e2e/b00-local-family-proof.cjs","native"],env=child_env,check=True)
    finally:
        if started:
            subprocess.run(["docker","rm","-f",name],stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL,check=True)

if __name__ == "__main__":
    try:
        main()
    except Exception as exc:
        # Never emit Docker config, keys, URLs or command stderr.
        print("B00_NATIVE_V2_LOCAL_FAILED — "+type(exc).__name__,file=sys.stderr)
        raise SystemExit(1)
