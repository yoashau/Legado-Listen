#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
"""Prepare the pinned Sigma checkout, run tests, or build a signed release."""

import json
import os
from pathlib import Path
import shutil
import subprocess
import sys

ROOT = Path(__file__).resolve().parent
SIGMA = ROOT / "build" / "sigma"
REVISION = "4cfe9f7fd2f64507a80357c672c165cfee8d4c3c"


def prepare(test):
    npm = "npm.cmd" if os.name == "nt" else "npm"
    command = ["test"] if test else ["run", "build"]
    subprocess.run([npm, *command], cwd=ROOT / "synthesis", check=True)
    if not (SIGMA / ".git").is_dir():
        subprocess.run([
            "git", "clone", "-c", "core.autocrlf=false", "--depth", "1",
            "--branch", "3.26.021623", "https://github.com/Luoyacheng/legado-E.git", SIGMA,
        ], check=True)
    revision = subprocess.check_output(["git", "rev-parse", "HEAD"], cwd=SIGMA, encoding="ascii")
    if revision.strip() != REVISION:
        raise SystemExit("Sigma 工作副本的版本与锁定版本不符。")
    subprocess.run([sys.executable, ROOT / "prepare.py", SIGMA], check=True)


def signing_environment():
    config = Path(os.environ.get("XDG_CONFIG_HOME") or Path.home() / ".config")
    directory = Path(os.environ.get("LEGADO_SIGNING_DIR") or config / "legado/android-signing").resolve()
    store = directory / "release.p12"
    password = directory / "password"
    if not store.is_file() or not password.is_file():
        raise SystemExit(f"请在 {directory} 放入 release.p12 和 password。")
    secret = password.read_text(encoding="utf-8").rstrip("\n")
    if not secret:
        raise SystemExit("签名密码为空。")
    return dict(os.environ, ORG_GRADLE_PROJECT_RELEASE_STORE_FILE=str(store),
                ORG_GRADLE_PROJECT_RELEASE_STORE_PASSWORD=secret,
                ORG_GRADLE_PROJECT_RELEASE_KEY_ALIAS="legado-reader",
                ORG_GRADLE_PROJECT_RELEASE_KEY_PASSWORD=secret)


def main(args):
    mode = args[0] if args and args[0] in ("--prepare", "--test") else None
    if mode:
        args = args[1:]
    env = None if mode else signing_environment()
    prepare(mode == "--test")
    if mode == "--prepare":
        return
    wrapper = "gradlew.bat" if os.name == "nt" else "gradlew"
    gradle = os.environ.get("GRADLE_BIN") or SIGMA / wrapper
    if mode == "--test":
        subprocess.run([gradle, ":app:testAppReleaseUnitTest", "--tests",
                        "io.legado.app.inkaura.*", *args], cwd=SIGMA, check=True)
        return
    subprocess.run([gradle, ":app:assembleAppRelease", *args], cwd=SIGMA, env=env, check=True)
    output = SIGMA / "app/build/outputs/apk/app/release"
    metadata = json.loads((output / "output-metadata.json").read_text(encoding="utf-8"))
    artifact = metadata["elements"][0]
    destination = ROOT / "dist" / f'Legado-{artifact["versionName"]}.apk'
    destination.parent.mkdir(exist_ok=True)
    shutil.copyfile(output / artifact["outputFile"], destination)
    print(destination)


if __name__ == "__main__":
    try:
        main(sys.argv[1:])
    except subprocess.CalledProcessError as error:
        raise SystemExit(error.returncode)
