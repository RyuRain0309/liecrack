/**
 * 맵의 생김새: 방마다 바닥·벽 테마와 가구 배치, 인물의 스프라이트와 서 있는 자리.
 * 키는 사건/맵 데이터의 roomId, pointId, npcId. 새 맵이나 사건을 만들면 여기에 항목을 더한다(없으면 자동 배치).
 * 에셋 키는 저장소 루트 assets/ 아래 경로(확장자 없이). 쓰는 파일은 assets.ts 목록에도 있어야 한다
 * (scripts/gen-assets.py가 이 파일의 키를 모아 assets.ts를 만든다).
 *
 * 좌표는 방 바닥의 왼쪽 위 칸이 (0, 0)이다. 벽 정면은 y = -2, -1.
 * 가구의 (x, y)는 그림의 왼쪽 위. 밟을 수 없는 부분은 그림의 아래쪽 줄(높이 2 이상이면 맨 위 한 줄을 뺀 나머지).
 * 벽에 기대 세우려면 y = 1 - 높이(바닥 첫 줄에 발이 닿는다).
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
  /** 지나갈 수 있는 것(의자·스툴처럼 낮거나 파라솔처럼 머리 위에 있는 것) */
  pass?: boolean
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
  // 35×5. 위쪽 벽이 바다가 보이는 난간이다. 왼쪽부터 일광욕 의자, 가로등 사이 흡연 벤치, 파라솔 탁자 둘, 구명정 구역.
  deck: {
    floor: [0, 0],
    wall: WALLS.deck_rail,
    wallDecor: false,
    layout: [
      { sprite: `${C}/deck/ship_flag`, x: 0, y: -1 },
      { sprite: `${C}/deck/steamer_chair`, x: 2, y: -1, pass: true },
      { sprite: `${C}/deck/steamer_chair`, x: 3, y: -1, pass: true },
      { sprite: `${C}/deck/steamer_chair`, x: 4, y: -1, pass: true },
      { sprite: `${C}/deck/side_table`, x: 5, y: 0, pass: true },
      { sprite: `${C}/deck/deck_planter`, x: 0, y: 2 },
      { sprite: `${C}/deck/deck_lantern`, x: 8, y: -1 },
      { sprite: '', x: 10, y: -2, point: 'deck_railing', wall: { w: 2 } },
      { sprite: `${CUSTOM}/deck/bench_ashtray`, x: 12, y: 0, point: 'deck_bench' },
      { sprite: `${C}/deck/deck_lantern`, x: 16, y: -1 },
      { sprite: `${CUSTOM}/deck/umbrella_table`, x: 17, y: 0 },
      { sprite: `${C}/deck/deck_lantern`, x: 24, y: -1 },
      { sprite: `${CUSTOM}/deck/umbrella_table`, x: 25, y: 0 },
      { sprite: `${C}/deck/lifebuoy_post`, x: 27, y: -1 },
      { sprite: `${C}/deck/lifeboat`, x: 28, y: -1, point: 'deck_lifeboat_station' },
      { sprite: `${C}/deck/lifeboat`, x: 31, y: -1 },
      { sprite: `${C}/deck/lifejacket_box`, x: 29, y: 2 },
      { sprite: `${C}/deck/rope_pile`, x: 31, y: 2, pass: true },
    ],
  },
  // 10×5. 벽 쪽에 통신 장비(무선 책상과 Wi-Fi 콘솔 앞에는 의자), 왼쪽 아래 서버 랙과 무정전 전원 장치.
  radio_room: {
    floor: [12, 2],
    wall: WALLS.bridge,
    wallDecor: false,
    layout: [
      { sprite: `${C}/bridge/radio_desk`, x: 1, y: -1, point: 'radio_satellite_log' },
      { sprite: `${FACTORY}/office/office_chair_back`, x: 2, y: 1, pass: true },
      { sprite: `${OFFICE}/server/comms_cabinet`, x: 3, y: -1, point: 'radio_internal_switchboard' },
      { sprite: `${OFFICE}/office/workstation`, x: 6, y: -1, point: 'radio_wifi_console' },
      { sprite: `${FACTORY}/office/office_chair_back`, x: 6, y: 1, pass: true },
      { sprite: `${C}/bridge/radar_console`, x: 8, y: -1 },
      { sprite: `${OFFICE}/server/server_rack_pair`, x: 0, y: 3 },
      { sprite: `${OFFICE}/server/ups_unit`, x: 2, y: 3 },
      { sprite: `${OFFICE}/server/server_rack`, x: 9, y: 2 },
      { sprite: `${C}/bridge/extinguisher`, x: 8, y: 4, pass: true },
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
      { sprite: `${CUSTOM}/dining/bar_counter`, x: 7, y: 1, point: 'restaurant_bar' },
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
      { sprite: `${C}/promenade/guest_desk`, x: 12, y: 0, point: 'lobby_front_desk' },
      { sprite: `${C}/promenade/brochure_stand`, x: 16, y: -1 },
      { sprite: 'Roaring_Twenties/props/street/phone_booth', x: 17, y: -2, point: 'lobby_phone_booth' },
      { sprite: `${HOTEL}/lobby/luggage_cart`, x: 16, y: 1 },
      { sprite: `${C}/promenade/atrium_fountain`, x: 13, y: 4 },
      { sprite: `${HOTEL}/lobby/plant_monstera`, x: 18, y: 6 },
    ],
  },
  // 14×17. 위 통로(8~9열)와 아래 통로(6~7열)를 잇는 가운데 길(5~9열)은 비워 둔다.
  // 왼쪽: 입구 옆 출입카드 기록 단말, 화이트보드를 세운 회의 공간, 아래 서류 선반과 커피 머신·정수기.
  // 오른쪽: CCTV 벽과 관제 책상(강도진은 그 앞), 사무 책상, 벽에 기댄 열쇠 보관함, 소파와 사물함.
  security_office: {
    floor: [8, 3],
    wall: WALLS.terminal,
    wallDecor: false,
    layout: [
      { sprite: `${CUSTOM}/office/card_terminal`, x: 0, y: 0, point: 'security_card_log' },
      { sprite: `${CASINO}/security/cctv_wall`, x: 10, y: -2, point: 'security_cctv_monitor', wall: { w: 4 } },
      { sprite: `${CASINO}/security/surveillance_desk`, x: 11, y: 0 },
      { sprite: `${FACTORY}/office/office_chair_back`, x: 12, y: 2, pass: true },
      { sprite: `${CUSTOM}/office/meeting_board`, x: 1, y: 6 },
      { sprite: `${CUSTOM}/office/work_desk`, x: 10, y: 6 },
      { sprite: `${CASINO}/security/key_cabinet`, x: 13, y: 8, point: 'security_key_box' },
      { sprite: `${HOSP}/front/sofa_blue`, x: 10, y: 10 },
      { sprite: `${CUSTOM}/office/lockers_bench`, x: 10, y: 12 },
      { sprite: `${CUSTOM}/office/lockers_bench`, x: 12, y: 12 },
      { sprite: `${FACTORY}/office/binders_shelf`, x: 0, y: 13 },
      { sprite: `${FACTORY}/staff/coffee_machine`, x: 2, y: 14 },
      { sprite: `${OFFICE}/office/water_cooler`, x: 3, y: 14 },
    ],
  },
  // 15×5. 왼쪽 약품장, 진료 책상(선의는 책상 뒤), 칸막이 진찰대, 아래쪽 대기 의자와 병상.
  infirmary: {
    floor: [0, 3],
    wall: WALLS.galley,
    wallDecor: false,
    layout: [
      { sprite: `${HOSP}/pharmacy/medicine_shelf_wide`, x: 0, y: -1, point: 'infirmary_cabinet' },
      { sprite: `${HOSP}/pharmacy/glass_cabinet`, x: 2, y: -1 },
      { sprite: `${HOSP}/pharmacy/vaccine_fridge`, x: 3, y: -1 },
      { sprite: `${HOSP}/office/desk`, x: 5, y: 0, point: 'infirmary_logbook' },
      { sprite: `${CUSTOM}/medical/exam_corner`, x: 7, y: -1 },
      { sprite: `${HOSP}/front/seats_blue_2`, x: 0, y: 3 },
      { sprite: `${CUSTOM}/medical/ward_bed`, x: 9, y: 3 },
      { sprite: `${HOSP}/medical/oxygen_tank`, x: 14, y: 2 },
    ],
  },
  // 15×5. 왼쪽은 침실(킹 침대·협탁·스탠드), 가운데는 로비에서 들어오는 통로, 오른쪽은 거실
  // (벽 쪽 필기 책상과 의자, 낮은 수납장 위 금고, 옷장 / 앞쪽 러그 위 소파·커피 테이블·안락의자).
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
      { sprite: `${C}/cabin/suitcase_open`, x: 0, y: 3 },
      { sprite: '', rug: [3, 5], x: 10, y: 1 },
      { sprite: `${HOTEL}/rooms/writing_desk_laptop`, x: 9, y: 0, point: 'vip_suite_desk' },
      { sprite: `${HOTEL}/lounge/office_chair_up`, x: 9, y: 1, pass: true },
      { sprite: `${CUSTOM}/cabin/console_safe`, x: 11, y: -1, point: 'vip_suite_safe' },
      { sprite: `${HOTEL}/rooms/wardrobe`, x: 13, y: -1 },
      { sprite: `${HOTEL}/lobby/coffee_table_walnut`, x: 10, y: 2 },
      { sprite: `${HOTEL}/lobby/armchair_navy_left`, x: 13, y: 2, pass: true },
      { sprite: `${HOTEL}/lobby/sofa_navy_up`, x: 10, y: 3 },
    ],
  },
  // 46×4. 왼쪽 끝 계단, 배관으로 이은 기관 두 대, 배전반, 공구함과 작업대, 제어반, 터빈, 연료 탱크.
  engine_room: {
    floor: [0, 2],
    wall: WALLS.engine_room,
    wallDecor: false,
    layout: [
      { sprite: `${C}/bridge/steel_ladder`, x: 1, y: -1, point: 'engine_stairs' },
      { sprite: `${C}/bridge/extinguisher`, x: 9, y: 0, pass: true },
      { sprite: `${CUSTOM}/bridge/engine_bank`, x: 10, y: 0 },
      { sprite: `${FACTORY}/heavy/fuse_box`, x: 19, y: -1, point: 'engine_fuse_panel' },
      { sprite: `${FACTORY}/heavy/electrical_cabinet`, x: 20, y: -2 },
      { sprite: `${C}/bridge/prop_shaft`, x: 19, y: 3, pass: true },
      { sprite: `${FACTORY}/staff/lockers`, x: 24, y: -2, point: 'engine_tool_locker' },
      { sprite: `${C}/bridge/workbench`, x: 26, y: -1 },
      { sprite: `${C}/bridge/toolbox`, x: 29, y: 0, pass: true },
      { sprite: `${C}/bridge/control_panel`, x: 31, y: -1 },
      { sprite: `${C}/bridge/turbine`, x: 33, y: 1 },
      { sprite: `${C}/bridge/turbine`, x: 42, y: 1 },
      { sprite: `${C}/bridge/fuel_tank`, x: 44, y: -1 },
      { sprite: `${C}/bridge/oil_drums`, x: 44, y: 2 },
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

/** 인물이 서 있는 자리(자기 방 바닥 좌표). 없으면 방 아래쪽에 자동으로 선다. */
export const PERSON_SPOT: Record<string, [number, number]> = {
  jeong_taeo: [12, 2],
  yoon_seojin: [7, 6],
  han_jaemin: [5, 3],
  oh_minseok: [8, 1],
  ryu_jihwan: [23, 2],
  seo_haneul: [5, 3],
  ma_yujin: [7, 6],
  gong_taesik: [26, 3],
  // CCTV 관제석 앞 트인 자리(가운데 길을 막지 않게)
  security_chief: [10, 3],
  ship_doctor: [6, 0],
  purser: [13, 0],
  radio_officer: [8, 2],
}

export const DETECTIVE_SPRITE = cast('Roaring_Twenties', 'detective')
export const DEFAULT_PERSON_SPRITE = cast('Cruise_Ship', 'first_officer')
