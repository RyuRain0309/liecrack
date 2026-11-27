/**
 * 맵의 생김새: 방마다 바닥·벽 테마와 가구 배치, 인물의 스프라이트와 서 있는 자리.
 * 키는 사건/맵 데이터의 roomId, pointId, npcId. 새 맵이나 사건을 만들면 여기에 항목을 더한다(없으면 자동 배치).
 * 에셋 키는 저장소 루트 assets/ 아래 경로(확장자 없이). 쓰는 파일은 assets.ts 목록에도 있어야 한다
 * (scripts/gen-assets.py가 이 파일의 키를 모아 assets.ts를 만든다).
 *
 * 좌표는 방 바닥의 왼쪽 위 칸이 (0, 0)이다. 벽 정면은 y = -2, -1.
 * 가구의 (x, y)는 그림의 왼쪽 위. 칸 단위로 차지하는 곳(바라보기·배치 판단)은 그림이 덮는 바닥 줄 전부(벽 정면에 걸친 줄과
 * 위쪽의 투명한 줄은 뺀다). 걸을 때 부딪히는 곳은 그림에서 바닥에 닿은 부분이라 가까이 붙을 수 있고(파라솔 천·잎처럼
 * 공중에 뜬 부분은 막지 않는다), 위쪽 몇 픽셀만 뒤에 설 수 있어 발끝만 살짝 가려진다(build.ts solidShapeOf).
 * 개발 서버에서 ?overview&hitbox로 확인한다. 직원이 뒤에 서는 카운터만 staff로 맨 위 한 줄을 직원 자리로 두고, 그 줄은 걸어 들어갈 수 있다.
 * 벽에 기대 세우려면 y = 1 - 높이(바닥 첫 줄에 발이 닿는다).
 *
 * 보는 쪽: 쓰는 사람이 보는 쪽이 맞게 둔다. 위쪽 벽에 붙인 것은 앞모습(아래를 본다), 아래쪽 벽 앞의 의자·장비는
 * 뒷모습(방 안을 본다), 직원이 뒤에 서는 책상은 모니터 뒷면이 손님 쪽,
 * 탁자 옆 의자는 탁자를 본다. 팩에 그 방향 그림이 없으면 scripts/compose-assets.py가 같은 색으로 그린다.
 */

/** Cruise_Ship 벽 시트(높이 2타일). 열 번호는 시트 안의 타일 열. */
export interface WallSheet {
  key: string
  plain: number[]
  picture: number
  buoy: number
}

function cruiseWall(theme: string, cols: 10 | 12 | 13): WallSheet {
  const key = `Cruise_Ship/tiles/tiles_walls_${theme}`
  if (cols === 13) return { key, plain: [0, 1, 2, 3], picture: 6, buoy: 7 }
  if (cols === 12) return { key, plain: [0, 1, 2], picture: 5, buoy: 6 }
  return { key, plain: [0, 1, 2], picture: 3, buoy: 4 }
}

export const WALLS = {
  atrium: cruiseWall('atrium', 13),
  dining_room: cruiseWall('dining_room', 10),
  deck_rail: cruiseWall('deck_rail', 13),
  stateroom: cruiseWall('stateroom', 13),
  galley: cruiseWall('galley', 10),
  terminal: cruiseWall('terminal', 10),
  bridge: cruiseWall('bridge', 13),
  engine_room: cruiseWall('engine_room', 12),
} satisfies Record<string, WallSheet>

export const FLOOR_SHEET = 'Cruise_Ship/tiles/tiles_floors'

/** 가구 하나. point가 있으면 그 조사 지점이다. */
export interface Place {
  sprite: string
  x: number
  y: number
  point?: string
  /** 벽에 붙은 것: 벽 정면 칸을 차지하고 바로 아래 바닥에서 조사한다. sprite가 비면 벽 그림 그대로 둔다. */
  wall?: { w: number }
  /** 바닥 시트의 러그(3×3, [열, 행]). 밟고 지나갈 수 있다. */
  rug?: [number, number]
  /** 바닥을 차지하지 않는 것(벽에 건 그림 등). 길 위의 물건을 통과하게 하면 어색하므로 바닥 물건에는 쓰지 않는다 */
  pass?: boolean
  /** 직원이 뒤에 서는 카운터: 그림 맨 위 한 줄은 직원 자리(PERSON_SPOT)로 비우고, 걸어 들어갈 수도 있다(가려지면 반투명) */
  staff?: boolean
}

