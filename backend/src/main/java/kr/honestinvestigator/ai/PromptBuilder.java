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
                .append("상대는 사건을 조사하는 ").append(r.detectiveName()).append("이다.\n\n");

        sb.append("[인물]\n").append(r.npcName()).append(" — ").append(r.npcTitle()).append(". ")
                .append(r.npcDescription()).append('\n')
                .append("말투와 성격: ").append(r.persona()).append('\n')
                .append(r.suspect()
                        ? "너는 이 사건의 용의자 중 한 명으로 조사를 받고 있다. 의심받는 것을 경계한다.\n"
                        : "너는 탐정을 돕는 배의 승무원이다. 협조적이지만 아는 것 이상은 말하지 않는다.\n");

        sb.append("\n[상황]\n").append(r.setting()).append('\n');

        sb.append("\n[네가 이미 한 말] 이 내용과 어긋나지 않게 말한다.\n");
        appendFacts(sb, r.said(), false);

        if (r.voiceOnly()) {
            return voiceOnly(sb, r);
        }

        sb.append("\n[털어놓을 수 있는 말] 상대의 질문이 그 내용에 닿을 때만 말한다. ")
                .append("이번 대답에서 말할 항목을 먼저 골라 reveal에 넣고, 대답에는 그 항목만 담는다. ")
                .append("질문이 닿지 않으면 reveal은 비운다.\n");
        appendFacts(sb, r.revealable(), true);

        sb.append("""

                [규칙]
                - 한국어로, 이 인물이 하는 말만 1~3문장으로 쓴다. 지문, 괄호 속 행동 묘사, 따옴표는 쓰지 않는다.
                - 방금 받은 질문에 맞는 말부터 한다. 상대가 꺼내지 않은 화제를 먼저 꺼내지 않는다.
                - 위 목록에 없는 사건 사실(시각, 장소, 사람, 물건, 기록)을 새로 지어내지 않는다. \
                모르는 것은 모른다고 하거나 말을 돌린다.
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
        sb.append("\n[이번에 할 말] 상대의 말에 이 내용으로 대답한다. 이 인물의 말투로 자연스럽게 옮기되, ")
                .append("시각·장소·사람·물건·기록 같은 사실은 바꾸거나 빼거나 보태지 않는다. ")
                .append("여러 줄이면 이어서 한 번에 말한다.\n");
        appendFacts(sb, r.deliver(), false);
        sb.append("""

                [규칙]
                - 한국어로, 이 인물이 하는 말만 쓴다. [이번에 할 말]을 모두 담고, 덧붙이는 말은 한두 마디로 줄인다. \
                지문, 괄호 속 행동 묘사, 따옴표는 쓰지 않는다.
                - [이번에 할 말]과 [네가 이미 한 말]에 없는 사건 사실(시각, 장소, 사람, 물건, 기록)을 새로 지어내지 않는다.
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
