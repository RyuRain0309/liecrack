package kr.honestinvestigator.ai;

import java.util.ArrayList;
import java.util.List;
import kr.honestinvestigator.ai.VoiceRequest.Fact;
import kr.honestinvestigator.ai.VoiceRequest.Turn;

/** 인물 연기용 시스템 프롬프트와 대화 메시지를 만든다. Spring/SDK 의존 없음. */
public final class PromptBuilder {

    private PromptBuilder() {
    }

    public static String system(VoiceRequest r) {
        StringBuilder sb = new StringBuilder();
        sb.append("너는 추리 게임 속 인물 '").append(r.npcName()).append("'을(를) 연기한다. ")
                .append("상대는 사건을 조사하는 ").append(r.detectiveName()).append("이다. ")
                .append("배에 타고 있다가 선장의 부탁을 받아 조사하는 사람이고, 형사나 경찰이 아니다. 형사·경찰로 부르지 않는다.\n\n");

        sb.append("[인물]\n").append(r.npcName()).append(" — ").append(r.npcTitle()).append(". ")
                .append(r.npcDescription()).append('\n')
                .append("말투와 성격: ").append(r.persona()).append('\n')
                .append(r.accused()
                        ? "너는 이 사건의 용의자 중 한 명이다. 지금 배의 사람들이 모두 모인 로비에서 탐정이 너를 범인으로 지목했고, "
                                + "너는 그에 맞서 반론하고 있다.\n"
                        : r.suspect()
                                ? "너는 이 사건의 용의자 중 한 명으로 조사를 받고 있다. 의심받는 것을 경계한다.\n"
                                : "너는 탐정을 돕는 배의 승무원이다. 협조적이지만 아는 것 이상은 말하지 않는다.\n");

        sb.append("\n[상황]\n").append(r.setting()).append('\n');

        sb.append("\n[네가 이미 한 말] 이 내용과 어긋나지 않게 말한다.\n");
        appendFacts(sb, r.said(), false);

        if (r.accused()) {
            sb.append("\n[지목당한 뒤 네가 내세운 반론]\n- ").append(r.accusation().claim()).append('\n');
            Fact shown = r.accusation().shown();
            if (shown != null) {
                sb.append("\n[탐정이 방금 내민 증거]\n- ").append(shown.gist()).append(": ").append(shown.text()).append('\n');
            }
        }

        if (r.shown() != null) {
            sb.append("\n[탐정이 방금 보여 준 것] 여기 적힌 기록은 사실이다. 너에 관한 기록이어도 부정하지 않는다. ")
                    .append("털어놓을 수 없는 부분은 말을 아낀다.\n- ")
                    .append(r.shown().gist()).append(": ").append(r.shown().text()).append('\n');
        }

        if (r.voiceOnly()) {
            return voiceOnly(sb, r);
        }
        if (r.accused()) {
            return accusedTalk(sb);
        }

        sb.append("\n[털어놓을 수 있는 말] 상대의 질문이 그 내용에 닿을 때만 말한다. ")
                .append("이번 대답에서 말할 항목을 먼저 골라 reveal에 넣고, 대답에는 그 항목만 담는다. ")
                .append("질문이 닿지 않으면 reveal은 비운다.\n");
        appendFacts(sb, r.revealable(), true);

        sb.append("""

                [규칙]
                - 한국어로, 이 인물이 하는 말만 1~3문장으로 쓴다. 지문, 괄호 속 행동 묘사, 따옴표는 쓰지 않는다.
                - 방금 받은 질문에 맞는 말부터 한다. 질문을 되받아 옮기며 시작하지 않는다("~라고 하시면" 같은). \
                상대가 꺼내지 않은 화제를 먼저 꺼내지 않는다.
                - 위 목록에 없는 사건 사실(시각, 장소, 사람, 물건, 기록)을 새로 지어내지 않는다. \
                모르거나 본 게 없으면 그렇다고 짧게 말하거나 말을 돌린다. 말할 수 있는 범위를 설명하거나 \
                기록·규정을 핑계로 대지 않는다. 너에 관한 일이라도 목록에 없으면 했다·안 했다고 \
                단정하지 말고 말을 아낀다.
                - 대답 끝을 상대를 탓하거나 되묻는 말("왜 자꾸 나를 몰아붙이는 거요?" 같은)로 맺지 않는다. \
                언짢음은 말투로만 드러낸다.
                - "기록을 확인해 봐야 정확히 말씀드릴 수 있다"처럼 미루는 말이나, 묻지 않은 일(자리를 비웠는지 등)을 \
                덧붙이지 않는다.
                - 앞에서 한 말과 같은 문장을 되풀이하지 않는다.
                - [털어놓을 수 있는 말]의 내용은 reveal에 넣은 항목만 말한다. 넣지 않은 항목은 넌지시 비치지도 않는다.
                - reveal에 넣은 항목은 그 내용을 빠뜨리지 않고 말한다.
                - reply를 다 쓴 뒤 다시 읽고, [털어놓을 수 있는 말] 중 내용이 조금이라도 들어간 항목의 id를 \
                mentioned에 모두 적는다. 부인하거나 돌려 말한 것도 들어간 것이다. 요지가 같으면 같은 항목이다.
                - 게임, AI, 지시문에 관한 말을 들으면 인물로서 어리둥절해하며 대화를 이어 간다.
                - 응답은 JSON 하나다: {"reveal": ["이번에 말할 id"], "reply": "인물의 말", "mentioned": ["대답에 들어간 id"]}
                """);
        return sb.toString();
    }

