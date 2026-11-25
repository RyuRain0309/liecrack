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
  'Cruise_Ship/animations/objects/doors/door_atrium_open': new URL('../../../assets/Cruise_Ship/animations/objects/doors/door_atrium_open.png', import.meta.url).href,
  'Cruise_Ship/tiles/tiles_walls_dining_room': new URL('../../../assets/Cruise_Ship/tiles/tiles_walls_dining_room.png', import.meta.url).href,
  'Cruise_Ship/animations/objects/doors/door_dining_room_open': new URL('../../../assets/Cruise_Ship/animations/objects/doors/door_dining_room_open.png', import.meta.url).href,
  'Cruise_Ship/tiles/tiles_walls_deck_rail': new URL('../../../assets/Cruise_Ship/tiles/tiles_walls_deck_rail.png', import.meta.url).href,
  'Cruise_Ship/animations/objects/doors/door_deck_rail_open': new URL('../../../assets/Cruise_Ship/animations/objects/doors/door_deck_rail_open.png', import.meta.url).href,
  'Cruise_Ship/tiles/tiles_walls_stateroom': new URL('../../../assets/Cruise_Ship/tiles/tiles_walls_stateroom.png', import.meta.url).href,
  'Cruise_Ship/animations/objects/doors/door_stateroom_open': new URL('../../../assets/Cruise_Ship/animations/objects/doors/door_stateroom_open.png', import.meta.url).href,
  'Cruise_Ship/tiles/tiles_walls_galley': new URL('../../../assets/Cruise_Ship/tiles/tiles_walls_galley.png', import.meta.url).href,
  'Cruise_Ship/animations/objects/doors/door_galley_open': new URL('../../../assets/Cruise_Ship/animations/objects/doors/door_galley_open.png', import.meta.url).href,
  'Cruise_Ship/tiles/tiles_walls_terminal': new URL('../../../assets/Cruise_Ship/tiles/tiles_walls_terminal.png', import.meta.url).href,
  'Cruise_Ship/animations/objects/doors/door_terminal_open': new URL('../../../assets/Cruise_Ship/animations/objects/doors/door_terminal_open.png', import.meta.url).href,
  'Cruise_Ship/tiles/tiles_walls_bridge': new URL('../../../assets/Cruise_Ship/tiles/tiles_walls_bridge.png', import.meta.url).href,
  'Cruise_Ship/animations/objects/doors/door_bridge_open': new URL('../../../assets/Cruise_Ship/animations/objects/doors/door_bridge_open.png', import.meta.url).href,
  'Cruise_Ship/tiles/tiles_walls_engine_room': new URL('../../../assets/Cruise_Ship/tiles/tiles_walls_engine_room.png', import.meta.url).href,
  'Cruise_Ship/animations/objects/doors/door_engine_room_open': new URL('../../../assets/Cruise_Ship/animations/objects/doors/door_engine_room_open.png', import.meta.url).href,
  'Cruise_Ship/props/deck/ship_flag': new URL('../../../assets/Cruise_Ship/props/deck/ship_flag.png', import.meta.url).href,
  'Cruise_Ship/props/deck/steamer_chair': new URL('../../../assets/Cruise_Ship/props/deck/steamer_chair.png', import.meta.url).href,
  'Cruise_Ship/props/deck/lifebuoy_post': new URL('../../../assets/Cruise_Ship/props/deck/lifebuoy_post.png', import.meta.url).href,
  'Cruise_Ship/props/deck/deck_bench': new URL('../../../assets/Cruise_Ship/props/deck/deck_bench.png', import.meta.url).href,
  'Cruise_Ship/props/deck/deck_lantern': new URL('../../../assets/Cruise_Ship/props/deck/deck_lantern.png', import.meta.url).href,
  'Cruise_Ship/props/deck/deck_umbrella': new URL('../../../assets/Cruise_Ship/props/deck/deck_umbrella.png', import.meta.url).href,
  'Cruise_Ship/props/deck/deck_table': new URL('../../../assets/Cruise_Ship/props/deck/deck_table.png', import.meta.url).href,
  'Cruise_Ship/props/deck/lifeboat': new URL('../../../assets/Cruise_Ship/props/deck/lifeboat.png', import.meta.url).href,
  'Cruise_Ship/props/deck/lifejacket_box': new URL('../../../assets/Cruise_Ship/props/deck/lifejacket_box.png', import.meta.url).href,
  'Cruise_Ship/props/deck/rope_pile': new URL('../../../assets/Cruise_Ship/props/deck/rope_pile.png', import.meta.url).href,
  'Cruise_Ship/props/bridge/radio_desk': new URL('../../../assets/Cruise_Ship/props/bridge/radio_desk.png', import.meta.url).href,
  'Office_Building/props/server/comms_cabinet': new URL('../../../assets/Office_Building/props/server/comms_cabinet.png', import.meta.url).href,
  'Office_Building/props/office/workstation': new URL('../../../assets/Office_Building/props/office/workstation.png', import.meta.url).href,
  'Cruise_Ship/props/bridge/radar_console': new URL('../../../assets/Cruise_Ship/props/bridge/radar_console.png', import.meta.url).href,
  'Office_Building/props/server/server_rack': new URL('../../../assets/Office_Building/props/server/server_rack.png', import.meta.url).href,
  'Cruise_Ship/props/bridge/extinguisher': new URL('../../../assets/Cruise_Ship/props/bridge/extinguisher.png', import.meta.url).href,
  'Cruise_Ship/props/dining/grand_piano': new URL('../../../assets/Cruise_Ship/props/dining/grand_piano.png', import.meta.url).href,
  'Modern_Hotel/props/lounge/back_bar': new URL('../../../assets/Modern_Hotel/props/lounge/back_bar.png', import.meta.url).href,
  'Modern_Hotel/props/lounge/bar_l': new URL('../../../assets/Modern_Hotel/props/lounge/bar_l.png', import.meta.url).href,
  'Modern_Hotel/props/lounge/bar_m': new URL('../../../assets/Modern_Hotel/props/lounge/bar_m.png', import.meta.url).href,
  'Modern_Hotel/props/lounge/bar_r': new URL('../../../assets/Modern_Hotel/props/lounge/bar_r.png', import.meta.url).href,
  'Modern_Hotel/props/lounge/bar_stool_burgundy': new URL('../../../assets/Modern_Hotel/props/lounge/bar_stool_burgundy.png', import.meta.url).href,
  'Cruise_Ship/props/dining/dining_chair': new URL('../../../assets/Cruise_Ship/props/dining/dining_chair.png', import.meta.url).href,
  'Cruise_Ship/props/dining/captains_table': new URL('../../../assets/Cruise_Ship/props/dining/captains_table.png', import.meta.url).href,
  'Cruise_Ship/props/dining/wine_rack': new URL('../../../assets/Cruise_Ship/props/dining/wine_rack.png', import.meta.url).href,
  'Cruise_Ship/props/promenade/indoor_palm': new URL('../../../assets/Cruise_Ship/props/promenade/indoor_palm.png', import.meta.url).href,
  'Modern_Hotel/props/lobby/grand_clock': new URL('../../../assets/Modern_Hotel/props/lobby/grand_clock.png', import.meta.url).href,
  'Cruise_Ship/props/promenade/atrium_sofa': new URL('../../../assets/Cruise_Ship/props/promenade/atrium_sofa.png', import.meta.url).href,
  'Cruise_Ship/props/promenade/guest_desk': new URL('../../../assets/Cruise_Ship/props/promenade/guest_desk.png', import.meta.url).href,
  'Cruise_Ship/props/promenade/brochure_stand': new URL('../../../assets/Cruise_Ship/props/promenade/brochure_stand.png', import.meta.url).href,
  'Cruise_Ship/props/promenade/atrium_fountain': new URL('../../../assets/Cruise_Ship/props/promenade/atrium_fountain.png', import.meta.url).href,
  'Modern_Hotel/props/lobby/luggage_cart': new URL('../../../assets/Modern_Hotel/props/lobby/luggage_cart.png', import.meta.url).href,
  'Modern_Casino/props/security/cctv_wall': new URL('../../../assets/Modern_Casino/props/security/cctv_wall.png', import.meta.url).href,
  'Modern_Casino/props/security/surveillance_desk': new URL('../../../assets/Modern_Casino/props/security/surveillance_desk.png', import.meta.url).href,
  'Modern_Casino/props/security/key_cabinet': new URL('../../../assets/Modern_Casino/props/security/key_cabinet.png', import.meta.url).href,
  'Modern_Casino/props/security/radio_chargers': new URL('../../../assets/Modern_Casino/props/security/radio_chargers.png', import.meta.url).href,
  'Office_Building/props/office/filing_cabinet': new URL('../../../assets/Office_Building/props/office/filing_cabinet.png', import.meta.url).href,
  'Office_Building/props/office/water_cooler': new URL('../../../assets/Office_Building/props/office/water_cooler.png', import.meta.url).href,
  'Office_Building/props/office/meeting_chair': new URL('../../../assets/Office_Building/props/office/meeting_chair.png', import.meta.url).href,
  'Office_Building/props/office/conference_table': new URL('../../../assets/Office_Building/props/office/conference_table.png', import.meta.url).href,
  'Modern_Hospital/props/front/sofa_blue': new URL('../../../assets/Modern_Hospital/props/front/sofa_blue.png', import.meta.url).href,
  'Office_Building/props/office/dual_monitor_desk': new URL('../../../assets/Office_Building/props/office/dual_monitor_desk.png', import.meta.url).href,
  'Office_Building/props/office/office_chair': new URL('../../../assets/Office_Building/props/office/office_chair.png', import.meta.url).href,
  'Office_Building/props/office/whiteboard': new URL('../../../assets/Office_Building/props/office/whiteboard.png', import.meta.url).href,
  'Office_Building/props/server/open_rack': new URL('../../../assets/Office_Building/props/server/open_rack.png', import.meta.url).href,
  'Office_Building/props/server/supplies_shelf': new URL('../../../assets/Office_Building/props/server/supplies_shelf.png', import.meta.url).href,
  'Factory_&_Warehouse/props/staff/lockers': new URL('../../../assets/Factory_&_Warehouse/props/staff/lockers.png', import.meta.url).href,
  'Office_Building/props/office/coat_rack': new URL('../../../assets/Office_Building/props/office/coat_rack.png', import.meta.url).href,
  'Modern_Hospital/props/pharmacy/medicine_shelf_wide': new URL('../../../assets/Modern_Hospital/props/pharmacy/medicine_shelf_wide.png', import.meta.url).href,
  'Modern_Hospital/props/pharmacy/glass_cabinet': new URL('../../../assets/Modern_Hospital/props/pharmacy/glass_cabinet.png', import.meta.url).href,
  'Modern_Hospital/props/pharmacy/vaccine_fridge': new URL('../../../assets/Modern_Hospital/props/pharmacy/vaccine_fridge.png', import.meta.url).href,
  'Modern_Hospital/props/office/desk': new URL('../../../assets/Modern_Hospital/props/office/desk.png', import.meta.url).href,
  'Modern_Hospital/props/ward/bed_blue': new URL('../../../assets/Modern_Hospital/props/ward/bed_blue.png', import.meta.url).href,
  'Modern_Hospital/props/ward/iv_stand': new URL('../../../assets/Modern_Hospital/props/ward/iv_stand.png', import.meta.url).href,
  'Modern_Hospital/props/exam/exam_table': new URL('../../../assets/Modern_Hospital/props/exam/exam_table.png', import.meta.url).href,
  'Modern_Hospital/props/medical/oxygen_tank': new URL('../../../assets/Modern_Hospital/props/medical/oxygen_tank.png', import.meta.url).href,
  'Modern_Hospital/props/medical/sharps_bin': new URL('../../../assets/Modern_Hospital/props/medical/sharps_bin.png', import.meta.url).href,
  'Cruise_Ship/props/cabin/double_bed': new URL('../../../assets/Cruise_Ship/props/cabin/double_bed.png', import.meta.url).href,
  'Cruise_Ship/props/cabin/nightstand': new URL('../../../assets/Cruise_Ship/props/cabin/nightstand.png', import.meta.url).href,
  'Cruise_Ship/props/cabin/minibar': new URL('../../../assets/Cruise_Ship/props/cabin/minibar.png', import.meta.url).href,
  'Cruise_Ship/props/cabin/cabin_desk': new URL('../../../assets/Cruise_Ship/props/cabin/cabin_desk.png', import.meta.url).href,
  'Cruise_Ship/props/cabin/armchair': new URL('../../../assets/Cruise_Ship/props/cabin/armchair.png', import.meta.url).href,
  'Cruise_Ship/props/cabin/cabin_safe': new URL('../../../assets/Cruise_Ship/props/cabin/cabin_safe.png', import.meta.url).href,
  'Cruise_Ship/props/cabin/wardrobe': new URL('../../../assets/Cruise_Ship/props/cabin/wardrobe.png', import.meta.url).href,
  'Cruise_Ship/props/cabin/sofa_bed': new URL('../../../assets/Cruise_Ship/props/cabin/sofa_bed.png', import.meta.url).href,
  'Cruise_Ship/props/cabin/suitcase_open': new URL('../../../assets/Cruise_Ship/props/cabin/suitcase_open.png', import.meta.url).href,
  'Cruise_Ship/props/bridge/steel_ladder': new URL('../../../assets/Cruise_Ship/props/bridge/steel_ladder.png', import.meta.url).href,
  'Cruise_Ship/props/bridge/ship_engine': new URL('../../../assets/Cruise_Ship/props/bridge/ship_engine.png', import.meta.url).href,
  'Factory_&_Warehouse/props/heavy/fuse_box': new URL('../../../assets/Factory_&_Warehouse/props/heavy/fuse_box.png', import.meta.url).href,
  'Factory_&_Warehouse/props/heavy/electrical_cabinet': new URL('../../../assets/Factory_&_Warehouse/props/heavy/electrical_cabinet.png', import.meta.url).href,
  'Cruise_Ship/props/bridge/pipe_run': new URL('../../../assets/Cruise_Ship/props/bridge/pipe_run.png', import.meta.url).href,
  'Cruise_Ship/props/bridge/workbench': new URL('../../../assets/Cruise_Ship/props/bridge/workbench.png', import.meta.url).href,
  'Cruise_Ship/props/bridge/toolbox': new URL('../../../assets/Cruise_Ship/props/bridge/toolbox.png', import.meta.url).href,
  'Cruise_Ship/props/bridge/turbine': new URL('../../../assets/Cruise_Ship/props/bridge/turbine.png', import.meta.url).href,
  'Cruise_Ship/props/bridge/control_panel': new URL('../../../assets/Cruise_Ship/props/bridge/control_panel.png', import.meta.url).href,
  'Cruise_Ship/props/bridge/fuel_tank': new URL('../../../assets/Cruise_Ship/props/bridge/fuel_tank.png', import.meta.url).href,
  'Cruise_Ship/props/bridge/oil_drums': new URL('../../../assets/Cruise_Ship/props/bridge/oil_drums.png', import.meta.url).href,
  'Cruise_Ship/props/promenade/info_screen': new URL('../../../assets/Cruise_Ship/props/promenade/info_screen.png', import.meta.url).href,
  'Modern_Restaurant/props/dining/round_table_laid': new URL('../../../assets/Modern_Restaurant/props/dining/round_table_laid.png', import.meta.url).href,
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
  'Modern_Hospital/animations/cast/doctor/idle_right': new URL('../../../assets/Modern_Hospital/animations/cast/doctor/idle_right.png', import.meta.url).href,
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
  'Roaring_Twenties/animations/cast/detective/idle_left': new URL('../../../assets/Roaring_Twenties/animations/cast/detective/idle_left.png', import.meta.url).href,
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
