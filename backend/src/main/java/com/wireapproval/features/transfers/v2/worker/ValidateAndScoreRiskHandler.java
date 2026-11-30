package com.wireapproval.features.transfers.v2.worker;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;

import java.util.Map;

public class ValidateAndScoreRiskHandler implements RequestHandler<Map<String, Object>, Map<String, Object>> {
    @Override
    public Map<String, Object> handleRequest(Map<String, Object> input, Context context) {
        return WorkerRuntime.workflow().scoreAndScreen(Inputs.required(input, "transferId"));
    }
}