export interface RoomLook {
  /** 바닥 시트의 [열, 행]. 오른쪽 세 칸은 같은 바닥의 변형이다. */
  floor: [number, number]
  wall: WallSheet
  /** 벽 장식(액자·구명환)을 둘지 */
  wallDecor: boolean
  layout: Place[]
}

const C = 'Cruise_Ship/props'
const HOSP = 'Modern_Hospital/props'
const OFFICE = 'Office_Building/props'
const HOTEL = 'Modern_Hotel/props'
const CASINO = 'Modern_Casino/props'
const FACTORY = 'Factory_&_Warehouse/props'
/** scripts/compose-assets.py가 구매 에셋을 합쳐 만든 소품 */
const CUSTOM = 'Custom/props'

export const ROOM_LOOK: Record<string, RoomLook> = {
  // 35×5. 위쪽 벽이 바다가 보이는 난간이다. 왼쪽부터 일광욕 의자, 가로등 사이 흡연 벤치, 파라솔 탁자 둘, 구명정 둘.
  deck: {
    floor: [0, 0],
    wall: WALLS.deck_rail,
    wallDecor: false,
    layout: [
      { sprite: `${C}/deck/ship_flag`, x: 0, y: -1 },
      { sprite: `${C}/deck/steamer_chair`, x: 2, y: -1 },
      { sprite: `${C}/deck/steamer_chair`, x: 3, y: -1 },
      { sprite: `${C}/deck/steamer_chair`, x: 4, y: -1 },
      { sprite: `${C}/deck/side_table`, x: 5, y: 0 },
      { sprite: `${C}/deck/deck_planter`, x: 0, y: 2 },
      { sprite: `${C}/deck/deck_lantern`, x: 8, y: -1 },
      { sprite: '', x: 10, y: -2, point: 'deck_railing', wall: { w: 2 } },
      { sprite: `${CUSTOM}/deck/bench_ashtray`, x: 12, y: 0, point: 'deck_bench' },
      { sprite: `${C}/deck/deck_lantern`, x: 16, y: -1 },
      { sprite: `${CUSTOM}/deck/umbrella_table`, x: 17, y: 0 },
      { sprite: `${C}/deck/deck_lantern`, x: 24, y: -1 },
      { sprite: `${CUSTOM}/deck/umbrella_table`, x: 25, y: 0 },
      { sprite: `${C}/deck/lifebuoy_post`, x: 27, y: -1 },
      // 팩의 구명정은 선체 아래로 번호 4가 삐져나와 compose-assets.py가 지우고 선체를 배 모양으로 다듬었다
      { sprite: `${CUSTOM}/deck/lifeboat`, x: 28, y: -1, point: 'deck_lifeboat_station' },
      { sprite: `${CUSTOM}/deck/lifeboat`, x: 31, y: -1 },
    ],
  },
  // 10×5. 벽 쪽에 통신 장비, 왼쪽 아래 서버 랙과 무정전 전원 장치. 갑판에서 들어오는 길(1~2줄)은 비워 둔다.
  radio_room: {
    floor: [12, 2],
    wall: WALLS.bridge,
    wallDecor: false,
    layout: [
      { sprite: `${C}/bridge/radio_desk`, x: 1, y: -1, point: 'radio_satellite_log' },
      { sprite: `${OFFICE}/server/comms_cabinet`, x: 3, y: -1, point: 'radio_internal_switchboard' },
      { sprite: `${OFFICE}/office/workstation`, x: 6, y: -1, point: 'radio_wifi_console' },
      { sprite: `${C}/bridge/radar_console`, x: 8, y: -1 },
      // 아래쪽 벽 앞의 랙과 UPS는 앞면이 방 안(위)을 본다(뒷면이 보인다)
      { sprite: `${CUSTOM}/server/server_rack_pair_back`, x: 0, y: 3 },
      { sprite: `${CUSTOM}/server/ups_unit_back`, x: 2, y: 3 },
      { sprite: `${OFFICE}/server/server_rack`, x: 9, y: 2 },
    ],
  },
  // 11×9. 왼쪽 위 피아노, 오른쪽 위 바(바텐더는 카운터 뒤), 아래쪽 연회 테이블과 원형 테이블.
  restaurant: {
    floor: [4, 1],
    wall: WALLS.dining_room,
    wallDecor: true,
    layout: [
      { sprite: `${CUSTOM}/dining/piano_bench`, x: 0, y: -2 },
      { sprite: `${HOTEL}/lounge/back_bar`, x: 7, y: -1 },
      { sprite: `${CUSTOM}/dining/bar_counter`, x: 7, y: 1, point: 'restaurant_bar', staff: true },
      { sprite: `${C}/dining/wine_fridge`, x: 10, y: -1 },
      { sprite: `${CUSTOM}/dining/banquet_table`, x: 1, y: 4, point: 'restaurant_vip_table' },
      { sprite: `${CUSTOM}/dining/round_table_chairs`, x: 6, y: 6 },
      { sprite: `${HOTEL}/lobby/plant_palm`, x: 10, y: 6 },
    ],
  },
  // 19×9. 위쪽에 안내 데스크(객실 매니저는 데스크 뒤)와 전화 부스, 왼쪽 휴게 공간, 오른쪽 분수.
  lobby: {
    floor: [4, 2],
    wall: WALLS.atrium,
    wallDecor: true,
    layout: [
      { sprite: `${C}/promenade/indoor_palm`, x: 0, y: -2 },
      { sprite: `${HOTEL}/lobby/grand_clock`, x: 3, y: -1 },
      { sprite: `${C}/promenade/indoor_palm`, x: 5, y: -2 },
      { sprite: `${CUSTOM}/promenade/lounge_set`, x: 1, y: 3 },
      // 객실 매니저가 데스크 뒤에 서므로 모니터는 직원 쪽을 본다(손님 쪽에서는 뒷면)
      { sprite: `${CUSTOM}/promenade/guest_desk_back`, x: 12, y: 0, point: 'lobby_front_desk', staff: true },
      { sprite: `${C}/promenade/brochure_stand`, x: 16, y: -1 },
      { sprite: 'Roaring_Twenties/props/street/phone_booth', x: 17, y: -2, point: 'lobby_phone_booth' },
      { sprite: `${HOTEL}/lobby/luggage_cart`, x: 16, y: 1 },
      { sprite: `${C}/promenade/atrium_fountain`, x: 13, y: 4 },
      { sprite: `${HOTEL}/lobby/plant_monstera`, x: 18, y: 6 },
    ],
  },
  // 14×17. 위·아래 통로를 잇는 가운데 길(5~9열)은 막지 않는다.
  // 왼쪽 위: 출입카드 기록 단말과 열쇠 보관함 / 왼쪽: 화이트보드와 한 칸 띄운 세로 회의 탁자(양옆 의자)
  // 오른쪽 위: CCTV 벽 화면에 붙인 관제 책상과 요원 의자 / 오른쪽: 관제석 두 줄(책상·의자 넷)과 그 아래 사물함 구역.
  // 강도진은 방 가운데.
  security_office: {
    floor: [8, 3],
    wall: WALLS.terminal,
    wallDecor: false,
    layout: [
      { sprite: `${CUSTOM}/office/card_terminal`, x: 0, y: 0, point: 'security_card_log' },
      // 출입카드 단말에서 한 칸 띄운 열쇠 보관함(벽 정면에 겹치지 않게 바닥에 세운다)
      { sprite: `${CASINO}/security/key_cabinet`, x: 5, y: 0, point: 'security_key_box' },
      // CCTV 벽 화면 앞에 붙인 관제 책상(조사 지점 'CCTV 모니터'), 그 앞에 요원 의자
      { sprite: `${CASINO}/security/cctv_wall`, x: 10, y: -2, pass: true },
      { sprite: `${CASINO}/security/surveillance_desk`, x: 11, y: -1, point: 'security_cctv_monitor' },
      { sprite: `${HOTEL}/lounge/office_chair_up`, x: 12, y: 1 },
      // 화이트보드와 탁자 사이를 한 칸 띄운다(화이트보드 앞에 설 수 있다)
      { sprite: `${CUSTOM}/office/meeting_whiteboard`, x: 1, y: 6 },
      { sprite: `${CUSTOM}/office/meeting_table`, x: 1, y: 9 },
      // 오른쪽: 관제석 두 줄(모니터 두 대 책상과 의자 넷), 그 아래 사물함 구역
      { sprite: `${CUSTOM}/office/monitor_bank`, x: 10, y: 3 },
      { sprite: `${CUSTOM}/office/monitor_bank`, x: 10, y: 7 },
      { sprite: `${CUSTOM}/office/lockers_bench`, x: 10, y: 11 },
      { sprite: `${CUSTOM}/office/lockers_bench`, x: 12, y: 11 },
    ],
  },
  // 15×5. 위쪽 벽: 약장·유리장·백신 냉장고, 진료 책상(선상 의사는 책상 뒤, 왼쪽으로 들어갈 수 있다), 벽에 건 엑스레이 판독기,
  // 링거대·협탁과 머리를 벽에 댄 병상, 입구 오른쪽 벽에 시력표 / 아래쪽: 왼쪽 대기 의자와 화분, 오른쪽 칸막이 친 진찰대와 산소통.
  // 가운데는 비워 로비 입구(위 오른쪽)와 기관실 통로(아래 가운데)를 잇는다.
  infirmary: {
    floor: [0, 3],
    wall: WALLS.galley,
    wallDecor: false,
    layout: [
      { sprite: `${HOSP}/pharmacy/medicine_shelf_wide`, x: 0, y: -1, point: 'infirmary_cabinet' },
      { sprite: `${HOSP}/pharmacy/glass_cabinet`, x: 2, y: -1 },
      { sprite: `${HOSP}/pharmacy/vaccine_fridge`, x: 3, y: -1 },
      // 의사가 책상 뒤에 서므로 모니터 화면과 서랍은 의사 쪽(환자 쪽에서는 뒷면)
      { sprite: `${CUSTOM}/medical/doctor_desk`, x: 5, y: 0, point: 'infirmary_logbook', staff: true },
      { sprite: `${HOSP}/exam/lightbox`, x: 7, y: -2, pass: true },
      { sprite: `${HOSP}/ward/iv_stand`, x: 7, y: -1 },
      { sprite: `${HOSP}/ward/bedside_table`, x: 8, y: -1 },
      // 병상은 머리를 위쪽 벽에 댄다
      { sprite: `${HOSP}/ward/bed_blue`, x: 9, y: 0 },
      { sprite: `${HOSP}/exam/eye_chart`, x: 14, y: -2, pass: true },
      // 아래쪽 벽 앞의 대기 의자는 방 안(위)을 본다(뒷모습)
      { sprite: `${CUSTOM}/medical/seats_blue_2_back`, x: 0, y: 3 },
      { sprite: `${HOSP}/decor/plant`, x: 2, y: 3 },
      { sprite: `${CUSTOM}/medical/exam_corner`, x: 10, y: 3 },
      // 산소통은 진찰대 옆 구석(책상 왼쪽을 비워 의사 자리로 들어갈 수 있게)
      { sprite: `${HOSP}/medical/oxygen_tank`, x: 14, y: 3 },
    ],
  },
  // 15×5. 왼쪽은 침실(킹 침대·협탁·스탠드, 침대 발치 벤치, 왼쪽 아래 구석에 세워 둔 여행 가방), 가운데는 로비에서 들어오는 통로,
  // 오른쪽은 거실(벽 쪽 의자를 밀어 넣은 필기 책상, 그 옆 낮은 수납장 위 금고, 옷장 / 러그 위 커피 테이블을 사이에 두고
  // 마주 보는 안락의자 둘). 입구에서 책상·금고로 곧장 가도록 바닥 둘째 줄(y = 1)은 비워 둔다.
  vip_suite: {
    floor: [0, 1],
    wall: WALLS.stateroom,
    wallDecor: false,
    layout: [
      // 벽에 건 그림(벽 장식을 자동으로 두면 금고 뒤에 걸려 가린다)
      { sprite: `${HOTEL}/rooms/painting_sea`, x: 1, y: -2, pass: true },
      { sprite: `${HOTEL}/rooms/painting_city`, x: 9, y: -2, pass: true },
      { sprite: `${HOTEL}/rooms/nightstand`, x: 0, y: 0 },
      { sprite: `${HOTEL}/rooms/bed_king_navy`, x: 1, y: -1, point: 'vip_suite_bed' },
      { sprite: `${HOTEL}/rooms/floor_lamp`, x: 4, y: -1 },
      { sprite: `${CUSTOM}/rooms/bed_bench_wide`, x: 1, y: 2 },
      { sprite: `${CUSTOM}/cabin/suitcase_trolley`, x: 0, y: 3 },
      // 의자는 책상 밑에 밀어 넣은 한 소품(바닥은 책상 한 줄만): 따로 두면 입구에서 오른쪽으로 가는 길을 막는다
      { sprite: `${CUSTOM}/rooms/desk_with_chair`, x: 9, y: -2, point: 'vip_suite_desk' },
      { sprite: `${CUSTOM}/cabin/console_safe`, x: 11, y: -1, point: 'vip_suite_safe' },
      { sprite: `${HOTEL}/rooms/wardrobe`, x: 13, y: -1 },
      { sprite: '', rug: [3, 5], x: 11, y: 2 },
      { sprite: `${HOTEL}/lobby/armchair_mustard_right`, x: 11, y: 3 },
      { sprite: `${CUSTOM}/rooms/coffee_table_square`, x: 12, y: 3 },
      { sprite: `${HOTEL}/lobby/armchair_mustard_left`, x: 13, y: 3 },
    ],
  },
  // 46×4. 기계는 모두 위쪽 벽을 따라 둔다: 왼쪽 끝 계단, 기관 두 대와 증기 밸브, 배전반, 공구함과 작업대, 제어반,
  // 오른쪽 끝 연료 보관(기름통·연료 탱크). 바닥은 비워 통로로 둔다.
  engine_room: {
    floor: [0, 2],
    wall: WALLS.engine_room,
    wallDecor: false,
    layout: [
      { sprite: `${C}/bridge/steel_ladder`, x: 1, y: -1, point: 'engine_stairs' },
      // 기관 두 대와 사이 증기 밸브는 다른 기계처럼 위쪽 벽에 붙인다(바닥 가운데를 막지 않게)
      { sprite: `${C}/bridge/ship_engine`, x: 10, y: -1 },
      { sprite: `${C}/bridge/steam_valve`, x: 13, y: -1 },
      { sprite: `${C}/bridge/ship_engine`, x: 14, y: -1 },
      { sprite: `${FACTORY}/heavy/fuse_box`, x: 19, y: -1, point: 'engine_fuse_panel' },
      { sprite: `${FACTORY}/heavy/electrical_cabinet`, x: 20, y: -2 },
      { sprite: `${FACTORY}/staff/lockers`, x: 24, y: -2, point: 'engine_tool_locker' },
      { sprite: `${C}/bridge/workbench`, x: 26, y: -1 },
      { sprite: `${C}/bridge/toolbox`, x: 29, y: 0 },
      { sprite: `${C}/bridge/control_panel`, x: 31, y: -1 },
      // 오른쪽 끝 연료 보관: 기름통과 연료 탱크를 벽에 붙여 둔다(바닥은 비워 둔다)
      { sprite: `${C}/bridge/oil_drums`, x: 42, y: -1 },
      { sprite: `${C}/bridge/fuel_tank`, x: 44, y: -1 },
    ],
  },
}

