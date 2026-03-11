package com.weather.outfit_assistant.service;

import com.weather.outfit_assistant.dto.WeatherRequest;
import com.weather.outfit_assistant.dto.WeatherResponse;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

@Service
public class WeatherService {

    private final RestTemplate restTemplate;

    public WeatherService(RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    public WeatherResponse getRecommendation(WeatherRequest request) {
        String n8nUrl = "http://localhost:5678/webhook/weather-recommendation";

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        HttpEntity<WeatherRequest> entity = new HttpEntity<>(request, headers);

        ResponseEntity<Map> response = restTemplate.exchange(
                n8nUrl,
                HttpMethod.POST,
                entity,
                Map.class
        );

        Map<String, Object> body = response.getBody();

        WeatherResponse result = new WeatherResponse();
        result.setCity((String) body.get("city"));

        Object temperatureObj = body.get("temperature");
        if (temperatureObj instanceof Number) {
            result.setTemperature(((Number) temperatureObj).doubleValue());
        }

        result.setCondition((String) body.get("condition"));
        result.setRecommendation((String) body.get("recommendation"));

        return result;
    }
}