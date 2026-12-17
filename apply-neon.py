#!/usr/bin/env python3
from pathlib import Path
import shutil
root=Path(__file__).resolve().parent
for src in (root/'neon-overlay').rglob('*.kt'):
    dst=root/'OwnTV'/'app/src/main/java/tv/own/owntv/ui/theme/'/src.name
    if not dst.exists(): raise RuntimeError(f'Missing {dst}')
    shutil.copyfile(src,dst)

# Use upstream's updated playback core (Stalker VOD and episode fixes).
versions = root / 'OwnTV/gradle/libs.versions.toml'
s = versions.read_text()
old = 'owntvCore = "1.0.71"'
if old not in s: raise RuntimeError('Unexpected OwnTV core version')
versions.write_text(s.replace(old, 'owntvCore = "1.0.72"'))
