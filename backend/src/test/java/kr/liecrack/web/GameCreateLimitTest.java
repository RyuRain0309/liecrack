package kr.liecrack.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest(properties = {"game.ai.api-key=", "game.ai.baze-api-key=", "game.create-per-minute=2"})
@AutoConfigureMockMvc
class GameCreateLimitTest {

    @Autowired
    MockMvc mvc;

    private MockHttpServletRequestBuilder create(String ip) {
        return post("/api/games").contentType(MediaType.APPLICATION_JSON)
                .header("X-Forwarded-For", ip).content("{\"caseId\":\"case_001\"}");
    }

    @Test
    void 같은_IP가_새_게임을_너무_자주_만들면_429() throws Exception {
        mvc.perform(create("203.0.113.1")).andExpect(status().isCreated());
        mvc.perform(create("203.0.113.1")).andExpect(status().isCreated());
        mvc.perform(create("203.0.113.1"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("RATE_LIMITED"));
        mvc.perform(create("203.0.113.2")).andExpect(status().isCreated());
    }
}