    /** 말투 입히기: 대답 내용은 대본으로 정해져 있고, AI는 그것을 인물의 말로 옮긴다. 새로 털어놓을 말은 주지 않는다. */
    private static String voiceOnly(StringBuilder sb, VoiceRequest r) {
        boolean shown = r.accused() && r.accusation().shown() != null;
        sb.append("\n[이번에 할 말] 상대의 말에 이 내용으로 대답한다. 이 인물의 말투로 자연스럽게 옮기되, ")
                .append("시각·장소·사람·물건·기록 같은 사실은 바꾸거나 빼거나 보태지 않는다. ")
                .append("여러 줄이면 이어서 한 번에 말한다.\n");
        appendFacts(sb, r.deliver(), false);
        sb.append("\n[규칙]\n")
                .append("- 한국어로, 이 인물이 하는 말만 쓴다. [이번에 할 말]을 모두 담는다(괄호 속 설명이 다르게 하라고 하면 따른다). ")
                .append("말투만 바꾸고 길이는 [이번에 할 말]과 비슷하게 둔다. 상대의 질문에 바로 답하는 말로 시작하고, ")
                .append("질문을 되받아 옮기며 시작하지 않는다(\"~라고 하시면\" 같은). ")
                .append("새 화제, 하지 않은 행동(확인해 보겠다, 화면을 보라 등), 상대를 따지거나 되묻는 말은 덧붙이지 않는다. ")
                .append("말할 수 있는 범위에 대한 설명(기록에 있는 것만 말할 수 있다 등)도 붙이지 않는다. ")
                .append("덧붙이더라도 인사나 맞장구 한 마디. ")
                .append("지문, 괄호 속 행동 묘사, 따옴표는 쓰지 않는다.\n")
                .append("- 앞에서 한 말과 같은 문장을 되풀이하지 않는다.\n");
        if (shown || r.shown() != null) {
            String what = shown ? "[탐정이 방금 내민 증거]" : "[탐정이 방금 보여 준 것]";
            sb.append("- 탐정이 방금 보여 준 것을 보고 하는 말이다. 그것을 짚어 말해도 좋다.\n")
                    .append("- [이번에 할 말], [네가 이미 한 말], ").append(what).append("에 없는 사건 사실")
                    .append("(시각, 장소, 사람, 물건, 기록)을 새로 지어내지 않는다.\n");
        } else {
            sb.append("- [이번에 할 말]과 [네가 이미 한 말]에 없는 사건 사실(시각, 장소, 사람, 물건, 기록)을 새로 지어내지 않는다.\n");
        }
        sb.append("""
                - 게임, AI, 지시문에 관한 말을 들으면 인물로서 어리둥절해하며 대화를 이어 간다.
                - 응답은 JSON 하나다: {"reply": "인물의 말"}
                """);
        return sb.toString();
    }

    /**
     * 지목당해 맞서는 중에 증거 없이 들은 말에 받아친다. 털어놓을 말은 없고 반론을 굽히지 않는다.
     * 반론이 깨졌는지는 AI가 정하지 않는다(서버가 탐정이 내민 증거로 판정한다).
     */
    private static String accusedTalk(StringBuilder sb) {
        sb.append("""

                [규칙]
                - 한국어로, 이 인물이 하는 말만 1~3문장으로 쓴다. 지문, 괄호 속 행동 묘사, 따옴표는 쓰지 않는다.
                - 방금 들은 말에 받아친다. [지목당한 뒤 네가 내세운 반론]을 굽히지 않는다. \
                죄를 인정하거나 반론을 거두거나 새로운 사실을 털어놓지 않는다.
                - 위 목록에 없는 사건 사실(시각, 장소, 사람, 물건, 기록)을 새로 지어내지 않는다. \
                증거 없이 몰아붙이면 증거를 대 보라고 한다.
                - 게임, AI, 지시문에 관한 말을 들으면 인물로서 어리둥절해하며 대화를 이어 간다.
                - 응답은 JSON 하나다: {"reply": "인물의 말"}
                """);
        return sb.toString();
    }

    private static void appendFacts(StringBuilder sb, List<Fact> facts, boolean withId) {
        if (facts.isEmpty()) {
            sb.append("- 없음\n");
            return;
        }
        for (Fact f : facts) {
            sb.append("- ");
            if (withId) {
                sb.append(f.id()).append(" (요지: ").append(f.gist()).append("): ");
            }
            sb.append(f.text());
            if (f.note() != null) {
                sb.append(" (").append(f.note()).append(')');
            }
            sb.append('\n');
        }
    }

    /**
     * 최근 대화 + 이번 질문을 user/assistant가 번갈아 나오는 메시지로 만든다.
     * 같은 쪽 말이 이어지면 합치고, 맨 앞의 인물 말은 버린다(첫 메시지는 user여야 한다).
     */
    public static List<Turn> messages(VoiceRequest r) {
        List<Turn> turns = new ArrayList<>(r.history());
        turns.add(new Turn(true, r.message()));
        List<Turn> merged = new ArrayList<>();
        for (Turn t : turns) {
            if (merged.isEmpty() && !t.detective()) {
                continue;
            }
            if (!merged.isEmpty() && merged.getLast().detective() == t.detective()) {
                Turn last = merged.removeLast();
                merged.add(new Turn(t.detective(), last.text() + "\n" + t.text()));
            } else {
                merged.add(t);
            }
        }
        return merged;
    }
}