export const DEFAULT_ROOM: RoomLook = { floor: [12, 2], wall: WALLS.atrium, wallDecor: false, layout: [] }

/** 배치에 없는 조사 지점(새 맵 등)에 쓰는 기본 소품 */
export const DEFAULT_POINT_SPRITE = `${C}/promenade/info_screen`

const cast = (pack: string, name: string) => `${pack}/animations/cast/${name}`

/** 인물 → 걷기 스프라이트 폴더(idle_down 등이 들어 있다). 데이터에 성별이 없으면 역할에 맞춰 골랐다. */
export const PERSON_SPRITE: Record<string, string> = {
  // 마지막 나이트캡
  jeong_taeo: cast('Office_Building', 'ceo'),
  yoon_seojin: cast('Office_Building', 'hr_manager'),
  han_jaemin: cast('Modern_Hotel', 'date_suit'),
  oh_minseok: cast('Cruise_Ship', 'bartender'),
  // 정전 2분
  ryu_jihwan: cast('Cruise_Ship', 'engineer'),
  seo_haneul: cast('Cruise_Ship', 'cruise_director'),
  ma_yujin: cast('Office_Building', 'designer'),
  gong_taesik: cast('Modern_Casino', 'pit_boss'),
  // 승무원(맵 공통)
  security_chief: cast('Cruise_Ship', 'security_officer'),
  ship_doctor: cast('Modern_Hospital', 'doctor'),
  purser: cast('Modern_Hotel', 'concierge'),
  radio_officer: cast('Cruise_Ship', 'first_officer'),
}

