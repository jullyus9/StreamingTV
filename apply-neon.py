#!/usr/bin/env python3
from pathlib import Path
import shutil
root=Path(__file__).resolve().parent
for src in (root/'neon-overlay').rglob('*.kt'):
    dst=root/'OwnTV'/'app/src/main/java/tv/own/owntv/ui/theme/'/src.name
    if not dst.exists(): raise RuntimeError(f'Missing {dst}')
    shutil.copyfile(src,dst)
