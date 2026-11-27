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


def console_safe():
    """낮은 수납장 위에 올린 객실 금고(32×32). 조사 지점 '개인 금고'.
    팩의 작은 금고는 이 크기에서 상자처럼만 보여, 금고라고 바로 알 수 있는 것만 남겨 깔끔하게 그린다:
    밝은 강철 몸통(윗면 밝게, 오른쪽 그늘), 문 틈, 다이얼 하나, 세로 손잡이."""
    top, body, side, seam = (150, 156, 174, 255), (116, 122, 142, 255), (92, 98, 118, 255), (80, 86, 106, 255)
    dial, dial_dk = (214, 218, 228, 255), (140, 146, 164, 255)
    img = canvas(32, 32)
    img.alpha_composite(load('Modern_Hotel/props/rooms/tv_console'), (0, 16))
    d = ImageDraw.Draw(img)
    x0, y0, x1, y1 = 8, 3, 23, 20  # 16×18, 아래 끝이 수납장 윗면에 닿는다
    d.rectangle((x0, y0, x1, y1), fill=OUTLINE)
    d.rectangle((x0 + 1, y0 + 1, x1 - 1, y0 + 2), fill=top)
    d.rectangle((x0 + 1, y0 + 3, x1 - 1, y1 - 1), fill=body)
    d.rectangle((x1 - 1, y0 + 3, x1 - 1, y1 - 1), fill=side)
    d.rectangle((x0 + 2, y0 + 4, x1 - 2, y1 - 2), outline=seam)  # 문 틈
    cx, cy = x0 + 6, y0 + 11  # 다이얼
    d.ellipse((cx - 3, cy - 3, cx + 3, cy + 3), fill=OUTLINE)
    d.ellipse((cx - 2, cy - 2, cx + 2, cy + 2), fill=dial)
    d.point((cx, cy), fill=dial_dk)
    d.point((cx, cy - 2), fill=dial_dk)
    hx = x1 - 4  # 손잡이
    d.rectangle((hx - 1, cy - 3, hx + 1, cy + 3), fill=OUTLINE)
    d.rectangle((hx, cy - 2, hx, cy + 2), fill=dial)
    save(img, 'cabin/console_safe')


def trolley_suitcase():
    """손잡이를 뽑아 세워 둔 여행 가방(16×32). 팩의 빨간 캐리어를 황갈색 가죽 색으로 바꾼다.
    펼친 여행 가방은 흰·빨강·파랑 옷 칸이 국기처럼 보여서 이것으로 바꿨다."""
    img = load('Cruise_Ship/props/cabin/suitcase')
    recolor = {(236, 134, 112): (214, 170, 120), (208, 94, 78): (176, 130, 86), (168, 66, 58): (132, 92, 60)}
    px = img.load()
    for y in range(img.height):
        for x in range(img.width):
            if px[x, y][3] and px[x, y][:3] in recolor:
                px[x, y] = (*recolor[px[x, y][:3]], 255)
    save(img, 'cabin/suitcase_trolley')


def row(img, part, xs, y):
    for x in xs:
        img.alpha_composite(part, (x, y))


def bar_counter():
    """바 카운터 세 칸과 앞쪽 스툴 세 개(48×48). 조사 지점 '바 카운터'. 바텐더는 카운터 뒤(그림 맨 윗줄)에 선다."""
    img = canvas(48, 48)
    for x, part in ((0, 'bar_l'), (16, 'bar_m'), (32, 'bar_r')):
        img.alpha_composite(load(f'Modern_Hotel/props/lounge/{part}'), (x, 0))
    row(img, load('Modern_Hotel/props/lounge/bar_stool_burgundy'), (0, 16, 32), 28)
    save(img, 'dining/bar_counter')


def round_table_chairs():
    """원형 테이블 양옆에 의자(64×32)."""
    img = canvas(64, 32)
    img.alpha_composite(load('Modern_Restaurant/props/dining/chair_oak_right'), (5, 10))
    img.alpha_composite(load('Modern_Restaurant/props/dining/round_table_laid'), (16, 0))
    img.alpha_composite(load('Modern_Restaurant/props/dining/chair_oak_left'), (43, 10))
    save(img, 'dining/round_table_chairs')


