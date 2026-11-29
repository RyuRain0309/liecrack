package kr.honestinvestigator.ai;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * 인물 대답의 JSON 형식과 해석. Claude 경로와 OpenAI 호환 경로가 함께 쓴다.
 * 순서가 중요하다: 말할 항목을 고르고(reveal) → 대사를 쓰고(reply) → 실제로 말한 항목을 다시 적는다(mentioned).
 */
final class ReplyFormat {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private ReplyFormat() {
    }

    /** JSON 스키마(객체). 털어놓을 것이 없으면 id 칸을 빼서 아예 못 고르게 한다. */
    static Map<String, Object> schema(Set<String> allowed) {
        Map<String, Object> properties = new LinkedHashMap<>();
        List<String> required = new ArrayList<>();
        Map<String, Object> ids = Map.of("type", "array",
                "items", Map.of("type", "string", "enum", List.copyOf(allowed)));
        if (!allowed.isEmpty()) {
            properties.put("reveal", ids);
            required.add("reveal");
        }
        properties.put("reply", Map.of("type", "string"));
        required.add("reply");
        if (!allowed.isEmpty()) {
            properties.put("mentioned", ids);
            required.add("mentioned");
        }
        Map<String, Object> schema = new LinkedHashMap<>();
        schema.put("type", "object");
        schema.put("properties", properties);
        schema.put("required", required);
        schema.put("additionalProperties", false);
        return schema;
    }

    static String schemaJson(Set<String> allowed) {
        return JSON.writeValueAsString(schema(allowed));
    }

    /** 응답을 읽는다. 앞뒤의 다른 글은 무시하고, 허용되지 않은 id는 버린다. */
    static VoiceReply parse(String text, Set<String> allowed) {
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start < 0 || end < start) {
            throw new VoiceException("AI 응답에 JSON이 없다");
        }
        JsonNode root;
        try {
            root = JSON.readTree(text.substring(start, end + 1));
        } catch (JacksonException e) {
            throw new VoiceException("AI 응답이 JSON이 아니다", e);
        }
        String reply = unwrap(root.path("reply").asString(""));
        if (reply.isEmpty()) {
            throw new VoiceException("AI 응답에 대사가 없다");
        }
        // 미리 고른 것과 대사에 실제로 들어간 것을 합친다(빠뜨리면 플레이어가 들은 말을 증거로 못 쓴다)
        Set<String> reveal = new LinkedHashSet<>();
        for (String field : List.of("reveal", "mentioned")) {
            for (JsonNode id : root.path(field)) {
                String s = id.asString("");
                if (allowed.contains(s)) {
                    reveal.add(s);
                }
            }
        }
        return new VoiceReply(reply, List.copyOf(reveal));
    }

    /**
     * 대사를 통째로 감싼 따옴표·낫표와, 짝 없이 앞뒤에 홀로 붙은 것을 뗀다(예: "모르겠습니다.」").
     * 대사 안의 짝 맞는 인용('곧 온다'고 하셨어요)은 그대로 둔다.
     */
    static String unwrap(String reply) {
        String s = reply.strip();
        while (s.length() >= 2) {
            int i = OPEN.indexOf(s.charAt(0));
            if (i < 0 || CLOSE.charAt(i) != s.charAt(s.length() - 1)) {
                break;
            }
            s = s.substring(1, s.length() - 1).strip();
        }
        if (!s.isEmpty() && unpaired(s, s.length() - 1)) {
            s = s.substring(0, s.length() - 1).strip();
        }
        if (!s.isEmpty() && unpaired(s, 0)) {
            s = s.substring(1).strip();
        }
        return s;
    }

    /** at 자리의 글자가 짝이 없는 따옴표·낫표인지 */
    private static boolean unpaired(String s, int at) {
        char ch = s.charAt(at);
        int i = OPEN.indexOf(ch) >= 0 ? OPEN.indexOf(ch) : CLOSE.indexOf(ch);
        if (i < 0) {
            return false;
        }
        char open = OPEN.charAt(i);
        char close = CLOSE.charAt(i);
        return open == close ? count(s, open) % 2 == 1 : count(s, open) != count(s, close);
    }

    private static long count(String s, char ch) {
        return s.chars().filter(c -> c == ch).count();
    }

    /** 여는 것과 닫는 것이 같은 자리에 짝지어 있다. 곧은 따옴표는 여닫는 글자가 같다 */
    private static final String OPEN = "\"'\u201C\u2018\u300C\u300E";
    private static final String CLOSE = "\"'\u201D\u2019\u300D\u300F";

    static Set<String> allowed(VoiceRequest request) {
        Set<String> ids = new LinkedHashSet<>();
        request.revealable().forEach(f -> ids.add(f.id()));
        return ids;
    }
}
