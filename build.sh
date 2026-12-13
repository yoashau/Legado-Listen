#!/usr/bin/env bash
# SPDX-License-Identifier: GPL-3.0-only
set -euo pipefail

root=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
revision=4cfe9f7fd2f64507a80357c672c165cfee8d4c3c
checkout="$root/build/sigma"
if [[ "${1:-}" != --prepare ]]; then
  signing_dir=${LEGADO_SIGNING_DIR:-${XDG_CONFIG_HOME:-$HOME/.config}/legado/android-signing}
  if [[ ! -r "$signing_dir/release.p12" || ! -s "$signing_dir/password" ]]; then
    printf '缺少发布签名文件。请在 %s 放入 release.p12 和 password。\n' "$signing_dir" >&2
    exit 1
  fi
  signing_dir=$(cd -- "$signing_dir" && pwd)
fi
mkdir -p "$root/build"
npm --prefix "$root/synthesis" run build
if [[ ! -d "$checkout/.git" ]]; then
  git clone --depth 1 --branch 3.26.021623 https://github.com/Luoyacheng/legado-E.git "$checkout"
fi
if [[ "$(git -C "$checkout" rev-parse HEAD)" != "$revision" ]]; then
  echo 'Sigma 工作副本的版本与锁定版本不符。' >&2
  exit 1
fi
python3 "$root/prepare.py" "$checkout"

if [[ "${1:-}" == --prepare ]]; then
  exit
fi

cd "$checkout"
signing_password=$(<"$signing_dir/password")
ORG_GRADLE_PROJECT_RELEASE_STORE_FILE="$signing_dir/release.p12" \
ORG_GRADLE_PROJECT_RELEASE_STORE_PASSWORD="$signing_password" \
ORG_GRADLE_PROJECT_RELEASE_KEY_ALIAS=legado-reader \
ORG_GRADLE_PROJECT_RELEASE_KEY_PASSWORD="$signing_password" \
  "${GRADLE_BIN:-./gradlew}" :app:assembleAppRelease "$@"
unset signing_password
mkdir -p "$root/dist"
output=app/build/outputs/apk/app/release
python3 - "$output" "$root/dist" <<'PY'
import json
import shutil
import sys
from pathlib import Path

output, dist = map(Path, sys.argv[1:])
artifact = json.loads((output / "output-metadata.json").read_text())["elements"][0]
destination = dist / f'Legado-{artifact["versionName"]}.apk'
shutil.copyfile(output / artifact["outputFile"], destination)
print(destination)
PY
