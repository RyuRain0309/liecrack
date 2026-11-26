#!/usr/bin/env python3
"""src/world/look.ts가 쓰는 에셋 키를 모아 src/world/assets.ts의 목록을 다시 만든다.

Vite는 new URL('...', import.meta.url)의 리터럴만 빌드에 복사하므로 키마다 한 줄씩 적는다.
look.ts를 고친 뒤 `python3 scripts/gen-assets.py`를 돌린다. 저장소 루트 assets/에 없는 파일은 경고한다.
"""
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
LOOK = os.path.join(ROOT, 'src/world/look.ts')
OUT = os.path.join(ROOT, 'src/world/assets.ts')
ASSETS = os.path.join(os.path.dirname(ROOT), 'assets')

src = open(LOOK, encoding='utf-8').read()
consts = dict(re.findall(r"^const (\w+) = '([^']+)'", src, re.M))
keys = []


def add(k):
    if k and k not in keys:
        keys.append(k)


add(re.search(r"FLOOR_SHEET = '([^']+)'", src).group(1))
for theme in re.findall(r"cruiseWall\('(\w+)'", src):
    add(f'Cruise_Ship/tiles/tiles_walls_{theme}')
for lit in re.findall(r"`([^`]*)`", src) + re.findall(r"'([^'\n]*)'", src):
    for name, val in consts.items():
        lit = lit.replace('${' + name + '}', val)
    # 소품, 그리고 소개 화면 그림처럼 동작을 직접 적은 인물 시트(예: .../animations/cast/detective/point_left)
    if re.match(r'^[A-Z][\w&]+/props/', lit) or re.match(r'^[A-Z][\w&]+/animations/cast/\w+/\w+$', lit):
        add(lit)
detective = re.search(r"DETECTIVE_SPRITE = cast\('(\w+)', '(\w+)'\)", src)
for pack, name in re.findall(r"cast\('([\w&]+)', '(\w+)'\)", src):
    anims = ['idle', 'walk'] if (pack, name) == detective.groups() else ['idle']
    for a in anims:
        for d in ['down', 'up', 'left', 'right']:
            add(f'{pack}/animations/cast/{name}/{a}_{d}')

missing = [k for k in keys if not os.path.exists(os.path.join(ASSETS, k + '.png'))]
for k in missing:
    print('없는 파일:', k, file=sys.stderr)

old = open(OUT, encoding='utf-8').read()
start = old.index('export const ASSET_URL')
end = old.index('\n}\n', start) + 3
lines = [f"  '{k}': new URL('../../../assets/{k}.png', import.meta.url).href," for k in keys]
new = old[:start] + 'export const ASSET_URL: Record<string, string> = {\n' + '\n'.join(lines) + '\n}\n' + old[end:]
open(OUT, 'w', encoding='utf-8').write(new)
print(f'{len(keys)}개 에셋을 assets.ts에 적었다', '(없는 파일 %d개)' % len(missing) if missing else '')
