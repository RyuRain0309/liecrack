# 에셋 폴더

여기 넣은 파일은 그대로 `/assets/...` 주소로 서비스된다(Vite `public/`).

| 폴더 | 넣을 것 |
|---|---|
| `tilesets/` | 바닥·벽·가구 타일셋 이미지 (PNG). 타일 크기(16/32/48px)를 파일 이름이나 아래 메모에 적어 둔다 |
| `maps/` | 이미 그려 둔 맵 이미지나 Tiled 맵(`.tmj`/`.tmx`)이 있으면 여기에 |
| `characters/` | 걷기 스프라이트 시트. 인물 id로 이름을 맞추면 자동 연결 (예: `jeong_taeo.png`, `detective.png`) |
| `portraits/` | 대화용 얼굴 그림. `인물id_표정.png` (예: `jeong_taeo_normal.png`, `jeong_taeo_shaken.png`) |
| `objects/` | 조사 지점·단서 그림. 단서 id나 조사 지점 id로 (예: `c1_empty_ampoules.png`) |
| `ui/` | 대사창 틀, 버튼, 커서, 아이콘 |
| `fonts/` | 도트 폰트 (라이선스 파일 같이) |
| `audio/bgm`, `audio/se` | 배경음, 효과음 |

이름이 id와 달라도 괜찮다. 넣고 알려 주면 매핑한다.

## 메모 (에셋을 넣으면서 채우기)
- 타일 크기:
- 캐릭터 시트 배치 (예: 3프레임 × 4방향, 한 칸 크기):
- 출처와 라이선스:
