/**
 * 화면에서 쓰는 에셋 목록. 키는 저장소 루트 assets/ 아래 경로(확장자 없이).
 * 손으로 고치지 말고 look.ts를 고친 뒤 `python3 scripts/gen-assets.py`로 다시 만든다.
 *
 * Vite는 여기 리터럴로 적힌 파일만 빌드 결과로 복사한다. 구매 에셋은 라이선스상 재배포할 수 없으므로
 * assets/ 폴더를 통째로 공개하지 않고, 쓰는 파일만 이 목록에 추가한다(new URL(...)은 리터럴이어야 한다).
 * 파일이 없으면(에셋 없이 클론한 경우) 렌더러가 색 사각형으로 대신 그린다.
 */
export const ASSET_URL: Record<string, string> = {
  'Cruise_Ship/tiles/tiles_floors': new URL('../../../assets/Cruise_Ship/tiles/tiles_floors.png', import.meta.url).href,
  'Cruise_Ship/tiles/tiles_walls_atrium': new URL('../../../assets/Cruise_Ship/tiles/tiles_walls_atrium.png', import.meta.url).href,
  'Cruise_Ship/tiles/tiles_walls_dining_room': new URL('../../../assets/Cruise_Ship/tiles/tiles_walls_dining_room.png', import.meta.url).href,
  'Cruise_Ship/tiles/tiles_walls_deck_rail': new URL('../../../assets/Cruise_Ship/tiles/tiles_walls_deck_rail.png', import.meta.url).href,
  'Cruise_Ship/tiles/tiles_walls_stateroom': new URL('../../../assets/Cruise_Ship/tiles/tiles_walls_stateroom.png', import.meta.url).href,
  'Cruise_Ship/tiles/tiles_walls_galley': new URL('../../../assets/Cruise_Ship/tiles/tiles_walls_galley.png', import.meta.url).href,
  'Cruise_Ship/tiles/tiles_walls_terminal': new URL('../../../assets/Cruise_Ship/tiles/tiles_walls_terminal.png', import.meta.url).href,
  'Cruise_Ship/tiles/tiles_walls_bridge': new URL('../../../assets/Cruise_Ship/tiles/tiles_walls_bridge.png', import.meta.url).href,
  'Cruise_Ship/tiles/tiles_walls_engine_room': new URL('../../../assets/Cruise_Ship/tiles/tiles_walls_engine_room.png', import.meta.url).href,
  'Cruise_Ship/props/deck/ship_flag': new URL('../../../assets/Cruise_Ship/props/deck/ship_flag.png', import.meta.url).href,
  'Cruise_Ship/props/deck/steamer_chair': new URL('../../../assets/Cruise_Ship/props/deck/steamer_chair.png', import.meta.url).href,
  'Cruise_Ship/props/deck/side_table': new URL('../../../assets/Cruise_Ship/props/deck/side_table.png', import.meta.url).href,
  'Cruise_Ship/props/deck/deck_planter': new URL('../../../assets/Cruise_Ship/props/deck/deck_planter.png', import.meta.url).href,
  'Cruise_Ship/props/deck/deck_lantern': new URL('../../../assets/Cruise_Ship/props/deck/deck_lantern.png', import.meta.url).href,
  'Custom/props/deck/bench_ashtray': new URL('../../../assets/Custom/props/deck/bench_ashtray.png', import.meta.url).href,
  'Custom/props/deck/umbrella_table': new URL('../../../assets/Custom/props/deck/umbrella_table.png', import.meta.url).href,
  'Cruise_Ship/props/deck/lifebuoy_post': new URL('../../../assets/Cruise_Ship/props/deck/lifebuoy_post.png', import.meta.url).href,
  'Custom/props/deck/lifeboat': new URL('../../../assets/Custom/props/deck/lifeboat.png', import.meta.url).href,
  'Cruise_Ship/props/bridge/radio_desk': new URL('../../../assets/Cruise_Ship/props/bridge/radio_desk.png', import.meta.url).href,
  'Office_Building/props/server/comms_cabinet': new URL('../../../assets/Office_Building/props/server/comms_cabinet.png', import.meta.url).href,
  'Office_Building/props/office/workstation': new URL('../../../assets/Office_Building/props/office/workstation.png', import.meta.url).href,
  'Cruise_Ship/props/bridge/radar_console': new URL('../../../assets/Cruise_Ship/props/bridge/radar_console.png', import.meta.url).href,
  'Custom/props/server/server_rack_pair_back': new URL('../../../assets/Custom/props/server/server_rack_pair_back.png', import.meta.url).href,
  'Custom/props/server/ups_unit_back': new URL('../../../assets/Custom/props/server/ups_unit_back.png', import.meta.url).href,
  'Office_Building/props/server/server_rack': new URL('../../../assets/Office_Building/props/server/server_rack.png', import.meta.url).href,
  'Custom/props/dining/piano_bench': new URL('../../../assets/Custom/props/dining/piano_bench.png', import.meta.url).href,
  'Modern_Hotel/props/lounge/back_bar': new URL('../../../assets/Modern_Hotel/props/lounge/back_bar.png', import.meta.url).href,
  'Custom/props/dining/bar_counter': new URL('../../../assets/Custom/props/dining/bar_counter.png', import.meta.url).href,
  'Cruise_Ship/props/dining/wine_fridge': new URL('../../../assets/Cruise_Ship/props/dining/wine_fridge.png', import.meta.url).href,
  'Custom/props/dining/banquet_table': new URL('../../../assets/Custom/props/dining/banquet_table.png', import.meta.url).href,
  'Custom/props/dining/round_table_chairs': new URL('../../../assets/Custom/props/dining/round_table_chairs.png', import.meta.url).href,
  'Modern_Hotel/props/lobby/plant_palm': new URL('../../../assets/Modern_Hotel/props/lobby/plant_palm.png', import.meta.url).href,
  'Cruise_Ship/props/promenade/indoor_palm': new URL('../../../assets/Cruise_Ship/props/promenade/indoor_palm.png', import.meta.url).href,
  'Modern_Hotel/props/lobby/grand_clock': new URL('../../../assets/Modern_Hotel/props/lobby/grand_clock.png', import.meta.url).href,
  'Custom/props/promenade/lounge_set': new URL('../../../assets/Custom/props/promenade/lounge_set.png', import.meta.url).href,
  'Custom/props/promenade/guest_desk_back': new URL('../../../assets/Custom/props/promenade/guest_desk_back.png', import.meta.url).href,
  'Cruise_Ship/props/promenade/brochure_stand': new URL('../../../assets/Cruise_Ship/props/promenade/brochure_stand.png', import.meta.url).href,
  'Modern_Hotel/props/lobby/luggage_cart': new URL('../../../assets/Modern_Hotel/props/lobby/luggage_cart.png', import.meta.url).href,
  'Cruise_Ship/props/promenade/atrium_fountain': new URL('../../../assets/Cruise_Ship/props/promenade/atrium_fountain.png', import.meta.url).href,
  'Modern_Hotel/props/lobby/plant_monstera': new URL('../../../assets/Modern_Hotel/props/lobby/plant_monstera.png', import.meta.url).href,
  'Custom/props/office/card_terminal': new URL('../../../assets/Custom/props/office/card_terminal.png', import.meta.url).href,
  'Modern_Casino/props/security/key_cabinet': new URL('../../../assets/Modern_Casino/props/security/key_cabinet.png', import.meta.url).href,
  'Modern_Casino/props/security/cctv_wall': new URL('../../../assets/Modern_Casino/props/security/cctv_wall.png', import.meta.url).href,
  'Modern_Casino/props/security/surveillance_desk': new URL('../../../assets/Modern_Casino/props/security/surveillance_desk.png', import.meta.url).href,
  'Modern_Hotel/props/lounge/office_chair_up': new URL('../../../assets/Modern_Hotel/props/lounge/office_chair_up.png', import.meta.url).href,
  'Custom/props/office/meeting_whiteboard': new URL('../../../assets/Custom/props/office/meeting_whiteboard.png', import.meta.url).href,
  'Custom/props/office/meeting_table': new URL('../../../assets/Custom/props/office/meeting_table.png', import.meta.url).href,
  'Custom/props/office/monitor_bank': new URL('../../../assets/Custom/props/office/monitor_bank.png', import.meta.url).href,
  'Custom/props/office/lockers_bench': new URL('../../../assets/Custom/props/office/lockers_bench.png', import.meta.url).href,
  'Modern_Hospital/props/pharmacy/medicine_shelf_wide': new URL('../../../assets/Modern_Hospital/props/pharmacy/medicine_shelf_wide.png', import.meta.url).href,
  'Modern_Hospital/props/pharmacy/glass_cabinet': new URL('../../../assets/Modern_Hospital/props/pharmacy/glass_cabinet.png', import.meta.url).href,
  'Modern_Hospital/props/pharmacy/vaccine_fridge': new URL('../../../assets/Modern_Hospital/props/pharmacy/vaccine_fridge.png', import.meta.url).href,
  'Custom/props/medical/doctor_desk': new URL('../../../assets/Custom/props/medical/doctor_desk.png', import.meta.url).href,
  'Modern_Hospital/props/exam/lightbox': new URL('../../../assets/Modern_Hospital/props/exam/lightbox.png', import.meta.url).href,
  'Modern_Hospital/props/ward/iv_stand': new URL('../../../assets/Modern_Hospital/props/ward/iv_stand.png', import.meta.url).href,
  'Modern_Hospital/props/ward/bedside_table': new URL('../../../assets/Modern_Hospital/props/ward/bedside_table.png', import.meta.url).href,
  'Modern_Hospital/props/ward/bed_blue': new URL('../../../assets/Modern_Hospital/props/ward/bed_blue.png', import.meta.url).href,
  'Modern_Hospital/props/exam/eye_chart': new URL('../../../assets/Modern_Hospital/props/exam/eye_chart.png', import.meta.url).href,
  'Custom/props/medical/seats_blue_2_back': new URL('../../../assets/Custom/props/medical/seats_blue_2_back.png', import.meta.url).href,
  'Modern_Hospital/props/decor/plant': new URL('../../../assets/Modern_Hospital/props/decor/plant.png', import.meta.url).href,
  'Custom/props/medical/exam_corner': new URL('../../../assets/Custom/props/medical/exam_corner.png', import.meta.url).href,
  'Modern_Hospital/props/medical/oxygen_tank': new URL('../../../assets/Modern_Hospital/props/medical/oxygen_tank.png', import.meta.url).href,
  'Modern_Hotel/props/rooms/painting_sea': new URL('../../../assets/Modern_Hotel/props/rooms/painting_sea.png', import.meta.url).href,
  'Modern_Hotel/props/rooms/painting_city': new URL('../../../assets/Modern_Hotel/props/rooms/painting_city.png', import.meta.url).href,
  'Modern_Hotel/props/rooms/nightstand': new URL('../../../assets/Modern_Hotel/props/rooms/nightstand.png', import.meta.url).href,
  'Modern_Hotel/props/rooms/bed_king_navy': new URL('../../../assets/Modern_Hotel/props/rooms/bed_king_navy.png', import.meta.url).href,
  'Modern_Hotel/props/rooms/floor_lamp': new URL('../../../assets/Modern_Hotel/props/rooms/floor_lamp.png', import.meta.url).href,
  'Custom/props/rooms/bed_bench_wide': new URL('../../../assets/Custom/props/rooms/bed_bench_wide.png', import.meta.url).href,
  'Custom/props/cabin/suitcase_trolley': new URL('../../../assets/Custom/props/cabin/suitcase_trolley.png', import.meta.url).href,
  'Custom/props/rooms/desk_with_chair': new URL('../../../assets/Custom/props/rooms/desk_with_chair.png', import.meta.url).href,
  'Custom/props/cabin/console_safe': new URL('../../../assets/Custom/props/cabin/console_safe.png', import.meta.url).href,
  'Modern_Hotel/props/rooms/wardrobe': new URL('../../../assets/Modern_Hotel/props/rooms/wardrobe.png', import.meta.url).href,
  'Modern_Hotel/props/lobby/armchair_mustard_right': new URL('../../../assets/Modern_Hotel/props/lobby/armchair_mustard_right.png', import.meta.url).href,
  'Custom/props/rooms/coffee_table_square': new URL('../../../assets/Custom/props/rooms/coffee_table_square.png', import.meta.url).href,
  'Modern_Hotel/props/lobby/armchair_mustard_left': new URL('../../../assets/Modern_Hotel/props/lobby/armchair_mustard_left.png', import.meta.url).href,
  'Cruise_Ship/props/bridge/steel_ladder': new URL('../../../assets/Cruise_Ship/props/bridge/steel_ladder.png', import.meta.url).href,
  'Cruise_Ship/props/bridge/ship_engine': new URL('../../../assets/Cruise_Ship/props/bridge/ship_engine.png', import.meta.url).href,
  'Cruise_Ship/props/bridge/steam_valve': new URL('../../../assets/Cruise_Ship/props/bridge/steam_valve.png', import.meta.url).href,
  'Factory_&_Warehouse/props/heavy/fuse_box': new URL('../../../assets/Factory_&_Warehouse/props/heavy/fuse_box.png', import.meta.url).href,
  'Factory_&_Warehouse/props/heavy/electrical_cabinet': new URL('../../../assets/Factory_&_Warehouse/props/heavy/electrical_cabinet.png', import.meta.url).href,
  'Factory_&_Warehouse/props/staff/lockers': new URL('../../../assets/Factory_&_Warehouse/props/staff/lockers.png', import.meta.url).href,
  'Cruise_Ship/props/bridge/workbench': new URL('../../../assets/Cruise_Ship/props/bridge/workbench.png', import.meta.url).href,
  'Cruise_Ship/props/bridge/toolbox': new URL('../../../assets/Cruise_Ship/props/bridge/toolbox.png', import.meta.url).href,
  'Cruise_Ship/props/bridge/control_panel': new URL('../../../assets/Cruise_Ship/props/bridge/control_panel.png', import.meta.url).href,
  'Cruise_Ship/props/bridge/oil_drums': new URL('../../../assets/Cruise_Ship/props/bridge/oil_drums.png', import.meta.url).href,
  'Cruise_Ship/props/bridge/fuel_tank': new URL('../../../assets/Cruise_Ship/props/bridge/fuel_tank.png', import.meta.url).href,
  'Cruise_Ship/props/promenade/info_screen': new URL('../../../assets/Cruise_Ship/props/promenade/info_screen.png', import.meta.url).href,
  'Custom/props/rooms/bed_king_navy_victim': new URL('../../../assets/Custom/props/rooms/bed_king_navy_victim.png', import.meta.url).href,
  'Custom/props/bridge/steel_ladder_victim': new URL('../../../assets/Custom/props/bridge/steel_ladder_victim.png', import.meta.url).href,
  'Roaring_Twenties/animations/cast/detective/idle_left': new URL('../../../assets/Roaring_Twenties/animations/cast/detective/idle_left.png', import.meta.url).href,
  'Modern_Hotel/props/rooms/writing_desk_laptop': new URL('../../../assets/Modern_Hotel/props/rooms/writing_desk_laptop.png', import.meta.url).href,
  'Roaring_Twenties/animations/cast/detective/tip_hat': new URL('../../../assets/Roaring_Twenties/animations/cast/detective/tip_hat.png', import.meta.url).href,
  'Roaring_Twenties/animations/cast/heiress/talk': new URL('../../../assets/Roaring_Twenties/animations/cast/heiress/talk.png', import.meta.url).href,
  'Modern_Hospital/animations/cast/doctor/idle_right': new URL('../../../assets/Modern_Hospital/animations/cast/doctor/idle_right.png', import.meta.url).href,
  'Roaring_Twenties/animations/cast/tycoon/idle_right': new URL('../../../assets/Roaring_Twenties/animations/cast/tycoon/idle_right.png', import.meta.url).href,
  'Roaring_Twenties/animations/cast/detective/point_left': new URL('../../../assets/Roaring_Twenties/animations/cast/detective/point_left.png', import.meta.url).href,
  'Roaring_Twenties/animations/cast/detective/point_right': new URL('../../../assets/Roaring_Twenties/animations/cast/detective/point_right.png', import.meta.url).href,
  'Roaring_Twenties/animations/cast/tycoon/hurt_left': new URL('../../../assets/Roaring_Twenties/animations/cast/tycoon/hurt_left.png', import.meta.url).href,
  'Roaring_Twenties/props/street/phone_booth': new URL('../../../assets/Roaring_Twenties/props/street/phone_booth.png', import.meta.url).href,
  'Office_Building/animations/cast/ceo/idle_down': new URL('../../../assets/Office_Building/animations/cast/ceo/idle_down.png', import.meta.url).href,
  'Office_Building/animations/cast/ceo/idle_up': new URL('../../../assets/Office_Building/animations/cast/ceo/idle_up.png', import.meta.url).href,
  'Office_Building/animations/cast/ceo/idle_left': new URL('../../../assets/Office_Building/animations/cast/ceo/idle_left.png', import.meta.url).href,
  'Office_Building/animations/cast/ceo/idle_right': new URL('../../../assets/Office_Building/animations/cast/ceo/idle_right.png', import.meta.url).href,
  'Office_Building/animations/cast/hr_manager/idle_down': new URL('../../../assets/Office_Building/animations/cast/hr_manager/idle_down.png', import.meta.url).href,
  'Office_Building/animations/cast/hr_manager/idle_up': new URL('../../../assets/Office_Building/animations/cast/hr_manager/idle_up.png', import.meta.url).href,
  'Office_Building/animations/cast/hr_manager/idle_left': new URL('../../../assets/Office_Building/animations/cast/hr_manager/idle_left.png', import.meta.url).href,
  'Office_Building/animations/cast/hr_manager/idle_right': new URL('../../../assets/Office_Building/animations/cast/hr_manager/idle_right.png', import.meta.url).href,
  'Modern_Hotel/animations/cast/date_suit/idle_down': new URL('../../../assets/Modern_Hotel/animations/cast/date_suit/idle_down.png', import.meta.url).href,
  'Modern_Hotel/animations/cast/date_suit/idle_up': new URL('../../../assets/Modern_Hotel/animations/cast/date_suit/idle_up.png', import.meta.url).href,
  'Modern_Hotel/animations/cast/date_suit/idle_left': new URL('../../../assets/Modern_Hotel/animations/cast/date_suit/idle_left.png', import.meta.url).href,
  'Modern_Hotel/animations/cast/date_suit/idle_right': new URL('../../../assets/Modern_Hotel/animations/cast/date_suit/idle_right.png', import.meta.url).href,
  'Cruise_Ship/animations/cast/bartender/idle_down': new URL('../../../assets/Cruise_Ship/animations/cast/bartender/idle_down.png', import.meta.url).href,
  'Cruise_Ship/animations/cast/bartender/idle_up': new URL('../../../assets/Cruise_Ship/animations/cast/bartender/idle_up.png', import.meta.url).href,
  'Cruise_Ship/animations/cast/bartender/idle_left': new URL('../../../assets/Cruise_Ship/animations/cast/bartender/idle_left.png', import.meta.url).href,
  'Cruise_Ship/animations/cast/bartender/idle_right': new URL('../../../assets/Cruise_Ship/animations/cast/bartender/idle_right.png', import.meta.url).href,
  'Cruise_Ship/animations/cast/engineer/idle_down': new URL('../../../assets/Cruise_Ship/animations/cast/engineer/idle_down.png', import.meta.url).href,
  'Cruise_Ship/animations/cast/engineer/idle_up': new URL('../../../assets/Cruise_Ship/animations/cast/engineer/idle_up.png', import.meta.url).href,
  'Cruise_Ship/animations/cast/engineer/idle_left': new URL('../../../assets/Cruise_Ship/animations/cast/engineer/idle_left.png', import.meta.url).href,
  'Cruise_Ship/animations/cast/engineer/idle_right': new URL('../../../assets/Cruise_Ship/animations/cast/engineer/idle_right.png', import.meta.url).href,
  'Cruise_Ship/animations/cast/cruise_director/idle_down': new URL('../../../assets/Cruise_Ship/animations/cast/cruise_director/idle_down.png', import.meta.url).href,
  'Cruise_Ship/animations/cast/cruise_director/idle_up': new URL('../../../assets/Cruise_Ship/animations/cast/cruise_director/idle_up.png', import.meta.url).href,
  'Cruise_Ship/animations/cast/cruise_director/idle_left': new URL('../../../assets/Cruise_Ship/animations/cast/cruise_director/idle_left.png', import.meta.url).href,
  'Cruise_Ship/animations/cast/cruise_director/idle_right': new URL('../../../assets/Cruise_Ship/animations/cast/cruise_director/idle_right.png', import.meta.url).href,
  'Office_Building/animations/cast/designer/idle_down': new URL('../../../assets/Office_Building/animations/cast/designer/idle_down.png', import.meta.url).href,
  'Office_Building/animations/cast/designer/idle_up': new URL('../../../assets/Office_Building/animations/cast/designer/idle_up.png', import.meta.url).href,
  'Office_Building/animations/cast/designer/idle_left': new URL('../../../assets/Office_Building/animations/cast/designer/idle_left.png', import.meta.url).href,
  'Office_Building/animations/cast/designer/idle_right': new URL('../../../assets/Office_Building/animations/cast/designer/idle_right.png', import.meta.url).href,
  'Modern_Casino/animations/cast/pit_boss/idle_down': new URL('../../../assets/Modern_Casino/animations/cast/pit_boss/idle_down.png', import.meta.url).href,
  'Modern_Casino/animations/cast/pit_boss/idle_up': new URL('../../../assets/Modern_Casino/animations/cast/pit_boss/idle_up.png', import.meta.url).href,
  'Modern_Casino/animations/cast/pit_boss/idle_left': new URL('../../../assets/Modern_Casino/animations/cast/pit_boss/idle_left.png', import.meta.url).href,
  'Modern_Casino/animations/cast/pit_boss/idle_right': new URL('../../../assets/Modern_Casino/animations/cast/pit_boss/idle_right.png', import.meta.url).href,
  'Cruise_Ship/animations/cast/security_officer/idle_down': new URL('../../../assets/Cruise_Ship/animations/cast/security_officer/idle_down.png', import.meta.url).href,
  'Cruise_Ship/animations/cast/security_officer/idle_up': new URL('../../../assets/Cruise_Ship/animations/cast/security_officer/idle_up.png', import.meta.url).href,
  'Cruise_Ship/animations/cast/security_officer/idle_left': new URL('../../../assets/Cruise_Ship/animations/cast/security_officer/idle_left.png', import.meta.url).href,
  'Cruise_Ship/animations/cast/security_officer/idle_right': new URL('../../../assets/Cruise_Ship/animations/cast/security_officer/idle_right.png', import.meta.url).href,
  'Modern_Hospital/animations/cast/doctor/idle_down': new URL('../../../assets/Modern_Hospital/animations/cast/doctor/idle_down.png', import.meta.url).href,
  'Modern_Hospital/animations/cast/doctor/idle_up': new URL('../../../assets/Modern_Hospital/animations/cast/doctor/idle_up.png', import.meta.url).href,
  'Modern_Hospital/animations/cast/doctor/idle_left': new URL('../../../assets/Modern_Hospital/animations/cast/doctor/idle_left.png', import.meta.url).href,
  'Modern_Hotel/animations/cast/concierge/idle_down': new URL('../../../assets/Modern_Hotel/animations/cast/concierge/idle_down.png', import.meta.url).href,
  'Modern_Hotel/animations/cast/concierge/idle_up': new URL('../../../assets/Modern_Hotel/animations/cast/concierge/idle_up.png', import.meta.url).href,
  'Modern_Hotel/animations/cast/concierge/idle_left': new URL('../../../assets/Modern_Hotel/animations/cast/concierge/idle_left.png', import.meta.url).href,
  'Modern_Hotel/animations/cast/concierge/idle_right': new URL('../../../assets/Modern_Hotel/animations/cast/concierge/idle_right.png', import.meta.url).href,
  'Cruise_Ship/animations/cast/first_officer/idle_down': new URL('../../../assets/Cruise_Ship/animations/cast/first_officer/idle_down.png', import.meta.url).href,
  'Cruise_Ship/animations/cast/first_officer/idle_up': new URL('../../../assets/Cruise_Ship/animations/cast/first_officer/idle_up.png', import.meta.url).href,
  'Cruise_Ship/animations/cast/first_officer/idle_left': new URL('../../../assets/Cruise_Ship/animations/cast/first_officer/idle_left.png', import.meta.url).href,
  'Cruise_Ship/animations/cast/first_officer/idle_right': new URL('../../../assets/Cruise_Ship/animations/cast/first_officer/idle_right.png', import.meta.url).href,
  'Roaring_Twenties/animations/cast/detective/idle_down': new URL('../../../assets/Roaring_Twenties/animations/cast/detective/idle_down.png', import.meta.url).href,
  'Roaring_Twenties/animations/cast/detective/idle_up': new URL('../../../assets/Roaring_Twenties/animations/cast/detective/idle_up.png', import.meta.url).href,
  'Roaring_Twenties/animations/cast/detective/idle_right': new URL('../../../assets/Roaring_Twenties/animations/cast/detective/idle_right.png', import.meta.url).href,
  'Roaring_Twenties/animations/cast/detective/walk_down': new URL('../../../assets/Roaring_Twenties/animations/cast/detective/walk_down.png', import.meta.url).href,
  'Roaring_Twenties/animations/cast/detective/walk_up': new URL('../../../assets/Roaring_Twenties/animations/cast/detective/walk_up.png', import.meta.url).href,
  'Roaring_Twenties/animations/cast/detective/walk_left': new URL('../../../assets/Roaring_Twenties/animations/cast/detective/walk_left.png', import.meta.url).href,
  'Roaring_Twenties/animations/cast/detective/walk_right': new URL('../../../assets/Roaring_Twenties/animations/cast/detective/walk_right.png', import.meta.url).href,
}

const cache = new Map<string, HTMLImageElement>()

/** 에셋 이미지. 아직 안 불렸거나 없으면 null이고, 다 불리면 onReady를 한 번 부른다. */
export function image(key: string, onReady?: () => void): HTMLImageElement | null {
  let img = cache.get(key)
  if (!img) {
    const url = ASSET_URL[key]
    if (!url) return null
    img = new Image()
    img.src = url
    cache.set(key, img)
    if (onReady) img.addEventListener('load', onReady, { once: true })
  }
  return img.complete && img.naturalWidth > 0 ? img : null
}

/** 처음 그리기 전에 모두 불러 둔다. 실패한 파일은 건너뛴다. */
export function preload(keys: string[]): Promise<void> {
  return Promise.all(
    keys.map(
      (k) =>
        new Promise<void>((resolve) => {
          const img = image(k)
          const el = cache.get(k)
          if (img || !el) return resolve()
          el.addEventListener('load', () => resolve(), { once: true })
          el.addEventListener('error', () => resolve(), { once: true })
        }),
    ),
  ).then(() => undefined)
}