/**
 * 인물이 서 있는 자리(자기 방 바닥 좌표). 없으면 방 아래쪽에 자동으로 선다.
 * 카운터·책상 바로 위 칸에 세우면 손님은 카운터 앞에서 올려다보고 말을 건다(build.ts acrossCounter).
 * 그 카운터에는 staff를 붙여 맨 위 줄을 직원 자리로 비운다. 조사 지점이면 너머에 사람이 없는 칸을 남겨 그 앞에서 조사할 수 있게 한다.
 */
export const PERSON_SPOT: Record<string, [number, number]> = {
  jeong_taeo: [12, 2],
  yoon_seojin: [7, 6],
  han_jaemin: [5, 3],
  oh_minseok: [8, 1],
  ryu_jihwan: [23, 2],
  seo_haneul: [5, 3],
  ma_yujin: [7, 6],
  gong_taesik: [26, 3],
  // 보안실 가운데(화이트보드와 관제석 사이). 가운데 길은 넓어 양옆으로 지나간다
  security_chief: [7, 7],
  ship_doctor: [6, 0],
  purser: [13, 0],
  // 머리 위 표시가 레이더 콘솔에 겹치지 않게 한 줄 띄운다
  radio_officer: [8, 3],
}

/**
 * 범인 지목: 모두를 중앙 로비에 모은다(로비 바닥 칸, 바닥 왼쪽 위가 0,0).
 * 용의자는 가운데 줄에 서버가 준 차례대로 왼쪽부터 한 칸씩 띄워 서고, 승무원은 그 뒤 줄 사이사이에서 지켜본다
 * (객실 매니저는 늘 서는 안내 데스크 뒤). 탐정은 아래쪽 가운데에서 용의자들을 올려다보며 시작한다.
 */