def piano_bench():
    """그랜드 피아노와 의자(48×64)."""
    img = canvas(48, 64)
    img.alpha_composite(load('Cruise_Ship/props/dining/grand_piano'), (0, 0))
    img.alpha_composite(load('Modern_Hotel/props/lobby/piano_bench'), (16, 40))
    save(img, 'dining/piano_bench')


def lounge_set():
    """로비 휴게 공간: 소파, 커피 테이블, 마주 보는 안락의자 둘(80×64)."""
    img = canvas(80, 64)
    img.alpha_composite(load('Cruise_Ship/props/promenade/atrium_sofa'), (16, 0))
    img.alpha_composite(load('Modern_Hotel/props/lobby/armchair_mustard_right'), (6, 28))
    img.alpha_composite(load('Modern_Hotel/props/lobby/coffee_table_marble'), (24, 32))
    img.alpha_composite(load('Modern_Hotel/props/lobby/armchair_mustard_left'), (58, 28))
    save(img, 'promenade/lounge_set')


def vertical_table():
    """세로로 긴 회의 탁자(32×58). 팩에는 가로 탁자뿐이라 Office 회의 탁자의 색으로 같은 그림체로 그린다."""
    outline = (58, 58, 80, 255)
    highlight = (220, 184, 134, 255)
    top = (198, 158, 108, 255)
    front = (148, 110, 70, 255)
    shadow = (143, 142, 160, 255)
    paper = (240, 240, 236, 255)
    img = canvas(32, 58)
    d = ImageDraw.Draw(img)
    d.rectangle((1, 0, 30, 56), fill=outline)
    d.rectangle((2, 1, 29, 1), fill=highlight)  # 윗면 가장자리
    d.rectangle((2, 2, 29, 49), fill=top)  # 윗면
    d.rectangle((2, 51, 29, 55), fill=front)  # 앞면(아래쪽 짧은 변만 보인다)
    d.rectangle((2, 57, 29, 57), fill=shadow)
    for y in (7, 23, 39):  # 자리마다 서류
        for x in (5, 21):
            d.rectangle((x, y, x + 5, y + 4), fill=outline)
            d.rectangle((x + 1, y + 1, x + 4, y + 3), fill=paper)
    d.rectangle((14, 24, 17, 28), fill=outline)  # 가운데 스피커폰
    return img


def meeting_whiteboard():
    """회의 공간 머리의 화이트보드(64×32). 아래 탁자 세트와 폭을 맞추려고 가운데에 둔다. 탁자와 한 칸 띄워 놓는다."""
    img = canvas(64, 32)
    img.alpha_composite(load('Office_Building/props/office/whiteboard'), (8, 0))
    save(img, 'office/meeting_whiteboard')


def meeting_table():
    """세로 회의 탁자와 양옆 의자 세 개씩(64×64). 의자는 탁자를 향하고, 머리 쪽(위)에 화이트보드를 둔다."""
    img = canvas(64, 64)
    img.alpha_composite(vertical_table(), (16, 0))
    left = load('Modern_Hotel/props/lounge/office_chair_right')  # 탁자 왼쪽, 오른쪽(탁자)을 본다
    right = load('Modern_Hotel/props/lounge/office_chair_left')  # 탁자 오른쪽, 왼쪽(탁자)을 본다
    for y in (4, 20, 36):
        img.alpha_composite(left, (2, y))
        img.alpha_composite(right, (46, y))
    save(img, 'office/meeting_table')


def lockers_bench():
    """사물함 앞 긴 의자(32×64)."""
    img = canvas(32, 64)
    img.alpha_composite(load('Factory_&_Warehouse/props/staff/lockers'), (0, 0))
    img.alpha_composite(load('Factory_&_Warehouse/props/staff/bench'), (0, 46))
    save(img, 'office/lockers_bench')


