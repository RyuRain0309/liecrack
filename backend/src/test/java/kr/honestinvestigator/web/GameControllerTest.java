package kr.honestinvestigator.web;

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
import tools.jackson.databind.json.JsonMapper;

@SpringBootTest
@AutoConfigureMockMvc
class GameControllerTest {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    MockMvc mvc;

    private String createGame() throws Exception {
        String body = mvc.perform(post("/api/games").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"caseId\":\"case_001\",\"jobId\":\"security_chief\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.phase").value("CASE_INTRO"))
                .andExpect(jsonPath("$.player.jobId").value("security_chief"))
                .andReturn().getResponse().getContentAsString();
        return JSON.readTree(body).get("gameId").asString();
    }

    private String post_(String path, String json) throws Exception {
        return mvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(json))
                .andReturn().getResponse().getContentAsString();
    }

    @Test
    void 사건_목록에는_공개_정보만_있다() throws Exception {
        String body = mvc.perform(get("/api/cases"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].caseId").value("case_001"))
                .andExpect(jsonPath("$[0].playerCount").value(5))
                .andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContain("truth", "clues", "culprit", "solutionPath", "suspects");
    }

    @Test
    void 게임을_만들고_시작해서_행동한다() throws Exception {
        String id = createGame();

        mvc.perform(post("/api/games/" + id + "/start"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phase").value("INVESTIGATE"))
                .andExpect(jsonPath("$.player.interviewLabel").value("동선 확인"))
                .andExpect(jsonPath("$.plan.rooms.length()").value(8))
                .andExpect(jsonPath("$.player.ap").value(3))
                .andExpect(jsonPath("$.plan.currentRoomId").value("lobby"));

        mvc.perform(post("/api/games/" + id + "/move").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roomId\":\"security_office\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.player.ap").value(3)) // 이동은 무료
                .andExpect(jsonPath("$.plan.currentRoomId").value("security_office"));

        mvc.perform(post("/api/games/" + id + "/investigate").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pointId\":\"security_cctv_monitor\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notebook[0].clueId").value("c1_cctv_lobby"));

        mvc.perform(get("/api/games/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.player.ap").value(2));
    }

    @Test
    void 규칙_위반은_400과_사유_코드() throws Exception {
        String id = createGame();
        mvc.perform(post("/api/games/" + id + "/move").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roomId\":\"lobby\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("WRONG_PHASE"));

        post_("/api/games/" + id + "/start", "");
        mvc.perform(post("/api/games/" + id + "/move").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roomId\":\"nowhere\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("UNKNOWN_ROOM"));

        mvc.perform(post("/api/games/" + id + "/move").contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }

    @Test
    void 없는_게임과_사건은_404() throws Exception {
        mvc.perform(get("/api/games/nope"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
        mvc.perform(post("/api/games").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"caseId\":\"case_999\",\"jobId\":\"detective\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/games").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"caseId\":\"case_001\",\"jobId\":\"pilot\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("UNKNOWN_JOB"));
    }

    @Test
    void 리포트를_내면_회의가_열리고_이의_제기와_진행을_할_수_있다() throws Exception {
        String id = createGame();
        post_("/api/games/" + id + "/start", "");
        post_("/api/games/" + id + "/end-turn", "");
        String meeting = mvc.perform(post("/api/games/" + id + "/report").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"clueIds\":[]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phase").value("MEETING"))
                .andExpect(jsonPath("$.challengesLeft").value(2))
                .andReturn().getResponse().getContentAsString();
        assertThat(meeting).doesNotContain("falseVersion", "insiderJobId");

        int entryId = JSON.readTree(meeting).get("reports").get(0).get("clues").get(0).get("entryId").asInt();
        mvc.perform(post("/api/games/" + id + "/challenge").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"entryId\":" + entryId + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.challengesLeft").value(1));

        mvc.perform(post("/api/games/" + id + "/proceed"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phase").value("INVESTIGATE"))
                .andExpect(jsonPath("$.round").value(2));
    }
}