export const GATHERING: {
  room: string
  suspects: [number, number][]
  crew: [number, number][]
  fixed: Record<string, [number, number]>
  detective: [number, number]
} = {
  room: 'lobby',
  suspects: [
    [6, 3],
    [8, 3],
    [10, 3],
    [12, 3],
  ],
  crew: [
    [7, 1],
    [9, 1],
    [11, 1],
    [5, 1],
  ],
  fixed: { purser: [13, 0] },
  detective: [9, 7],
}

/** 모인 사람마다 설 자리(방 바닥 칸). 자리가 모자라 빠진 사람은 방의 빈 칸에 선다(build.ts placePeople) */
export function gatheringSpots(people: { npcId: string; suspect: boolean }[]): Record<string, [number, number]> {
  const spots: Record<string, [number, number]> = {}
  const suspects = people.filter((p) => p.suspect)
  const crew = people.filter((p) => !p.suspect && !GATHERING.fixed[p.npcId])
  suspects.forEach((p, i) => {
    if (GATHERING.suspects[i]) spots[p.npcId] = GATHERING.suspects[i]
  })
  crew.forEach((p, i) => {
    if (GATHERING.crew[i]) spots[p.npcId] = GATHERING.crew[i]
  })
  for (const p of people) {
    const fixed = GATHERING.fixed[p.npcId]
    if (fixed) spots[p.npcId] = fixed
  }
  return spots
}

