#!/usr/bin/env python3
"""구매 에셋을 합쳐 맵에 쓸 소품을 만든다. 결과는 저장소 루트 assets/Custom/props/ 아래에 둔다.

결과물도 구매 에셋에서 나온 파생물이라 저장소에 올리지 않는다(assets/는 .gitignore). 이 스크립트만 커밋한다.
에셋을 새로 받았거나 이 파일을 고쳤으면 다시 돌린다: `python3 scripts/compose-assets.py` (Pillow 필요).
만든 키는 look.ts에서 'Custom/props/...'로 쓰고, 그다음 scripts/gen-assets.py로 목록을 다시 만든다.
"""
import os

from PIL import Image, ImageDraw

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
ASSETS = os.path.join(ROOT, 'assets')
OUT = os.path.join(ASSETS, 'Custom', 'props')


def load(key):
    return Image.open(os.path.join(ASSETS, key + '.png')).convert('RGBA')


def save(img, name):
    path = os.path.join(OUT, name + '.png')
    os.makedirs(os.path.dirname(path), exist_ok=True)
    img.save(path)
    print('만듦:', os.path.relpath(path, ROOT), img.size)


def canvas(w, h):
    return Image.new('RGBA', (w, h), (0, 0, 0, 0))


def ashtray():
    """스탠드형 재떨이(16×32). 팩에 없어서 직접 그린다: 받침, 기둥, 은색 그릇, 모래, 꽁초."""
    img = canvas(16, 32)
    d = ImageDraw.Draw(img)
    outline = (28, 30, 38, 255)
    d.ellipse((3, 28, 12, 31), fill=(0, 0, 0, 70))  # 그림자
    d.rectangle((5, 27, 10, 29), fill=outline)  # 받침
    d.rectangle((6, 27, 9, 28), fill=(92, 98, 110, 255))
    d.rectangle((7, 15, 8, 27), fill=outline)  # 기둥
    d.rectangle((3, 11, 12, 15), fill=outline)  # 그릇 테두리
    d.rectangle((4, 12, 11, 14), fill=(178, 186, 196, 255))  # 은색 그릇
    d.rectangle((4, 14, 11, 14), fill=(128, 136, 148, 255))
    d.rectangle((5, 12, 10, 12), fill=(214, 200, 160, 255))  # 모래
    d.point((6, 11), fill=(240, 240, 236, 255))  # 꽁초
    d.point((7, 11), fill=(240, 240, 236, 255))
    d.point((8, 11), fill=(214, 120, 60, 255))
    return img


def bench_with_ashtray():
    """갑판 벤치 오른쪽에 재떨이(48×32). 조사 지점 '벤치와 재떨이'."""
    bench = load('Cruise_Ship/props/deck/deck_bench')  # 32×16
    img = canvas(48, 32)
    img.alpha_composite(bench, (0, 16))
    img.alpha_composite(ashtray(), (29, 0))
    save(img, 'deck/bench_ashtray')


def umbrella_table():
    """파라솔 기둥이 탁자 가운데에 꽂히게 합친다(32×48)."""
    umbrella = load('Cruise_Ship/props/deck/deck_umbrella')  # 32×32, 기둥 끝 (16, 31)
    table = load('Cruise_Ship/props/deck/deck_table')  # 32×32, 상판 가운데 약 (16, 14)
    img = canvas(32, 48)
    img.alpha_composite(table, (0, 16))
    img.alpha_composite(umbrella, (0, 0))
    save(img, 'deck/umbrella_table')


def banquet_table():
    """연회 테이블 위아래로 같은 의자를 줄 맞춰 놓는다(64×64). 조사 지점 '연회 VIP 테이블'."""
    table = load('Cruise_Ship/props/dining/captains_table')  # 64×32
    down = load('Modern_Restaurant/props/dining/chair_oak_down')  # 16×16, 탁자를 보는 의자
    up = load('Modern_Restaurant/props/dining/chair_oak_up')
    img = canvas(64, 64)
    for x in (8, 24, 40):
        img.alpha_composite(down, (x, 6))
    img.alpha_composite(table, (0, 14))
    for x in (8, 24, 40):
        img.alpha_composite(up, (x, 40))
    save(img, 'dining/banquet_table')


def nightstand_lamp():
    """협탁 위 스탠드(16×32)."""
    stand = load('Cruise_Ship/props/cabin/nightstand')  # 16×16
    lamp = load('Cruise_Ship/props/cabin/bedside_lamp')  # 16×16
    img = canvas(16, 32)
    img.alpha_composite(stand, (0, 16))
    img.alpha_composite(lamp, (0, 7))
    save(img, 'cabin/nightstand_lamp')


def console_safe():
    """낮은 수납장 위에 올린 객실 금고(32×32). 조사 지점 '개인 금고'. 바닥에 따로 놓으면 어색해서 가구 위에 둔다."""
    console = load('Modern_Hotel/props/rooms/tv_console')  # 32×16
    safe = load('Modern_Hotel/props/rooms/safe')  # 16×16
    img = canvas(32, 32)
    img.alpha_composite(console, (0, 16))
    img.alpha_composite(safe, (14, 3))
    save(img, 'cabin/console_safe')


if __name__ == '__main__':
    bench_with_ashtray()
    umbrella_table()
    banquet_table()
    nightstand_lamp()
    console_safe()
