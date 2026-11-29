package com.wireapproval.platform.web;

import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@Profile("local")
public class LocalHealthController {
    @GetMapping("/health")
    Map<String, String> health() {
        return Map.of("status", "ok", "profile", "local");
    }
}