def exam_corner():
    """칸막이와 진찰대, 의료 폐기물통(64×32). 의무실 오른쪽 아래 구석의 진찰 자리."""
    img = canvas(64, 32)
    img.alpha_composite(load('Modern_Hospital/props/ward/folding_screen_blue'), (0, 0))
    img.alpha_composite(load('Modern_Hospital/props/exam/exam_table'), (28, 0))
    img.alpha_composite(load('Modern_Hospital/props/medical/sharps_bin'), (48, 16))
    save(img, 'medical/exam_corner')


def card_terminal():
    """출입카드 기록 단말(64×32): 카드 꽂이가 달린 출입 기록기와 기록을 보는 단말 콘솔. 조사 지점 '출입카드 기록 단말'."""
    img = canvas(64, 32)
    img.alpha_composite(load('Factory_&_Warehouse/props/office/time_clock'), (0, 0))
    img.alpha_composite(load('Factory_&_Warehouse/props/office/control_desk'), (16, 0))
    save(img, 'office/card_terminal')


# ------------------------------------------------------------------ 보는 쪽 바로잡기
# 팩에는 앞모습(아래를 보는 것)만 있는 소품이 있다. 놓은 자리에서 쓰는 사람이 보는 쪽이 맞도록,
# 같은 그림의 색으로 뒷면을 그려 넣는다. 직원이 뒤에 서는 책상의 모니터, 방 아래쪽 벽 앞에서 방 안(위)을 보는 의자·장비.

OUTLINE = (58, 58, 80, 255)
CASING = (91, 96, 117, 255)  # 팩의 모니터 받침 색
CASING_LIGHT = (112, 118, 140, 255)
CASING_DARK = (72, 76, 96, 255)


def monitor_back(img, x0, y0, x1, y1):
    """모니터 화면 칸((x0, y0)~(x1, y1), 테두리 안쪽)을 뒷면 덮개로: 회색 판, 밝은 윗가장자리, 가운데 받침 자리."""
    d = ImageDraw.Draw(img)
    d.rectangle((x0, y0, x1, y1), fill=CASING)
    d.rectangle((x0, y0, x1, y0), fill=CASING_LIGHT)
    cx = (x0 + x1) // 2
    d.rectangle((cx - 1, y0 + 2, cx + 1, y0 + 3), fill=CASING_DARK)


def guest_desk_back():
    """로비 안내 데스크(64×32). 객실 매니저가 데스크 뒤에 서므로 모니터는 직원 쪽을 보고, 손님(아래) 쪽에서는 뒷면이 보인다."""
    img = load('Cruise_Ship/props/promenade/guest_desk')
    for x in (13, 41):
        monitor_back(img, x, 3, x + 7, 7)
    save(img, 'promenade/guest_desk_back')


def doctor_desk():
    """의무실 진료 책상(32×32). 선상 의사가 책상 뒤에 서므로 모니터 화면과 서랍은 의사 쪽에 있다.
    환자(아래) 쪽에서는 모니터 뒷면과 서랍 없는 책상 뒤판이 보인다."""
    img = load('Modern_Hospital/props/office/desk')
    monitor_back(img, 11, 4, 18, 8)
    px = img.load()
    drawer = (111, 82, 69)  # 서랍 칸막이와 손잡이
    panel = (168, 132, 108)  # 책상 앞판
    for y in range(20, 27):
        for x in range(img.width):
            if px[x, y][3] and px[x, y][:3] == drawer:
                px[x, y] = (*panel, 255)
    save(img, 'medical/doctor_desk')


