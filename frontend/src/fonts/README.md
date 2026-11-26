# 글꼴

도트 글꼴 [갈무리(Galmuri)](https://galmuri.quiple.dev) 2.40.3. 저작권은 이민서(quiple)에게 있고, SIL Open Font License 1.1(`OFL.md`)로 배포한다.
OFL은 프로그램에 넣어 함께 배포하는 것을 허락하므로 구매 에셋과 달리 저장소에 둔다.

| 파일 | 설계 크기 | 쓰는 곳 |
|---|---|---|
| `Galmuri11-Bold.woff2` | 12px | 게임 이름(48px), 제목(24·36px), 강조 버튼, 말한 사람 이름 |
| `Galmuri11.woff2` | 12px | 버튼, 상단 줄, 수첩 거르기 |
| `Galmuri7.woff2` | 8px | 맵 위 머리 표시와 이름표(캔버스에서 맵 1픽셀 = 글꼴 1픽셀) |

도트 글꼴은 설계 크기의 정수배로만 써야 또렷하다(`index.css` 머리 주석).
`Galmuri7`은 원본에도 한글이 4,358자(Adobe-KR-1)만 있어서, 드문 글자는 시스템 글꼴로 대신 그려진다.

## 줄인 방법

원본에는 한자와 가나도 들어 있어 파일마다 300~500KB다. 한글·라틴 문자·기호만 남겨 합계 약 410KB로 줄였다.

```bash
npm pack galmuri@2.40.3          # package/dist/ 에 원본 woff2
pip install fonttools brotli
python -m fontTools.subset package/dist/Galmuri11.woff2 --flavor=woff2 --layout-features='*' \
  --unicodes="U+0020-007E,U+00A0-00FF,U+2010-2027,U+2030-205E,U+2190-21FF,U+2460-24FF,U+25A0-25FF,U+2600-26FF,U+3000-303F,U+3130-318F,U+AC00-D7A3,U+FF01-FF5E" \
  --output-file=Galmuri11.woff2   # Galmuri11-Bold, Galmuri7 도 같은 방법
```
