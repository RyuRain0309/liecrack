package kr.liecrack.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import tools.jackson.databind.json.JsonMapper;

/** 개발자 환경에 키가 있어도 AI를 끈 상태로 돌린다. */
@SpringBootTest(properties = {"game.ai.api-key=", "game.ai.baze-api-key=", "game.create-per-minute=1000"})
@AutoConfigureMockMvc
class GameControllerTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    MockMvc mvc;

    private String createGame() throws Exception {
        String body = mvc.perform(post("/api/games").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"caseId\":\"case_001\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.phase").value("CASE_INTRO"))
                .andExpect(jsonPath("$.caseInfo.detectiveName").value("휴가 중 형사"))
                .andReturn().getResponse().getContentAsString();
        return JSON.readTree(body).get("gameId").asString();
    }

    private ResultActions act(String id, String action, String json) throws Exception {
        return mvc.perform(post("/api/games/" + id + "/" + action)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    void 사건_목록에는_공개_정보만_있다() throws Exception {
        String body = mvc.perform(get("/api/cases"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].caseId").value("case_001"))
                .andExpect(jsonPath("$[0].mapName").value("오로라 마리나호"))
                .andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContain("truth", "clues", "culprit", "contradictions", "suspects");
    }

    @Test
    void 게임을_만들고_조사하고_묻고_감정한다() throws Exception {
        String id = createGame();
        mvc.perform(post("/api/games/" + id + "/start"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phase").value("INVESTIGATE"))
                .andExpect(jsonPath("$.credibility").value(5))
                .andExpect(jsonPath("$.aiEnabled").value(false))
                .andExpect(jsonPath("$.plan.rooms.length()").value(8))
                .andExpect(jsonPath("$.people.length()").value(8));

        act(id, "investigate", "{\"pointId\":\"vip_suite_bed\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.plan.currentRoomId").value("vip_suite"))
                .andExpect(jsonPath("$.notebook[0].clueId").value("c1_body"));

        // 승무원에게 단서를 붙여 말하면 감정 의뢰
        act(id, "talk", "{\"npcId\":\"ship_doctor\",\"clueId\":\"c1_body\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notebook[1].clueId").value("c1_cause_of_death"))
                .andExpect(jsonPath("$.notebook[1].source").value("문소영(선상 의사)의 감정"));

        // 추천 질문(주제)
        act(id, "talk", "{\"npcId\":\"jeong_taeo\",\"suggestion\":\"ALIBI\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.plan.currentRoomId").value("deck"))
                .andExpect(jsonPath("$.notebook[2].clueId").value("c1_jeong_alibi"))
                .andExpect(jsonPath("$.notebook[2].statement").value(true))
                // 답을 얻은 주제는 추천 질문에서 빠진다
                .andExpect(jsonPath("$.people[?(@.npcId=='jeong_taeo')].suggestions[0].id").value("VICTIM"));
    }

    @Test
    void 모순을_지적하고_헛짚으면_신뢰도가_깎인다() throws Exception {
        String id = createGame();
        mvc.perform(post("/api/games/" + id + "/start"));
        act(id, "talk", "{\"npcId\":\"jeong_taeo\",\"suggestion\":\"ALIBI\"}");
        act(id, "investigate", "{\"pointId\":\"restaurant_bar\"}");

        act(id, "contradict", "{\"statementId\":\"c1_jeong_alibi\",\"evidenceId\":\"c1_bar_order\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.credibility").value(4));
        act(id, "contradict", "{\"statementId\":\"c1_jeong_alibi\",\"evidenceId\":\"c1_bar_order\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ALREADY_TRIED"));

        act(id, "investigate", "{\"pointId\":\"deck_bench\"}");
        act(id, "contradict", "{\"statementId\":\"c1_jeong_alibi\",\"evidenceId\":\"c1_deck_bench\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.credibility").value(4))
                .andExpect(jsonPath("$.notebook[?(@.clueId=='c1_jeong_alibi')].broken").value(true))
                .andExpect(jsonPath("$.notebook[?(@.clueId=='c1_jeong_lobby')]").exists());
    }

    @Test
    void 추궁을_시작하고_취소하고_대결에서_물러난다() throws Exception {
        String id = createGame();
        mvc.perform(post("/api/games/" + id + "/start"));
        mvc.perform(post("/api/games/" + id + "/accusation/begin"))
                .andExpect(jsonPath("$.phase").value("ACCUSE"))
                .andExpect(jsonPath("$.accusation.suspects.length()").value(4))
                // 모두를 모은 로비 장면을 그리도록 평면도도 보낸다
                .andExpect(jsonPath("$.plan.rooms.length()").value(8));
        mvc.perform(post("/api/games/" + id + "/accusation/cancel"))
                .andExpect(jsonPath("$.phase").value("INVESTIGATE"));
        mvc.perform(post("/api/games/" + id + "/accusation/begin"));
        act(id, "accuse", "{\"culpritNpcId\":\"jeong_taeo\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phase").value("CONFRONT"))
                .andExpect(jsonPath("$.accusation.confront.number").value(1))
                .andExpect(jsonPath("$.accusation.confront.total").value(4));
        act(id, "rebut", "{\"evidenceId\":\"c1_body\"}")
                .andExpect(jsonPath("$.code").value("CLUE_NOT_IN_NOTEBOOK"));
        // 수첩이 비어 대결이 막혀도 신뢰도 1을 내고 물러날 수 있고, 다시 지목하러 가면 누구를 지목할지 다시 고른다
        mvc.perform(post("/api/games/" + id + "/accusation/retreat"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phase").value("INVESTIGATE"))
                .andExpect(jsonPath("$.credibility").value(4))
                .andExpect(jsonPath("$.confrontPaused").value(true));
        mvc.perform(post("/api/games/" + id + "/accusation/begin"))
                .andExpect(jsonPath("$.phase").value("ACCUSE"))
                .andExpect(jsonPath("$.accusation.confront").doesNotExist())
                .andExpect(jsonPath("$.accusation.lines.length()").value(2))
                .andExpect(jsonPath("$.confrontPaused").value(true));
        // 범인이 아닌 사람을 지목해도 같은 모양의 대결이 시작된다
        act(id, "accuse", "{\"culpritNpcId\":\"han_jaemin\"}")
                .andExpect(jsonPath("$.phase").value("CONFRONT"))
                .andExpect(jsonPath("$.accusation.confront.accusedId").value("han_jaemin"))
                .andExpect(jsonPath("$.accusation.confront.number").value(1))
                .andExpect(jsonPath("$.accusation.confront.total").value(4))
                .andExpect(jsonPath("$.accusation.lines[2].npcId").value("han_jaemin"))
                .andExpect(jsonPath("$.confrontPaused").value(false));
    }

    @Test
    void 규칙_위반과_없는_대상은_오류_코드로_답한다() throws Exception {
        String id = createGame();
        act(id, "investigate", "{\"pointId\":\"vip_suite_bed\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("WRONG_PHASE"));
        mvc.perform(post("/api/games/" + id + "/start"));
        act(id, "move", "{\"roomId\":\"nowhere\"}")
                .andExpect(jsonPath("$.code").value("UNKNOWN_ROOM"));
        act(id, "talk", "{\"npcId\":\"jeong_taeo\",\"suggestion\":\"WEATHER\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("WRONG_TOPIC"));
        act(id, "talk", "{\"npcId\":\"jeong_taeo\",\"clueId\":\"c1_body\"}")
                .andExpect(jsonPath("$.code").value("CLUE_NOT_IN_NOTEBOOK"));
        act(id, "talk", "{\"npcId\":\"ship_doctor\",\"suggestion\":\"ALIBI\"}")
                .andExpect(jsonPath("$.code").value("WRONG_TOPIC"));
        act(id, "talk", "{\"npcId\":\"ship_doctor\",\"suggestion\":\"ADVICE\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.people[?(@.npcId=='ship_doctor')].lines[1].text")
                        .value(org.hamcrest.Matchers.hasItem(org.hamcrest.Matchers.containsString("현장"))));
        // 문장만 보내면 AI 자유 질문(키가 없으면 쓸 수 없다)
        act(id, "talk", "{\"npcId\":\"jeong_taeo\",\"message\":\"어디 계셨습니까?\"}")
                .andExpect(jsonPath("$.code").value("AI_UNAVAILABLE"));
        // 대결 중 증거 없이 말하기도 AI가 있어야 한다. 증거를 내밀며 쓴 말은 탐정의 대사로 남는다
        act(id, "investigate", "{\"pointId\":\"vip_suite_bed\"}");
        mvc.perform(post("/api/games/" + id + "/accusation/begin"));
        act(id, "accuse", "{\"culpritNpcId\":\"han_jaemin\"}");
        act(id, "accusation/talk", "{\"message\":\"당신이 범인이지?\"}")
                .andExpect(jsonPath("$.code").value("AI_UNAVAILABLE"));
        act(id, "rebut", "{\"evidenceId\":\"c1_body\",\"message\":\"이걸 보시오\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accusation.lines[1].text").value("이걸 보시오 (회장의 시신)"))
                .andExpect(jsonPath("$.accusation.lines[0].claim").value(true))
                .andExpect(jsonPath("$.accusation.lines[2].mark").value("MISS"));
        // 끝나지 않은 판은 재도전·진상 보기를 할 수 없다
        mvc.perform(post("/api/games/" + id + "/retry")).andExpect(jsonPath("$.code").value("WRONG_PHASE"));
        mvc.perform(post("/api/games/" + id + "/give-up")).andExpect(jsonPath("$.code").value("WRONG_PHASE"));
        mvc.perform(get("/api/games/nope")).andExpect(status().isNotFound());
        mvc.perform(post("/api/games").contentType(MediaType.APPLICATION_JSON).content("{\"caseId\":\"nope\"}"))
                .andExpect(status().isNotFound());
    }
}