def seats_back():
    """의무실 대기 의자 둘을 뒤에서 본 모습(32×32): 방 아래쪽 벽 앞에서 방 안(위)을 본다.
    팩의 위를 보는 소파와 같은 짜임으로, 위에 앉는 자리가 조금 보이고 그 아래가 등받이 뒷면. 다리와 받침은 그대로."""
    img = load('Modern_Hospital/props/front/seats_blue_2')
    d = ImageDraw.Draw(img)
    light = (134, 163, 199, 255)
    mid = (95, 128, 171, 255)
    dark = (76, 106, 147, 255)
    shade = (64, 90, 128, 255)
    for x0 in (1, 17):
        x1 = x0 + 13
        d.rectangle((x0, 6, x1, 20), fill=OUTLINE)
        d.rectangle((x0 + 1, 7, x1 - 1, 7), fill=light)  # 앉는 자리
        d.rectangle((x0 + 1, 8, x1 - 1, 8), fill=mid)
        d.rectangle((x0 + 1, 10, x1 - 1, 10), fill=mid)  # 등받이 윗가장자리
        d.rectangle((x0 + 1, 11, x1 - 1, 19), fill=dark)  # 등받이 뒷면
        d.rectangle((x0 + 1, 20, x1 - 1, 20), fill=shade)
    save(img, 'medical/seats_blue_2_back')


def coffee_table_square():
    """VIP 스위트 안락의자 사이 커피 테이블(16×16): 호두나무 상판에 쟁반과 꽃병. 팩의 원형 유리 탁자는 이 크기에서
    무엇인지 알아보기 어려워, 팩의 호두나무 커피 테이블 색으로 한 칸짜리를 그린다."""
    top, body, edge, leg = (143, 110, 92, 255), (118, 88, 76, 255), (74, 54, 52, 255), (94, 68, 62, 255)
    tray, shine = (212, 178, 102, 255), (246, 246, 249, 255)
    vase, petal, petal2 = (115, 176, 168, 255), (226, 173, 187, 255), (240, 205, 214, 255)
    shadow = (143, 142, 160, 255)
    img = canvas(16, 16)
    d = ImageDraw.Draw(img)
    d.rectangle((1, 4, 14, 10), fill=OUTLINE)
    d.rectangle((2, 5, 13, 5), fill=top)
    d.rectangle((2, 6, 13, 8), fill=body)
    d.rectangle((2, 9, 13, 9), fill=edge)
    d.rectangle((3, 6, 7, 7), fill=tray)
    d.point((4, 6), fill=shine)
    d.point((6, 7), fill=shine)
    d.rectangle((9, 1, 12, 7), fill=OUTLINE)  # 꽃병
    d.rectangle((10, 3, 11, 6), fill=vase)
    d.point((10, 2), fill=petal)
    d.point((11, 2), fill=petal2)
    for x in (2, 12):  # 다리와 그림자
        d.rectangle((x, 11, x + 1, 12), fill=OUTLINE)
        d.point((x + (1 if x == 2 else 0), 11), fill=leg)
        d.rectangle((x + 1, 13, x + 2, 14), fill=shadow)
    save(img, 'rooms/coffee_table_square')


def desk_with_chair():
    """필기 책상에 의자를 밀어 넣은 모습(32×48, 바닥 한 줄). 의자를 책상 앞 바닥에 따로 두면 길을 막아서,
    등받이가 책상 앞면에 겹치게 붙여 한 소품으로 만든다. 위 두 칸은 비워 바닥은 책상 한 줄만 차지한다."""
    img = canvas(32, 48)
    img.alpha_composite(load('Modern_Hotel/props/rooms/writing_desk_laptop'), (0, 32))
    img.alpha_composite(load('Modern_Hotel/props/lounge/office_chair_up'), (9, 37))
    save(img, 'rooms/desk_with_chair')


def bed_bench_wide():
    """킹 침대(3칸) 발치에 맞춘 3칸 벤치(48×16). 팩의 2칸 벤치 가운데를 한 칸 늘린다."""
    bench = load('Modern_Hotel/props/rooms/bed_bench_navy')
    img = canvas(48, 16)
    img.alpha_composite(bench.crop((0, 0, 16, 16)), (0, 0))
    img.alpha_composite(bench.crop((8, 0, 24, 16)), (16, 0))
    img.alpha_composite(bench.crop((16, 0, 32, 16)), (32, 0))
    save(img, 'rooms/bed_bench_wide')


