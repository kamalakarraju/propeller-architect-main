package com.corplearning.common;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

@Component
public class ExternalDataLoader {

    private final ObjectMapper objectMapper;
    private final RestTemplate restTemplate = new RestTemplate();

    public ExternalDataLoader(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public List<Map<String, Object>> loadRecords(String url, String filePath, String authToken) throws Exception {
        String json = loadJson(url, filePath, authToken);
        if (json == null || json.isBlank()) {
            return List.of();
        }
        return parseRecords(json);
    }

    private String loadJson(String url, String filePath, String authToken) throws Exception {
        if (filePath != null && !filePath.isBlank()) {
            return readLocation(filePath.trim(), authToken);
        }
        if (url != null && !url.isBlank()) {
            return readLocation(url.trim(), authToken);
        }
        return null;
    }

    private String readLocation(String location, String authToken) throws Exception {
        if (location.startsWith("classpath:")) {
            return readClasspath(location.substring("classpath:".length()));
        }
        if (location.startsWith("file:")) {
            return readFromLocation(location.substring(5));
        }
        if (location.startsWith("http://") || location.startsWith("https://")) {
            return loadHttp(location, authToken);
        }
        return readFromLocation(location);
    }

    private String loadHttp(String url, String authToken) {
        HttpHeaders headers = new HttpHeaders();
        if (authToken != null && !authToken.isBlank()) {
            headers.set("Authorization", authToken.startsWith("Bearer ") ? authToken : "Bearer " + authToken);
        }
        ResponseEntity<String> res = restTemplate.exchange(url, HttpMethod.GET,
                new HttpEntity<>(headers), String.class);
        return res.getBody();
    }

    private String readFromLocation(String location) throws Exception {
        Path path = Path.of(location);
        if (Files.exists(path)) {
            return Files.readString(path, StandardCharsets.UTF_8);
        }
        return null;
    }

    private String readClasspath(String resource) throws Exception {
        String normalized = resource.startsWith("/") ? resource.substring(1) : resource;
        try (InputStream in = getClass().getClassLoader().getResourceAsStream(normalized)) {
            if (in == null) {
                return null;
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> parseRecords(String json) throws Exception {
        Object root = objectMapper.readValue(json, Object.class);
        if (root instanceof List) {
            return objectMapper.convertValue(root, new TypeReference<>() {});
        }
        if (root instanceof Map) {
            Map<String, Object> map = (Map<String, Object>) root;
            if (map.containsKey("records")) {
                return objectMapper.convertValue(map.get("records"), new TypeReference<>() {});
            }
            if (map.containsKey("employees")) {
                return objectMapper.convertValue(map.get("employees"), new TypeReference<>() {});
            }
        }
        throw new IllegalArgumentException("JSON must be an array or object with 'records' / 'employees'");
    }
}
