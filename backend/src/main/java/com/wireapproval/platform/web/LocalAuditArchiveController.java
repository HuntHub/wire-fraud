package com.wireapproval.platform.web;

import com.wireapproval.platform.persistence.WireApprovalRepository;
import com.wireapproval.shared.crypto.HashChainService;
import com.wireapproval.shared.domain.Transfer;
import com.wireapproval.shared.domain.TransferGraph;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Local stand-in for S3 Object Lock audit export proof. Lists stored transfers with hash-chain validity.
 */
@RestController
@Profile("local")
public class LocalAuditArchiveController {
    private final WireApprovalRepository repository;

    public LocalAuditArchiveController(WireApprovalRepository repository) {
        this.repository = repository;
    }

    @GetMapping("/api/local/audit-archive")
    Map<String, Object> archive() {
        List<Map<String, Object>> entries = new ArrayList<>();
        for (Transfer transfer : repository.listTransfers()) {
            TransferGraph graph = repository.loadGraph(transfer.transferId());
            boolean valid = HashChainService.verify(graph.events());
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("transferId", transfer.transferId());
            entry.put("status", transfer.status());
            entry.put("eventCount", graph.events().size());
            entry.put("hashChainValid", valid);
            entry.put("objectLockMode", "GOVERNANCE");
            entry.put("immutable", valid);
            entries.add(entry);
        }
        return Map.of(
                "profile", "local",
                "archiveBucket", "local-audit-archive",
                "entries", entries);
    }
}