def key_station():
    """보안실 열쇠 보관함(48×32): 문을 연 철제 함 안 고리마다 금색 열쇠와 색 꼬리표, 옆에 대여 장부를 펼친 작은 탁자와 펜.
    팩의 열쇠함은 회색 판에 점만 찍힌 것처럼 보여 열쇠로 읽히지 않았다. 출입카드 단말 옆 위쪽 벽 앞에 둔다."""
    body=(176,184,200,255); body_dk=(140,148,166,255); body_hi=(206,212,224,255)
    inside=(70,76,96,255); hook=(150,156,172,255)
    gold=(232,196,110,255); gold_dk=(176,138,68,255)
    tags=[(214,92,80,255),(98,150,214,255),(112,184,120,255),(232,196,110,255)]
    wood=(150,112,82,255); wood_dk=(112,82,62,255); wood_hi=(184,146,108,255)
    paper=(244,242,234,255); line=(170,170,186,255); shadow=(143,142,160,255)
    img=canvas(48,32); d=ImageDraw.Draw(img)
    # 보관함 몸통(앞면이 열린 함): 바깥 테, 안쪽 어두운 판
    x0,y0,x1,y1=2,1,25,27
    d.rectangle((x0,y0,x1,y1),fill=OUTLINE)
    d.rectangle((x0+1,y0+1,x1-1,y0+2),fill=body_hi)          # 윗면
    d.rectangle((x0+1,y0+3,x1-1,y1-1),fill=body)
    d.rectangle((x0+3,y0+5,x1-3,y1-3),fill=OUTLINE)
    d.rectangle((x0+4,y0+6,x1-4,y1-4),fill=inside)            # 안쪽 판
    # 고리 줄 셋, 줄마다 열쇠 넷: 금색 머리(고리) + 몸통 + 아래 색 꼬리표
    rows=[y0+7, y0+13, y0+19]
    for r,yy in enumerate(rows):
        d.line((x0+5,yy,x1-5,yy),fill=hook)
        for k in range(4):
            kx=x0+6+k*4
            d.point((kx,yy+1),fill=gold); d.point((kx+1,yy+1),fill=gold)
            d.point((kx,yy+2),fill=gold_dk); d.point((kx+1,yy+2),fill=gold)
            d.point((kx,yy+3),fill=gold)                         # 열쇠 몸통
            d.point((kx+1,yy+4),fill=tags[(k+r)%4])               # 꼬리표
            d.point((kx,yy+4),fill=tags[(k+r)%4])
    # 오른쪽으로 연 문(얇은 판)
    d.rectangle((x1,y0+2,x1+3,y1-1),fill=OUTLINE)
    d.rectangle((x1+1,y0+3,x1+2,y1-2),fill=body_dk)
    d.point((x1+2,y0+13),fill=gold)                            # 손잡이
    d.rectangle((x0+1,y1,x1-1,y1),fill=shadow)
    # 대여 장부 거치대: 작은 나무 탁자 위에 펼친 장부와 펜
    tx0,ty0,tx1,ty1=31,14,46,27
    d.rectangle((tx0,ty0,tx1,ty1-4),fill=OUTLINE)
    d.rectangle((tx0+1,ty0+1,tx1-1,ty0+1),fill=wood_hi)
    d.rectangle((tx0+1,ty0+2,tx1-1,ty1-5),fill=wood)
    d.rectangle((tx0+1,ty1-5,tx1-1,ty1-5),fill=wood_dk)
    for lx in (tx0+1,tx1-2):                                   # 다리
        d.rectangle((lx,ty1-4,lx+1,ty1),fill=OUTLINE)
        d.point((lx+(1 if lx==tx0+1 else 0),ty1-4),fill=wood_dk)
    d.rectangle((tx0+2,ty0-3,tx1-2,ty0+2),fill=OUTLINE)       # 펼친 장부
    d.rectangle((tx0+3,ty0-2,tx0+6,ty0+1),fill=paper)
    d.rectangle((tx0+8,ty0-2,tx1-3,ty0+1),fill=paper)
    d.point((tx0+7,ty0-2),fill=line)
    for ly in (ty0-1,ty0+1):
        d.line((tx0+3,ly,tx0+6,ly),fill=line); d.line((tx0+8,ly,tx1-3,ly),fill=line)
    d.line((tx1-4,ty0-4,tx1-1,ty0-1),fill=(98,150,214,255))   # 펜
    d.rectangle((tx0+1,ty1+1,tx1,ty1+1),fill=shadow)
    save(img, 'office/key_station')


