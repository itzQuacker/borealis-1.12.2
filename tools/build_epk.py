#!/usr/bin/env python3
"""Build javascript/assets.epk with the modern textures built in.

    python3 tools/build_epk.py [overlay.zip]

Starts from the 1.12 resources in desktopRuntime/resources and lays a converted
1.12-format pack on top (default: dist/Modern_Textures_1.12.2.zip, made by
tools/convert_pack.py). Works like a resource pack would: when the overlay
replaces a texture, the old texture's animation file (.mcmeta) only stays if the
overlay doesn't bring its own and the old one still fits.
"""
import io
import os
import shutil
import subprocess
import sys
import tempfile
import zipfile

from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, 'desktopRuntime', 'resources')
OUT = os.path.join(ROOT, 'javascript', 'assets.epk')
JAR = os.path.join(ROOT, 'desktopRuntime', 'CompileEPK.jar')


def main():
    overlay = sys.argv[1] if len(sys.argv) > 1 else os.path.join(ROOT, 'dist', 'Modern_Textures_1.12.2.zip')
    tmp = tempfile.mkdtemp(prefix='epk-')
    try:
        work = os.path.join(tmp, 'resources')
        shutil.copytree(RES, work)
        z = zipfile.ZipFile(overlay)
        names = set(z.namelist())
        written = dropped_meta = 0
        for n in sorted(names):
            if not n.startswith('assets/') or n.endswith('/'):
                continue  # pack.mcmeta / pack.png belong to the pack, not the game
            dst = os.path.join(work, *n.split('/'))
            os.makedirs(os.path.dirname(dst), exist_ok=True)
            with open(dst, 'wb') as f:
                f.write(z.read(n))
            written += 1
            if n.endswith('.png') and n + '.mcmeta' not in names and os.path.exists(dst + '.mcmeta'):
                # 1.12 animated this texture; keep its animation only if the new image is
                # still a strip of square frames, otherwise drop it
                w, h = Image.open(io.BytesIO(z.read(n))).size
                if h <= w or h % w:
                    os.remove(dst + '.mcmeta')
                    dropped_meta += 1
        print('overlay: %d files, %d stale animation files removed' % (written, dropped_meta))
        subprocess.check_call(['java', '-jar', JAR, work, OUT])
        print('wrote', OUT, os.path.getsize(OUT), 'bytes')
    finally:
        shutil.rmtree(tmp, ignore_errors=True)


if __name__ == '__main__':
    main()
