package com.rikkei.logistics.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/incident")
public class SystemConfigController {

    private final Environment environment;

    @Value("${spring.ai.ollama.chat.options.model:N/A}")
    private String ollamaModel;

    @Value("${spring.ai.openai.chat.options.model:N/A}")
    private String openAiModel;

    @Autowired
    public SystemConfigController(Environment environment) {
        this.environment = environment;
    }

    @GetMapping("/config")
    public Map<String, Object> getSystemConfig() {
        Map<String, Object> response = new HashMap<>();
        
        String[] activeProfiles = environment.getActiveProfiles();
        String currentProfile = activeProfiles.length > 0 ? activeProfiles[0] : "local";
        
        String appName = environment.getProperty("spring.application.name", "ai-logistics-incident-reporter");
        
        String activeModel;
        String provider;
        String endpoint;
        
        if ("cloud".equalsIgnoreCase(currentProfile)) {
            activeModel = openAiModel;
            provider = "OpenRouter Aggregator API";
            endpoint = environment.getProperty("spring.ai.openai.base-url");
        } else {
            activeModel = ollamaModel;
            provider = "Ollama Local Instance";
            endpoint = environment.getProperty("spring.ai.ollama.base-url");
        }

        response.put("applicationName", appName);
        response.put("activeProfile", currentProfile);
        response.put("activeModel", activeModel);
        response.put("provider", provider);
        response.put("endpoint", endpoint);
        response.put("status", "UP");

        return response;
    }
}
