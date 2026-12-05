package com.wireapproval.features.transfers.v2;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wireapproval.platform.runtime.WireApprovalApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = WireApprovalApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("local")
class TransfersV2IntegrationTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private TransfersSliceConfig sliceConfig;

    @Test
    void localProfileRunsCallbackAndParallelApprovalWithVerifiedHashChain() throws Exception {
        mockMvc.perform(get("/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"));

        mockMvc.perform(post("/api/v2/vendors/seed")
                        .header("X-Tenant-Id", "northstar")
                        .header("X-User-Id", "alice")
                        .header("X-User-Role", "SUBMITTER"))
                .andExpect(status().isOk());

        String idempotencyKey = UUID.randomUUID().toString();
        String payload = """
                {
                  "vendorId": "acme-capital",
                  "vendorName": "Acme Capital LP",
                  "amount": "150000.00",
                  "currency": "USD",
                  "routingNumber": "021000021",
                  "accountNumber": "1002003001"
                }
                """;

        String createdBody = mockMvc.perform(post("/api/v2/transfers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Idempotency-Key", idempotencyKey)
                        .header("X-Tenant-Id", "northstar")
                        .header("X-User-Id", "alice")
                        .header("X-User-Role", "SUBMITTER")
                        .content(payload))
                .andExpect(status().isAccepted())
                .andReturn().getResponse().getContentAsString();
        String transferId = objectMapper.readTree(createdBody).get("transferId").asText();

        String duplicateBody = mockMvc.perform(post("/api/v2/transfers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Idempotency-Key", idempotencyKey)
                        .header("X-Tenant-Id", "northstar")
                        .header("X-User-Id", "alice")
                        .header("X-User-Role", "SUBMITTER")
                        .content(payload))
                .andExpect(status().isAccepted())
                .andReturn().getResponse().getContentAsString();
        assertEquals(transferId, objectMapper.readTree(duplicateBody).get("transferId").asText());

        sliceConfig.awaitLocalWorkflowIdle();

        mockMvc.perform(post("/api/v2/transfers/{id}/gates/CALLBACK/PRIMARY/decision", transferId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Tenant-Id", "northstar")
                        .header("X-User-Id", "alice")
                        .header("X-User-Role", "CALLBACK_OFFICER")
                        .content("{\"decision\":\"APPROVE\",\"notes\":\"self approve attempt\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v2/transfers/{id}/gates/CALLBACK/PRIMARY/decision", transferId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Tenant-Id", "northstar")
                        .header("X-User-Id", "bob")
                        .header("X-User-Role", "CALLBACK_OFFICER")
                        .content("{\"decision\":\"APPROVE\",\"notes\":\"Spoke with Jordan Hale\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING_APPROVAL"));

        mockMvc.perform(post("/api/v2/transfers/{id}/gates/APPROVAL/SLOT_1/decision", transferId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Tenant-Id", "northstar")
                        .header("X-User-Id", "dave")
                        .header("X-User-Role", "CONTROLLER")
                        .content("{\"decision\":\"APPROVE\",\"notes\":\"Controller approved\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PENDING_APPROVAL"));

        String releasedBody = mockMvc.perform(post("/api/v2/transfers/{id}/gates/APPROVAL/SLOT_2/decision", transferId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Tenant-Id", "northstar")
                        .header("X-User-Id", "eve")
                        .header("X-User-Role", "VP_FINANCE")
                        .content("{\"decision\":\"APPROVE\",\"notes\":\"VP Finance approved\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        JsonNode released = objectMapper.readTree(releasedBody);
        assertEquals("APPROVED_FOR_RELEASE", released.get("status").asText());
        assertTrue(released.get("hashChainValid").asBoolean());
        assertFalse(releasedBody.contains("taskToken"));
    }
}
