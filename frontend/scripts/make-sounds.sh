#!/bin/sh
# 수첩 소리를 원본(CC0)에서 다듬어 assets/Custom/sound/에 만든다(파생물이라 저장소에 없다). ffmpeg 필요.
#   원본: assets/BookFlip_SFX/BookFlip2.wav, BookFlip12.wav (OpenGameArt "Book Flip Sounds", CC0)
#         assets/Kenney_RPG_Audio/bookPlace1.ogg (Kenney RPG Audio, CC0)
#         assets/Pencil_Sounds/pencil_write.ogg (OpenGameArt "Pencil Sounds", CC0)
# 날카롭지 않게 높은 소리를 깎고(lowpass), 꼬리를 줄여 짧게, 크기를 맞춘다.
set -e
ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
SRC="$ROOT/assets"
OUT="$ROOT/assets/Custom/sound"
mkdir -p "$OUT"
enc="-ac 1 -ar 44100 -c:a libmp3lame -q:a 4"

# 수첩 펴기: 책장 한 장 넘기는 소리(0.5초)
ffmpeg -v error -y -i "$SRC/BookFlip_SFX/BookFlip2.wav" \
  -af "atrim=0:0.5,highpass=f=150,lowpass=f=6500,afade=t=out:st=0.38:d=0.12,loudnorm=I=-20:TP=-3" $enc "$OUT/notebook_open.mp3"

# 칸 옮기기: 더 가벼운 한 장 넘김(0.4초)
ffmpeg -v error -y -i "$SRC/BookFlip_SFX/BookFlip12.wav" \
  -af "atrim=0.1:0.5,asetpts=PTS-STARTPTS,highpass=f=150,lowpass=f=6000,afade=t=in:d=0.02,afade=t=out:st=0.28:d=0.12,loudnorm=I=-22:TP=-4" $enc "$OUT/notebook_page.mp3"

# 수첩 덮기: 책장이 짧게 스치고 표지가 탁 닫히는 소리(낮고 둔하게)
ffmpeg -v error -y -i "$SRC/BookFlip_SFX/BookFlip2.wav" -i "$SRC/Kenney_RPG_Audio/bookPlace1.ogg" \
  -filter_complex "[0:a]atrim=0:0.2,highpass=f=150,lowpass=f=6000,afade=t=out:st=0.12:d=0.08,volume=0.6[flip];\
[1:a]lowpass=f=3200,adelay=150|150,volume=1.0[thud];\
[flip][thud]amix=inputs=2:duration=longest:normalize=0,loudnorm=I=-20:TP=-3" $enc "$OUT/notebook_close.mp3"

# 수첩에 새 단서를 적을 때: 연필로 짧게 두 번 긋는 소리(0.42초). 길게 쓰면 사인처럼 들려서 두 획만 자르고,
# 조금 낮춰(0.85배) 높은 쉭 소리를 깎는다. 짧은 소리는 loudnorm이 들쭉날쭉해 평균 -29dB로 맞춘 값(+0.7dB)을 그대로 쓴다.
ffmpeg -v error -y -i "$SRC/Pencil_Sounds/pencil_write.ogg" \
  -af "atrim=0.655:1.01,asetpts=PTS-STARTPTS,asetrate=44100*0.85,aresample=44100,highpass=f=200,lowpass=f=4500,afade=t=in:d=0.02,afade=t=out:st=0.32:d=0.1,volume=0.7dB" $enc "$OUT/note_write.mp3"

echo "made: $(ls "$OUT")"
