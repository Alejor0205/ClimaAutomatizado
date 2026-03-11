package com.weather.outfit_assistant.controller;

import com.weather.outfit_assistant.dto.WeatherRequest;
import com.weather.outfit_assistant.dto.WeatherResponse;
import com.weather.outfit_assistant.service.WeatherService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/weather")
@CrossOrigin(origins = "*")
public class WeatherController {

    private final WeatherService weatherService;

    public WeatherController(WeatherService weatherService) {
        this.weatherService = weatherService;
    }

    @PostMapping("/recommendation")
    public ResponseEntity<WeatherResponse> getRecommendation(@RequestBody WeatherRequest request) {
        WeatherResponse response = weatherService.getRecommendation(request);
        return ResponseEntity.ok(response);
    }
}w