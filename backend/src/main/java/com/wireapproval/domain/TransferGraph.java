package com.wireapproval.domain;

import java.util.List;

public record TransferGraph(Transfer transfer, List<Gate> gates, List<AuditEvent> events) {
}