/**
 * 사건마다 시신이 있는 조사 지점의 그림(scripts/compose-assets.py가 만든 소품). 맵은 같아도 사건마다 시신 자리가 다르므로
 * 그 사건의 시신 자리(caseInfo.victimPointId)일 때만 원래 소품 대신 쓴다. 크기는 원래 소품과 같거나 바닥 칸에 맞춘다.
 * 게임 기준이 잔혹 묘사 없는 추리라서 피는 그리지 않는다.
 */
export const VICTIM_LOOK: Record<string, string> = {
  // 1번 사건: VIP 스위트 킹 침대에 잠든 채 숨진 회장(48×48, 침대와 같은 크기)
  vip_suite_bed: `${CUSTOM}/rooms/bed_king_navy_victim`,
  // 2번 사건: 기관실 철제 계단 아래 쓰러진 감정사(48×32, 계단 오른쪽 두 칸에 눕는다)
  engine_stairs: `${CUSTOM}/bridge/steel_ladder_victim`,
}

/**
 * 조사 지점의 그림 재료(단서 그림에 쓴다): 그 방의 생김새와 소품. 시신 자리면 시신 그림으로 바꾼다.
 * 배치에 없는 지점(새 맵 등)은 기본 방과 기본 소품.
 */
export function pointLook(pointId: string, victimPointId?: string): { room: RoomLook; place: Place } {
  for (const room of Object.values(ROOM_LOOK)) {
    const place = room.layout.find((p) => p.point === pointId)
    if (place) {
      const sprite = pointId === victimPointId && VICTIM_LOOK[pointId] ? VICTIM_LOOK[pointId] : place.sprite
      return { room, place: { ...place, sprite } }
    }
  }
  return { room: DEFAULT_ROOM, place: { sprite: DEFAULT_POINT_SPRITE, x: 0, y: 0 } }
}

