package com.weather.outfit_assistant.dto;

import java.util.List;

public class WeatherResponse {

    private String city;
    private Double temperature;
    private String condition;
    private Double windSpeed;
    private String baseRecommendation;
    private String aiMessage;
    private String styleSummary;
    private List<String> extraTips;
    private String source;
    private String timestamp;
    private String generatedBy;

    public WeatherResponse() {
    }

    public WeatherResponse(
            String city,
            Double temperature,
            String condition,
            Double windSpeed,
            String baseRecommendation,
            String aiMessage,
            String styleSummary,
            List<String> extraTips,
            String source,
            String timestamp,
            String generatedBy
    ) {
        this.city = city;
        this.temperature = temperature;
        this.condition = condition;
        this.windSpeed = windSpeed;
        this.baseRecommendation = baseRecommendation;
        this.aiMessage = aiMessage;
        this.styleSummary = styleSummary;
        this.extraTips = extraTips;
        this.source = source;
        this.timestamp = timestamp;
        this.generatedBy = generatedBy;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public Double getTemperature() {
        return temperature;
    }

    public void setTemperature(Double temperature) {
        this.temperature = temperature;
    }

    public String getCondition() {
        return condition;
    }

    public void setCondition(String condition) {
        this.condition = condition;
    }

    public Double getWindSpeed() {
        return windSpeed;
    }

    public void setWindSpeed(Double windSpeed) {
        this.windSpeed = windSpeed;
    }

    public String getBaseRecommendation() {
        return baseRecommendation;
    }

    public void setBaseRecommendation(String baseRecommendation) {
        this.baseRecommendation = baseRecommendation;
    }

    public String getAiMessage() {
        return aiMessage;
    }

    public void setAiMessage(String aiMessage) {
        this.aiMessage = aiMessage;
    }

    public String getStyleSummary() {
        return styleSummary;
    }

    public void setStyleSummary(String styleSummary) {
        this.styleSummary = styleSummary;
    }

    public List<String> getExtraTips() {
        return extraTips;
    }

    public void setExtraTips(List<String> extraTips) {
        this.extraTips = extraTips;
    }

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    public String getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(String timestamp) {
        this.timestamp = timestamp;
    }

    public String getGeneratedBy() {
        return generatedBy;
    }

    public void setGeneratedBy(String generatedBy) {
        this.generatedBy = generatedBy;
    }
}
