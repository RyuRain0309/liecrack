/**
 * 맵의 생김새: 방마다 바닥·벽 테마와 장식, 조사 지점과 인물의 스프라이트.
 * 키는 사건/맵 데이터의 roomId, pointId, npcId. 새 맵이나 사건을 만들면 여기에 항목을 더한다(없으면 기본값).
 * 쓰는 파일은 assets.ts의 목록에도 있어야 한다.
 */

/** Cruise_Ship 벽 시트(높이 2타일). 열 번호는 시트 안의 타일 열. */
export interface WallSheet {
  key: string
  door: string
  plain: number[]
  picture: number
  buoy: number
}

function cruiseWall(theme: string, cols: 10 | 12 | 13): WallSheet {
  const key = `Cruise_Ship/tiles/tiles_walls_${theme}`
  const door = `Cruise_Ship/animations/objects/doors/door_${theme}_open`
  if (cols === 13) return { key, door, plain: [0, 1, 2, 3], picture: 6, buoy: 7 }
  if (cols === 12) return { key, door, plain: [0, 1, 2], picture: 5, buoy: 6 }
  return { key, door, plain: [0, 1, 2], picture: 3, buoy: 4 }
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

export interface RoomLook {
  /** 바닥 시트의 [열, 행]. 오른쪽 세 칸은 같은 바닥의 변형이다. */
  floor: [number, number]
  wall: WallSheet
  /** 장식 소품(에셋 키). 위쪽 벽을 따라 자리가 남으면 놓는다. */
  decor: string[]
}

const CRUISE = 'Cruise_Ship/props'

export const ROOM_LOOK: Record<string, RoomLook> = {
  lobby: {
    floor: [4, 2],
    wall: WALLS.atrium,
    decor: [`${CRUISE}/promenade/atrium_fountain`, `${CRUISE}/promenade/indoor_palm`, `${CRUISE}/promenade/atrium_sofa`],
  },
  restaurant: {
    floor: [4, 1],
    wall: WALLS.dining_room,
    decor: [`${CRUISE}/dining/grand_piano`, `${CRUISE}/dining/wine_rack`, `${CRUISE}/dining/dining_table`],
  },
  deck: {
    floor: [0, 0],
    wall: WALLS.deck_rail,
    decor: [
      `${CRUISE}/deck/steamer_chair`,
      `${CRUISE}/deck/deck_lantern`,
      `${CRUISE}/deck/lifebuoy_post`,
      `${CRUISE}/deck/deck_planter`,
      `${CRUISE}/deck/steamer_chair`,
    ],
  },
  vip_suite: {
    floor: [0, 1],
    wall: WALLS.stateroom,
    decor: [`${CRUISE}/cabin/wardrobe`, `${CRUISE}/cabin/minibar`, `${CRUISE}/cabin/armchair`],
  },
  infirmary: {
    floor: [0, 3],
    wall: WALLS.galley,
    decor: ['Modern_Hospital/props/medical/oxygen_tank', 'Modern_Hospital/props/medical/sharps_bin'],
  },
  security_office: {
    floor: [8, 3],
    wall: WALLS.terminal,
    decor: ['Modern_Casino/props/security/radio_chargers', 'Modern_Casino/props/security/shredder'],
  },
  radio_room: {
    floor: [12, 2],
    wall: WALLS.bridge,
    decor: [`${CRUISE}/bridge/radar_console`, 'Office_Building/props/server/server_rack'],
  },
  engine_room: {
    floor: [0, 2],
    wall: WALLS.engine_room,
    decor: [
      `${CRUISE}/bridge/ship_engine`,
      `${CRUISE}/bridge/turbine`,
      `${CRUISE}/bridge/pipe_run`,
      `${CRUISE}/bridge/oil_drums`,
      `${CRUISE}/bridge/toolbox`,
    ],
  },
}

export const DEFAULT_ROOM: RoomLook = { floor: [12, 2], wall: WALLS.atrium, decor: [] }

/** 조사 지점 → 소품 */
export const POINT_SPRITE: Record<string, string> = {
  lobby_front_desk: `${CRUISE}/promenade/guest_desk`,
  lobby_phone_booth: 'Roaring_Twenties/props/street/phone_booth',
  restaurant_bar: `${CRUISE}/deck/deck_bar`,
  restaurant_vip_table: `${CRUISE}/dining/captains_table`,
  deck_railing: `${CRUISE}/deck/rail_section`,
  deck_bench: `${CRUISE}/deck/deck_bench`,
  deck_lifeboat_station: `${CRUISE}/deck/lifeboat`,
  vip_suite_bed: `${CRUISE}/cabin/double_bed`,
  vip_suite_desk: `${CRUISE}/cabin/cabin_desk`,
  vip_suite_safe: `${CRUISE}/cabin/cabin_safe`,
  infirmary_cabinet: 'Modern_Hospital/props/pharmacy/medicine_shelf_wide',
  infirmary_logbook: 'Modern_Hospital/props/office/desk',
  security_cctv_monitor: 'Modern_Casino/props/security/cctv_wall',
  security_card_log: 'Modern_Casino/props/security/surveillance_desk',
  security_key_box: 'Modern_Casino/props/security/key_cabinet',
  radio_satellite_log: `${CRUISE}/bridge/radio_desk`,
  radio_internal_switchboard: 'Office_Building/props/server/comms_cabinet',
  radio_wifi_console: 'Office_Building/props/server/network_switch',
  engine_stairs: `${CRUISE}/bridge/steel_ladder`,
  engine_fuse_panel: 'Factory_&_Warehouse/props/heavy/fuse_box',
  engine_tool_locker: 'Factory_&_Warehouse/props/staff/lockers',
}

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

export const DETECTIVE_SPRITE = cast('Roaring_Twenties', 'detective')
export const DEFAULT_PERSON_SPRITE = cast('Cruise_Ship', 'first_officer')
