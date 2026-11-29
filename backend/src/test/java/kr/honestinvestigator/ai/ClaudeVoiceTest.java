package kr.honestinvestigator.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.anthropic.models.messages.JsonOutputFormat;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** 실제 API는 부르지 않는다. 요청 형식과 응답 해석만 확인한다. */
class ClaudeVoiceTest {

    @Test
    void 털어놓을_후보가_있으면_reveal을_후보_목록으로_제한한다() {
        JsonOutputFormat f = ClaudeVoice.format(Set.of("c1_a"));
        String schema = f.schema().toString();
        assertThat(schema).contains("reveal", "c1_a", "enum", "additionalProperties");
        // 말할 항목을 고르고 → 대사를 쓰고 → 실제로 말한 항목을 다시 적는 순서
        assertThat(schema.indexOf("reveal")).isLessThan(schema.indexOf("reply"));
        assertThat(schema.indexOf("reply")).isLessThan(schema.indexOf("mentioned"));
    }

    @Test
    void 미리_고른_것과_대사에_들어간_것을_합쳐서_기록한다() {
        VoiceReply r = ClaudeVoice.parse(
                "{\"reveal\":[\"c1_b\"],\"reply\":\"방엔 안 갔소. 의무실엔 들렀지.\",\"mentioned\":[\"c1_a\",\"c1_b\",\"c1_x\"]}",
                Set.of("c1_a", "c1_b"));
        assertThat(r.reveal()).containsExactly("c1_b", "c1_a");
    }

    @Test
    void 후보가_없으면_reveal을_뺀다() {
        String schema = ClaudeVoice.format(Set.of()).schema().toString();
        assertThat(schema).contains("reply").doesNotContain("reveal", "mentioned");
    }

    @Test
    void 응답의_허용되지_않은_id는_버린다() {
        VoiceReply r = ClaudeVoice.parse("{\"reply\":\" 갑판에 있었소. \",\"reveal\":[\"c1_a\",\"c1_secret\",\"c1_a\"]}",
                Set.of("c1_a"));
        assertThat(r.text()).isEqualTo("갑판에 있었소.");
        assertThat(r.reveal()).containsExactly("c1_a");
    }

    @Test
    void 구조화_출력이_없어도_응답_속_JSON을_읽는다() {
        String fenced = "```json\n{\"reply\":\"모르오.\",\"reveal\":[\"c1_a\"]}\n```";
        assertThat(ClaudeVoice.parse(fenced, Set.of("c1_a")).reveal()).containsExactly("c1_a");
        String prose = "대답입니다: {\"reply\":\"모르오.\"} 이상.";
        assertThat(ClaudeVoice.parse(prose, Set.of()).text()).isEqualTo("모르오.");
    }

    @Test
    void OpenAI_호환_경로도_같은_순서의_스키마를_쓴다() {
        String json = ReplyFormat.schemaJson(Set.of("c1_a"));
        assertThat(json.indexOf("reveal")).isLessThan(json.indexOf("reply"));
        assertThat(json.indexOf("reply")).isLessThan(json.indexOf("mentioned"));
        assertThat(json).contains("\"additionalProperties\":false");
    }

    @Test
    void 대사를_감싼_따옴표와_짝_없는_낫표는_떼고_안의_인용은_둔다() {
        assertThat(ClaudeVoice.parse("{\"reply\":\"「갑판에 있었소.」\"}", Set.of()).text()).isEqualTo("갑판에 있었소.");
        assertThat(ClaudeVoice.parse("{\"reply\":\"\\\"모르겠소.\\\"\"}", Set.of()).text()).isEqualTo("모르겠소.");
        assertThat(ClaudeVoice.parse("{\"reply\":\"보지 못했습니다.」\"}", Set.of()).text()).isEqualTo("보지 못했습니다.");
        assertThat(ClaudeVoice.parse("{\"reply\":\"'곧 온다'고 하셨어요.\"}", Set.of()).text()).isEqualTo("'곧 온다'고 하셨어요.");
        assertThat(ClaudeVoice.parse("{\"reply\":\"회장님이 '곧 온다'고 하셨어요.\"}", Set.of()).text())
                .isEqualTo("회장님이 '곧 온다'고 하셨어요.");
    }

    @Test
    void 대사가_없거나_JSON이_아니면_실패() {
        assertThatThrownBy(() -> ClaudeVoice.parse("{\"reveal\":[]}", Set.of())).isInstanceOf(VoiceException.class);
        assertThatThrownBy(() -> ClaudeVoice.parse("갑판에 있었소", Set.of())).isInstanceOf(VoiceException.class);
    }
}