def lifeboat():
    """구명정(48×32): 팩 그림에서 선체 아래로 삐져나온 번호 4를 지우고, 선체를 뱃머리·고물이 둥글게 좁아지는 모양으로,
    아랫부분은 짙은 칠. 흰 덮개(둥근 창)와 매다는 기둥(데빗)은 그대로."""
    img=load('Cruise_Ship/props/deck/lifeboat')
    d=ImageDraw.Draw(img)
    orange=(224,102,28,255); orange_hi=(244,138,58,255); bottom=(34,52,94,255); clear=(0,0,0,0)
    # 선체 영역(아래 줄 18~23, 8~39열)을 지우고 다시 그린다
    d.rectangle((8,18,39,23),fill=clear)
    d.rectangle((8,18,39,18),fill=OUTLINE)       # 자리
    d.rectangle((8,18,8,19),fill=OUTLINE); d.rectangle((39,18,39,19),fill=OUTLINE)
    d.rectangle((9,18,38,19),fill=orange)
    d.rectangle((10,18,14,18),fill=orange_hi)
    d.rectangle((9,20,38,20),fill=OUTLINE)       # 둥근 바닥 시작
    d.rectangle((11,20,36,20),fill=bottom)
    d.point((9,20),fill=OUTLINE); d.point((10,20),fill=OUTLINE); d.point((37,20),fill=OUTLINE); d.point((38,20),fill=OUTLINE)
    d.rectangle((12,21,35,21),fill=OUTLINE)
    d.rectangle((14,21,33,21),fill=bottom)
    d.rectangle((15,22,32,22),fill=OUTLINE)
    # 원래 18행의 옆 데빗 기둥(4~7, 40~43열)은 그대로 둔다
    save(img, 'deck/lifeboat')


RACK_INNER = (30, 32, 36, 255)
RACK_PLATE = (42, 44, 50, 255)
RACK_PORT = (65, 73, 98, 255)
RACK_LED = (124, 198, 138, 255)
CABLES = ((80, 135, 228, 255), (239, 210, 122, 255))  # 팩의 랙 앞면에 쓰인 파랑·노랑


def rack_back(img, x0, x1):
    """서버 랙 한 대(x0~x1은 테두리 안쪽 열)를 뒷면으로: 장비 뒷판 줄(전원부와 포트), 오른쪽으로 모은 케이블 다발."""
    d = ImageDraw.Draw(img)
    d.rectangle((x0, 3, x1, 29), fill=RACK_INNER)
    for n, y in enumerate(range(4, 27, 3)):
        d.rectangle((x0 + 1, y, x1 - 4, y + 1), fill=RACK_PLATE)
        d.rectangle((x0 + 2, y, x0 + 3, y + 1), fill=RACK_PORT)  # 전원부 팬
        d.point((x0 + 6 + (n % 2) * 2, y), fill=RACK_PORT)  # 포트
        if n % 3 == 0:
            d.point((x0 + 5, y + 1), fill=RACK_LED)  # 전원 표시등
    for i, c in enumerate(CABLES):
        d.line((x1 - 2 + i, 3, x1 - 2 + i, 29), fill=c)


def server_racks_back():
    """통신실 왼쪽 아래 서버 랙 두 대(32×32)와 무정전 전원 장치(16×32)의 뒷면. 방 아래쪽 벽 앞에서 앞면이 방 안(위)을 본다."""
    racks = load('Office_Building/props/server/server_rack_pair')
    rack_back(racks, 2, 13)
    rack_back(racks, 17, 28)
    save(racks, 'server/server_rack_pair_back')

    ups = load('Office_Building/props/server/ups_unit')
    d = ImageDraw.Draw(ups)
    d.rectangle((2, 4, 13, 28), fill=RACK_PLATE)
    for y in (7, 12, 17):  # 콘센트 두 개씩
        for x in (3, 9):
            d.rectangle((x, y, x + 3, y + 3), fill=RACK_INNER)
            d.point((x + 1, y + 1), fill=RACK_PORT)
            d.point((x + 2, y + 1), fill=RACK_PORT)
    for y in range(22, 27, 2):  # 환기구
        d.line((4, y, 11, y), fill=RACK_INNER)
    d.line((12, 9, 12, 28), fill=CABLES[0])  # 전원선
    save(ups, 'server/ups_unit_back')


