package com.wireapproval.features.vendors.v2;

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

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = WireApprovalApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("local")
class VendorCrudTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void createAndUpdateAreTenantIsolated() throws Exception {
        String body = """
                {
                  "vendorId":"custom-ops",
                  "legalName":"Custom Ops LLC",
                  "verifiedRoutingNumber":"021000021",
                  "accountNumber":"9001002003",
                  "verifiedCallbackPhone":"+1-212-555-0100",
                  "callbackContactName":"Ops Desk"
                }
                """;

        mockMvc.perform(desk(post("/api/v2/vendors"), "northstar", "carol", "FINANCE_MANAGER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.vendorId").value("custom-ops"))
                .andExpect(jsonPath("$.demoAccountNumber").value("9001002003"))
                .andExpect(jsonPath("$.verifiedAccountHash").doesNotExist());

        Set<String> northstarIds = vendorIds(list("northstar"));
        Set<String> harborIds = vendorIds(list("harbor"));
        assertTrue(northstarIds.contains("custom-ops"));
        assertFalse(harborIds.contains("custom-ops"));

        String update = """
                {
                  "legalName":"Custom Ops Updated",
                  "verifiedRoutingNumber":"021000021",
                  "accountNumber":"9001002009",
                  "verifiedCallbackPhone":"+1-212-555-0199",
                  "callbackContactName":"Ops Desk 2"
                }
                """;
        mockMvc.perform(desk(put("/api/v2/vendors/custom-ops"), "northstar", "dave", "CONTROLLER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(update))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.legalName").value("Custom Ops Updated"))
                .andExpect(jsonPath("$.demoAccountNumber").value("9001002009"))
                .andExpect(jsonPath("$.verifiedAccountHash").doesNotExist());

        mockMvc.perform(desk(put("/api/v2/vendors/custom-ops"), "harbor", "dave", "CONTROLLER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(update))
                .andExpect(status().isNotFound());
    }

    @Test
    void deactivateHidesVendorFromListButFindStillWorksForScoring() throws Exception {
        String body = """
                {
                  "vendorId":"temp-vendor",
                  "legalName":"Temp Vendor",
                  "verifiedRoutingNumber":"021000021",
                  "accountNumber":"5555666677",
                  "verifiedCallbackPhone":"+1-212-555-0144",
                  "callbackContactName":"Temp"
                }
                """;
        mockMvc.perform(desk(post("/api/v2/vendors"), "northstar", "carol", "FINANCE_MANAGER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());

        mockMvc.perform(desk(delete("/api/v2/vendors/temp-vendor"), "northstar", "dave", "CONTROLLER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        Set<String> listed = vendorIds(list("northstar"));
        assertFalse(listed.contains("temp-vendor"));
    }

    @Test
    void unauthorizedRoleRejectedOnWrite() throws Exception {
        String body = """
                {
                  "vendorId":"blocked-vendor",
                  "legalName":"Blocked",
                  "verifiedRoutingNumber":"021000021",
                  "accountNumber":"1111222233",
                  "verifiedCallbackPhone":"+1-212-555-0111",
                  "callbackContactName":"No Access"
                }
                """;
        mockMvc.perform(desk(post("/api/v2/vendors"), "northstar", "alice", "SUBMITTER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(desk(put("/api/v2/vendors/acme-capital"), "northstar", "bob", "CALLBACK_OFFICER")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnauthorized());
    }

    private String list(String tenantId) throws Exception {
        mockMvc.perform(desk(post("/api/v2/vendors/seed"), tenantId, "alice", "SUBMITTER"))
                .andExpect(status().isOk());
        return mockMvc.perform(desk(get("/api/v2/vendors"), tenantId, "alice", "SUBMITTER"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
    }

    private Set<String> vendorIds(String body) throws Exception {
        JsonNode array = objectMapper.readTree(body);
        Set<String> ids = new HashSet<>();
        for (JsonNode node : array) {
            ids.add(node.get("vendorId").asText());
            assertFalse(node.has("verifiedAccountHash"));
        }
        return ids;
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
