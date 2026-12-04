package com.wireapproval.features.transfers.v1;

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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = WireApprovalApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("local")
class TransfersV1MultiTenantIntegrationTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    private static final String PAYLOAD = """
            {
              "vendorId": "acme-capital",
              "vendorName": "Acme Capital LP",
              "amount": "25000.00",
              "currency": "USD",
              "routingNumber": "021000021",
              "accountNumber": "1002003001"
            }
            """;

    @Test
    void tenantsIsolateListAndGet() throws Exception {
        mockMvc.perform(desk(post("/api/v1/vendors/seed"), "northstar", "alice", "SUBMITTER"))
                .andExpect(status().isOk());

        String northstarBody = mockMvc.perform(desk(post("/api/v1/transfers")
                                .contentType(MediaType.APPLICATION_JSON)
                                .header("Idempotency-Key", UUID.randomUUID().toString())
                                .content(PAYLOAD),
                        "northstar",
                        "alice",
                        "SUBMITTER"))
                .andExpect(status().isAccepted())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String northstarTransferId = objectMapper.readTree(northstarBody).get("transferId").asText();

        mockMvc.perform(desk(post("/api/v1/vendors/seed"), "harbor", "alice", "SUBMITTER"))
                .andExpect(status().isOk());

        String harborList = mockMvc.perform(desk(get("/api/v1/transfers"), "harbor", "alice", "SUBMITTER"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        assertEquals("[]", harborList.trim());

        mockMvc.perform(desk(get("/api/v1/transfers/" + northstarTransferId), "harbor", "alice", "SUBMITTER"))
                .andExpect(status().isNotFound());

        JsonNode northstarList = objectMapper.readTree(
                mockMvc.perform(desk(get("/api/v1/transfers"), "northstar", "alice", "SUBMITTER"))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsString());
        assertTrue(northstarList.isArray());
        assertEquals(1, northstarList.size());
        assertEquals(northstarTransferId, northstarList.get(0).get("transferId").asText());
    }

    private static MockHttpServletRequestBuilder desk(
            MockHttpServletRequestBuilder builder,
            String tenantId,
            String userId,
            String role
    ) {
        return builder
                .header("X-Tenant-Id", tenantId)
                .header("X-User-Id", userId)
                .header("X-User-Role", role);
    }
}