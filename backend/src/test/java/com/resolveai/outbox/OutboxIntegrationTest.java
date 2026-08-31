package com.resolveai.outbox;

import com.resolveai.support.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
class OutboxIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private OutboxService outboxService;

    @Test
    void internalOutboxRequiresServiceToken() throws Exception {
        mockMvc.perform(get("/internal/outbox/pending"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void claimAndAckFlowWorksWithServiceToken() throws Exception {
        OutboxEvent event = outboxService.enqueue("TEST_EVENT", "Ticket", UUID.randomUUID(),
                Map.of("test", true));

        mockMvc.perform(get("/internal/outbox/pending")
                        .header("X-Service-Token", "test-internal-service-token"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].eventType").value("TEST_EVENT"));

        mockMvc.perform(post("/internal/outbox/" + event.getId() + "/claim")
                        .header("X-Service-Token", "test-internal-service-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"claimedBy\":\"notification-service\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLAIMED"));

        mockMvc.perform(post("/internal/outbox/" + event.getId() + "/ack")
                        .header("X-Service-Token", "test-internal-service-token"))
                .andExpect(status().isOk());
    }
}