export const DETECTIVE_SPRITE = cast('Roaring_Twenties', 'detective')
/** 범인을 지목할 때 손가락으로 가리키는 동작(12장을 한 번 넘기고 마지막 장에 멈춘다) */
export const DETECTIVE_POINT = { left: `${DETECTIVE_SPRITE}/point_left`, right: `${DETECTIVE_SPRITE}/point_right` }
export const DEFAULT_PERSON_SPRITE = cast('Cruise_Ship', 'first_officer')

/** 인물의 걷기 스프라이트(배정이 없으면 기본 승무원) */
export const personSprite = (npcId: string) => PERSON_SPRITE[npcId] ?? DEFAULT_PERSON_SPRITE

/** 맵 위 머리 표시와 이름표 글꼴: 맵 1픽셀 = 글꼴 1픽셀(Galmuri7은 8px 설계). index.css의 @font-face와 같은 이름. */
export const PIXEL_FONT = "8px 'Galmuri7', system-ui, sans-serif"

// ------------------------------------------------------------------ 소개 화면 "조사 방법" 그림

const RT_CAST = 'Roaring_Twenties/animations/cast'
const HOSP_CAST = 'Modern_Hospital/animations/cast'

/** 장면 속 인물: 16×32 프레임을 가로로 늘어놓은 동작 시트 하나 */
export interface SceneActor {
  anim: string
  /** 그림의 왼쪽 위(타일 단위, 소수 가능) */
  x: number
  y: number
  /** 한 프레임 길이(ms). 맵의 제자리 동작과 같은 260이 기본 */
  ms?: number
}

/**
 * 조사 방법 그림 한 장: 맵과 같은 타일로 그린 가로 8 × 세로 3타일(위 두 줄은 벽 정면, 아래 한 줄은 바닥).
 * 용의자로는 어느 사건에도 나오지 않는 인물(실크해트 신사 tycoon)을 써서 범인을 암시하지 않는다.
 */
export interface HowtoScene {
  wall: WallSheet
  floor: [number, number]
  /** 소품: 그림의 왼쪽 위(타일 단위). 벽에 기대면 y = 3 - 높이 */
  props: { sprite: string; x: number; y: number }[]
  actors: SceneActor[]
  /** 머리 위에 ?를 띄울 소품(props의 번호) */
  marker?: number
  /** 머리 위 표시를 이미 조사한 곳의 작은 점으로 */
  visited?: boolean
}

