package com.wireapproval.features.vendors.v2;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wireapproval.platform.runtime.WireApprovalApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = WireApprovalApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("local")
class VendorTenantIsolationTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void northstarExcludesHarborCustodyAndHarborIncludesIt() throws Exception {
        mockMvc.perform(desk(post("/api/v2/vendors/seed"), "northstar"))
                .andExpect(status().isOk());
        mockMvc.perform(desk(post("/api/v2/vendors/seed"), "harbor"))
                .andExpect(status().isOk());

        Set<String> northstarIds = vendorIds(list("northstar"));
        Set<String> harborIds = vendorIds(list("harbor"));

        assertTrue(northstarIds.contains("acme-capital"));
        assertTrue(northstarIds.contains("northstar-fund"));
        assertTrue(northstarIds.contains("summit-legal"));
        assertFalse(northstarIds.contains("harbor-custody"));

        assertTrue(harborIds.contains("harbor-custody"));
        assertFalse(harborIds.contains("acme-capital"));
    }

    @Test
    void seedIsIdempotentPerTenant() throws Exception {
        String first = mockMvc.perform(desk(post("/api/v2/vendors/seed"), "northstar"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String second = mockMvc.perform(desk(post("/api/v2/vendors/seed"), "northstar"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertEquals(vendorIds(first), vendorIds(second));
        assertEquals(3, vendorIds(first).size());
    }

    private String list(String tenantId) throws Exception {
        return mockMvc.perform(desk(get("/api/v2/vendors"), tenantId))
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
        }
        return ids;
    }

    private static MockHttpServletRequestBuilder desk(MockHttpServletRequestBuilder builder, String tenantId) {
        return builder
                .header("X-Tenant-Id", tenantId)
                .header("X-User-Id", "alice")
                .header("X-User-Role", "SUBMITTER");
    }
}