# ------------------------------------------------------------------ 시신(사건마다 그 조사 지점의 그림을 바꾼다)
# 게임 기준이 "잔혹 묘사 없는 추리"라서 피는 그리지 않는다.

# 1920년대 인물의 쓰러진 동작에 그려진 피 웅덩이 색
BLOOD = {(124, 20, 30), (172, 32, 40), (216, 60, 60)}


def victim_in_bed():
    """VIP 스위트 킹 침대에 누운 피해자(48×48, 1번 사건: 잠든 채 숨진 회장).
    병원 침대 소품의 누운 환자에서 머리만 떼어 가운데 베개에 얹고(눈을 감고 있다), 머리는 희끗하게 바꾼다.
    턱까지 이불을 덮은 자락을 그어 이불 아래 누워 있는 것으로 보이게 한다."""
    bed = load('Modern_Hotel/props/rooms/bed_king_navy')
    patient = load('Modern_Hospital/props/ward/bed_blue_patient')
    gray_hair = {(118, 96, 106): (150, 150, 158), (142, 120, 132): (186, 186, 192)}
    keep = {(118, 96, 106), (142, 120, 132), (240, 196, 164), (201, 143, 116), (58, 58, 80)}
    head = canvas(32, 32)
    for y in range(4, 15):
        for x in range(32):
            r, g, b, a = patient.getpixel((x, y))
            if a and (r, g, b) in keep:
                head.putpixel((x, y), (*gray_hair.get((r, g, b), (r, g, b)), 255))
    head = head.crop(head.getbbox())

    img = bed.copy()
    d = ImageDraw.Draw(img)
    img.alpha_composite(head, (24 - head.width // 2, 18 - head.height))
    d.line((14, 18, 33, 18), fill=(201, 205, 215, 255))  # 턱까지 덮은 이불 자락
    save(img, 'rooms/bed_king_navy_victim')


def ladder_with_victim():
    """기관실 철제 계단과 그 아래 쓰러진 피해자(48×32, 2번 사건: 계단 아래에서 발견된 감정사).
    정장 차림 인물(mob_boss)의 쓰러진 동작에서 피를 지우고, 계단 오른쪽 바닥에 눕힌다."""
    ladder = load('Cruise_Ship/props/bridge/steel_ladder')  # 16×32
    body = load('Roaring_Twenties/animations/cast/mob_boss/dead_left')  # 48×48 한 장
    px = body.load()
    for y in range(body.height):
        for x in range(body.width):
            if px[x, y][3] and px[x, y][:3] in BLOOD:
                px[x, y] = (0, 0, 0, 0)
    body = body.crop(body.getbbox())
    img = canvas(48, 32)
    img.alpha_composite(ladder, (0, 0))
    img.alpha_composite(body, (17 + (31 - body.width) // 2, 31 - body.height))
    save(img, 'bridge/steel_ladder_victim')


if __name__ == '__main__':
    bench_with_ashtray()
    umbrella_table()
    banquet_table()
    console_safe()
    trolley_suitcase()
    bar_counter()
    round_table_chairs()
    piano_bench()
    lounge_set()
    meeting_whiteboard()
    meeting_table()
    lockers_bench()
    exam_corner()
    card_terminal()
    guest_desk_back()
    doctor_desk()
    seats_back()
    coffee_table_square()
    key_station()
    lifeboat()
    desk_with_chair()
    bed_bench_wide()
    server_racks_back()
    victim_in_bed()
    ladder_with_victim()
