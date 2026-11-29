package com.wireapproval.features.transfers.v1.worker;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.wireapproval.shared.domain.GateType;
import com.wireapproval.shared.domain.Role;

import java.util.Map;

public class CreateGateTokenHandler implements RequestHandler<Map<String, Object>, Map<String, Object>> {
    @Override
    public Map<String, Object> handleRequest(Map<String, Object> input, Context context) {
        String transferId = Inputs.required(input, "transferId");
        WorkerRuntime.workflow().openGate(
                transferId,
                GateType.valueOf(Inputs.required(input, "gateType")),
                Inputs.required(input, "slot"),
                Role.valueOf(Inputs.required(input, "requiredRole")),
                Inputs.required(input, "taskToken"));
        return Map.of("transferId", transferId, "gateOpened", true);
    }
}
