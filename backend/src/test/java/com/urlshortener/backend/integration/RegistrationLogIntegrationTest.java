package com.urlshortener.backend.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.jayway.jsonpath.JsonPath;
import com.urlshortener.backend.infrastructure.persistence.SpringDataUrlRepository;
import com.urlshortener.backend.infrastructure.persistence.SpringDataUserRepository;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

/** 追查同一個 IP 的其他帳號時，runbook 靠這行 log 的欄位名稱：改名或刪掉，註冊仍然正常，只有這裡會紅。 */
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
public class RegistrationLogIntegrationTest extends IntegrationTestBase {

    private static final String EMAIL = "log-test@example.com";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    SpringDataUrlRepository urlRepo;

    @Autowired
    SpringDataUserRepository userRepo;

    // 不要在這裡註冊帳號：CapturedOutput 也會收到 setUp 的輸出，行數會多一行
    @BeforeEach
    void setUp() {
        urlRepo.deleteAll(); // urls 有 user_id 外鍵，必須先刪
        userRepo.deleteAll();
    }

    @Test
    void register_shouldLogNewUserIdWithRequestId_withoutEmail(CapturedOutput output) throws Exception {
        MvcResult result = register().andExpect(status().isCreated()).andReturn();
        Number userId = JsonPath.read(result.getResponse().getContentAsString(), "$.id");
        String requestId = result.getResponse().getHeader("X-Request-ID");

        List<String> lines = registeredLines(output);
        assertThat(lines).hasSize(1);

        // 從 newUserId 查到 requestId，才能對到 nginx log 的 rid= 取得 IP
        JsonNode line = new ObjectMapper().readTree(lines.getFirst());
        assertThat(line.path("level").asText()).isEqualTo("INFO");
        assertThat(line.path("newUserId").asLong()).isEqualTo(userId.longValue());
        assertThat(line.path("requestId").asText()).isEqualTo(requestId);

        // 檢查整份輸出，不只這一行
        assertThat(output.getOut()).doesNotContain(EMAIL);
    }

    @Test
    void register_shouldNotLogAgain_whenEmailIsTaken(CapturedOutput output) throws Exception {
        register().andExpect(status().isCreated());
        register().andExpect(status().isConflict());

        assertThat(registeredLines(output)).hasSize(1); // 第一次註冊留下的
    }

    private ResultActions register() throws Exception {
        return mockMvc.perform(post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"" + EMAIL + "\",\"password\":\"correct-horse-battery\"}"));
    }

    private static List<String> registeredLines(CapturedOutput output) {
        return output.getOut()
                .lines()
                .filter(line -> line.contains("Account registered"))
                .toList();
    }
}