export const HOWTO_SCENES = {
  // 로비: ?가 뜬 괘종시계 앞에서 탐정이 살핀다
  investigate: {
    wall: WALLS.atrium,
    floor: [4, 2],
    // 오른쪽 아래 두 칸은 Space 키 자리로 비워 둔다
    props: [
      { sprite: `${C}/promenade/indoor_palm`, x: 0, y: 0 },
      { sprite: `${C}/promenade/brochure_stand`, x: 2, y: 1 },
      { sprite: `${HOTEL}/lobby/grand_clock`, x: 4, y: 1 },
    ],
    actors: [{ anim: `${RT_CAST}/detective/idle_left`, x: 5.25, y: 1 }],
    marker: 2,
  },
  // VIP 스위트: 이미 조사한(점이 뜬) 책상을 다시 살피자 새 단서가 나온다
  revisit: {
    wall: WALLS.stateroom,
    floor: [0, 1],
    props: [
      { sprite: `${HOTEL}/rooms/floor_lamp`, x: 0.5, y: 1 },
      { sprite: `${HOTEL}/rooms/writing_desk_laptop`, x: 2.5, y: 2 },
      { sprite: `${HOTEL}/rooms/wardrobe`, x: 6, y: 1 },
    ],
    actors: [{ anim: `${RT_CAST}/detective/idle_left`, x: 4.75, y: 1 }],
    marker: 1,
    visited: true,
  },
  // 로비: 처음 보는 사람에게 모자를 들어 인사하고, 그 사람이 자기를 소개한다
  talk: {
    wall: WALLS.atrium,
    floor: [4, 2],
    props: [
      { sprite: `${HOTEL}/lobby/plant_monstera`, x: 0, y: 1 },
      { sprite: `${C}/promenade/indoor_palm`, x: 6, y: 0 },
    ],
    actors: [
      { anim: `${RT_CAST}/detective/tip_hat`, x: 2.5, y: 1, ms: 150 },
      { anim: `${RT_CAST}/heiress/talk`, x: 3.75, y: 1, ms: 200 },
    ],
  },
  // 의무실: 선상 의사와 마주 보고 감정을 맡긴다
  analyze: {
    wall: WALLS.galley,
    floor: [0, 3],
    props: [
      { sprite: `${HOSP}/pharmacy/medicine_shelf_wide`, x: 0, y: 1 },
      { sprite: `${HOSP}/pharmacy/glass_cabinet`, x: 2, y: 1 },
      { sprite: `${HOSP}/pharmacy/vaccine_fridge`, x: 7, y: 1 },
    ],
    actors: [
      { anim: `${HOSP_CAST}/doctor/idle_right`, x: 3.5, y: 1 },
      { anim: `${RT_CAST}/detective/idle_left`, x: 4.75, y: 1 },
    ],
  },
  // 객실: 증언과 맞지 않는 증거를 들고 용의자를 가리킨다
  contradict: {
    wall: WALLS.stateroom,
    floor: [0, 1],
    props: [
      { sprite: `${HOTEL}/rooms/floor_lamp`, x: 0, y: 1 },
      { sprite: `${HOTEL}/rooms/nightstand`, x: 7, y: 2 },
    ],
    actors: [
      { anim: `${RT_CAST}/tycoon/idle_right`, x: 2.25, y: 1 },
      { anim: `${RT_CAST}/detective/point_left`, x: 3.75, y: 1, ms: 120 },
    ],
  },
  // 식당: 반론을 깨자 범인이 움찔한다
  accuse: {
    wall: WALLS.dining_room,
    floor: [4, 1],
    props: [
      { sprite: `${C}/dining/wine_fridge`, x: 0, y: 1 },
      { sprite: `${HOTEL}/lobby/plant_palm`, x: 7, y: 1 },
    ],
    actors: [
      { anim: `${RT_CAST}/detective/point_right`, x: 2.5, y: 1, ms: 120 },
      { anim: `${RT_CAST}/tycoon/hurt_left`, x: 4, y: 1, ms: 180 },
    ],
  },
} satisfies Record<string, HowtoScene>
