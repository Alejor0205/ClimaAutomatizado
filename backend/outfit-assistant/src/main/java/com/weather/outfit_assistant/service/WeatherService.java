package com.weather.outfit_assistant.service;

import com.weather.outfit_assistant.dto.WeatherRequest;
import com.weather.outfit_assistant.dto.WeatherResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.sql.Timestamp;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class WeatherService {

    private static final Logger log = LoggerFactory.getLogger(WeatherService.class);
    private static final DateTimeFormatter DB_TIMESTAMP_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final Pattern JSON_ARRAY_STRING_ITEM_PATTERN = Pattern.compile("\\\"((?:\\\\.|[^\\\"\\\\])*)\\\"");

    private final RestTemplate restTemplate;
    private final JdbcTemplate jdbcTemplate;
    private final String n8nUrl;
    private final int responsePollAttempts;
    private final long responsePollDelayMs;

    public WeatherService(
            RestTemplate restTemplate,
            JdbcTemplate jdbcTemplate,
            @Value("${n8n.webhook.weather-recommendation-url:http://localhost:5678/webhook/weather-recommendation}") String n8nUrl,
            @Value("${n8n.response-poll-attempts:4}") int responsePollAttempts,
            @Value("${n8n.response-poll-delay-ms:1200}") long responsePollDelayMs
    ) {
        this.restTemplate = restTemplate;
        this.jdbcTemplate = jdbcTemplate;
        this.n8nUrl = n8nUrl;
        this.responsePollAttempts = Math.max(responsePollAttempts, 1);
        this.responsePollDelayMs = Math.max(responsePollDelayMs, 0L);
    }

    public WeatherResponse getRecommendation(WeatherRequest request) {
        if (request == null || request.getCity() == null || request.getCity().trim().isEmpty()) {
            WeatherResponse invalidRequest = buildErrorResponse(
                    request,
                    "La ciudad es obligatoria para generar una recomendacion."
            );
            invalidRequest.setCondition("INVALID_REQUEST");
            return invalidRequest;
        }

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);

        HttpEntity<WeatherRequest> entity = new HttpEntity<>(request, headers);

        try {
            ResponseEntity<Object> response = restTemplate.exchange(
                    n8nUrl,
                    HttpMethod.POST,
                    entity,
                    Object.class
            );

            Object rawBody = response.getBody();
            log.info("n8n raw response for city='{}': {}", request.getCity(), rawBody);

            Map<String, Object> payload = extractPayloadMap(rawBody);
            log.info("n8n extracted payload for city='{}': {}", request.getCity(), payload);

            if (hasRequiredContractFields(payload)) {
                return mapPayloadToResponse(payload, request.getCity());
            }

            WeatherResponse dbResponse = waitAndLoadLatestRecommendation(request.getCity());
            if (dbResponse != null) {
                log.info("Using DB fallback response for city='{}' after n8n ACK/partial payload.", request.getCity());
                return dbResponse;
            }

            if (payload != null && !payload.isEmpty()) {
                WeatherResponse partial = mapPayloadToResponse(payload, request.getCity());
                if (partial.getCity() != null || partial.getAiMessage() != null || partial.getBaseRecommendation() != null) {
                    return partial;
                }
            }

            return buildErrorResponse(
                    request,
                    "El servicio de recomendaciones no devolvio datos completos. Verifica el flujo de n8n."
            );
        } catch (HttpClientErrorException.NotFound ex) {
            log.warn("Webhook de n8n no registrado en {}. Detalle: {}", n8nUrl, ex.getMessage());
            return buildErrorResponse(
                    request,
                    "No pudimos obtener la recomendacion porque el webhook de n8n no esta activo o no existe."
            );
        } catch (HttpClientErrorException ex) {
            log.warn("Error HTTP al llamar n8n. Status: {}, body: {}", ex.getStatusCode(), ex.getResponseBodyAsString());
            return buildErrorResponse(
                    request,
                    "El servicio de recomendaciones respondio con error HTTP " + ex.getStatusCode() + "."
            );
        } catch (ResourceAccessException ex) {
            if (isTimeout(ex)) {
                log.warn("Timeout al llamar al webhook de n8n en {}", n8nUrl);
                WeatherResponse dbResponse = waitAndLoadLatestRecommendation(request.getCity());
                if (dbResponse != null) {
                    log.info("Using DB fallback response for city='{}' after timeout.", request.getCity());
                    return dbResponse;
                }
                return buildErrorResponse(
                        request,
                        "La recomendacion esta tardando mas de lo esperado (timeout). Intenta nuevamente."
                );
            }
            if (isConnectionError(ex)) {
                log.warn("No fue posible conectar con n8n en {}. Detalle: {}", n8nUrl, ex.getMessage());
                return buildErrorResponse(
                        request,
                        "No se pudo conectar con el motor de recomendaciones (n8n). Verifica que este encendido."
                );
            }
            log.error("Error de acceso al webhook de n8n: {}", ex.getMessage(), ex);
            return buildErrorResponse(
                    request,
                    "El servicio de recomendaciones no esta disponible temporalmente."
            );
        } catch (RestClientException ex) {
            log.error("Error inesperado consumiendo webhook de n8n: {}", ex.getMessage(), ex);
            return buildErrorResponse(
                    request,
                    "Ocurrio un error al obtener la recomendacion. Intenta nuevamente en unos minutos."
            );
        }
    }

    private WeatherResponse mapPayloadToResponse(Map<String, Object> payload, String requestedCity) {
        WeatherResponse result = new WeatherResponse();
        result.setCity(firstNonBlank(asString(payload.get("city")), requestedCity));
        result.setTemperature(asDouble(payload.get("temperature")));
        result.setCondition(asString(payload.get("condition")));
        result.setWindSpeed(asDouble(payload.get("windSpeed")));
        result.setBaseRecommendation(asString(payload.get("baseRecommendation")));
        result.setAiMessage(asString(payload.get("aiMessage")));
        result.setStyleSummary(asString(payload.get("styleSummary")));
        result.setExtraTips(asStringList(payload.get("extraTips")));
        result.setSource(asString(payload.get("source")));
        result.setTimestamp(asString(payload.get("timestamp")));
        result.setGeneratedBy(asString(payload.get("generatedBy")));
        return result;
    }

    private WeatherResponse buildErrorResponse(WeatherRequest request, String recommendationMessage) {
        WeatherResponse response = new WeatherResponse();
        response.setCity(request != null ? request.getCity() : null);
        response.setTemperature(null);
        response.setCondition("UNAVAILABLE");
        response.setWindSpeed(null);
        response.setBaseRecommendation(recommendationMessage);
        response.setAiMessage(recommendationMessage);
        response.setStyleSummary("No disponible por error de integracion.");
        response.setExtraTips(List.of());
        response.setSource("backend-fallback");
        response.setTimestamp(null);
        response.setGeneratedBy("error-handler");
        return response;
    }

    private String asString(Object value) {
        return value != null ? String.valueOf(value) : null;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> extractPayloadMap(Object rawBody) {
        Object unwrapped = unwrapPayloadNode(rawBody);
        if (unwrapped instanceof Map<?, ?> mapValue) {
            return (Map<String, Object>) mapValue;
        }
        return null;
    }

    private Object unwrapPayloadNode(Object node) {
        if (node == null) {
            return null;
        }

        if (node instanceof List<?> listNode) {
            if (listNode.isEmpty()) {
                return null;
            }
            return unwrapPayloadNode(listNode.get(0));
        }

        if (node instanceof Map<?, ?> mapNode) {
            if (looksLikeContractMap(mapNode)) {
                return mapNode;
            }

            List<String> nestingKeys = List.of("data", "payload", "result", "output", "response", "item");
            for (String key : nestingKeys) {
                if (mapNode.containsKey(key)) {
                    Object nested = unwrapPayloadNode(mapNode.get(key));
                    if (nested != null) {
                        return nested;
                    }
                }
            }

            return mapNode;
        }

        return null;
    }

    private boolean looksLikeContractMap(Map<?, ?> mapNode) {
        return mapNode.containsKey("city")
                || mapNode.containsKey("aiMessage")
                || mapNode.containsKey("baseRecommendation")
                || mapNode.containsKey("styleSummary")
                || mapNode.containsKey("extraTips");
    }

    private boolean hasRequiredContractFields(Map<String, Object> payload) {
        if (payload == null || payload.isEmpty()) {
            return false;
        }

        return isNotBlank(payload.get("city"))
                && payload.containsKey("temperature")
                && isNotBlank(payload.get("condition"))
                && payload.containsKey("windSpeed")
                && isNotBlank(payload.get("baseRecommendation"))
                && isNotBlank(payload.get("aiMessage"))
                && isNotBlank(payload.get("styleSummary"))
                && payload.containsKey("extraTips")
                && isNotBlank(payload.get("source"))
                && isNotBlank(payload.get("timestamp"))
                && isNotBlank(payload.get("generatedBy"));
    }

    private boolean isNotBlank(Object value) {
        if (value == null) {
            return false;
        }
        if (value instanceof String text) {
            return !text.trim().isEmpty();
        }
        return true;
    }

    private Double asDouble(Object value) {
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        if (value instanceof String text) {
            try {
                return Double.parseDouble(text.trim());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private List<String> asStringList(Object value) {
        if (value instanceof List<?> listValue) {
            List<String> output = new ArrayList<>();
            for (Object item : listValue) {
                if (item != null) {
                    output.add(String.valueOf(item));
                }
            }
            return output;
        }

        if (value instanceof String textValue) {
            return parseJsonArrayString(textValue);
        }

        return List.of();
    }

    private List<String> parseJsonArrayString(String jsonArrayText) {
        String normalized = jsonArrayText == null ? "" : jsonArrayText.trim();
        if (!normalized.startsWith("[") || !normalized.endsWith("]")) {
            return List.of();
        }

        List<String> output = new ArrayList<>();
        Matcher matcher = JSON_ARRAY_STRING_ITEM_PATTERN.matcher(normalized);
        while (matcher.find()) {
            String decoded = matcher.group(1)
                    .replace("\\\"", "\"")
                    .replace("\\\\", "\\")
                    .replace("\\n", "\n")
                    .replace("\\t", "\t");
            output.add(decoded);
        }
        return output;
    }

    private WeatherResponse waitAndLoadLatestRecommendation(String city) {
        if (city == null || city.trim().isEmpty()) {
            return null;
        }

        for (int attempt = 1; attempt <= responsePollAttempts; attempt++) {
            WeatherResponse current = loadLatestRecommendationFromDatabase(city);
            if (current != null) {
                return current;
            }

            if (attempt < responsePollAttempts && responsePollDelayMs > 0) {
                try {
                    Thread.sleep(responsePollDelayMs);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    return null;
                }
            }
        }

        return null;
    }

    private WeatherResponse loadLatestRecommendationFromDatabase(String city) {
        String sql = """
                SELECT city,
                       temperature,
                       weather_condition,
                       wind_speed,
                       base_recommendation,
                       ai_message,
                       style_summary,
                       extra_tips,
                       source,
                       generated_by,
                       weather_timestamp
                FROM weather_queries
                WHERE LOWER(city) = LOWER(?)
                ORDER BY COALESCE(weather_timestamp, created_at) DESC, id DESC
                LIMIT 1
                """;

        List<WeatherResponse> rows = jdbcTemplate.query(sql, (rs, rowNum) -> {
            WeatherResponse response = new WeatherResponse();
            response.setCity(rs.getString("city"));
            response.setTemperature(rs.getObject("temperature") != null ? rs.getDouble("temperature") : null);
            response.setCondition(rs.getString("weather_condition"));
            response.setWindSpeed(rs.getObject("wind_speed") != null ? rs.getDouble("wind_speed") : null);
            response.setBaseRecommendation(rs.getString("base_recommendation"));
            response.setAiMessage(rs.getString("ai_message"));
            response.setStyleSummary(rs.getString("style_summary"));
            response.setExtraTips(asStringList(rs.getString("extra_tips")));
            response.setSource(rs.getString("source"));
            response.setGeneratedBy(rs.getString("generated_by"));

            Timestamp weatherTimestamp = rs.getTimestamp("weather_timestamp");
            response.setTimestamp(weatherTimestamp != null
                    ? weatherTimestamp.toLocalDateTime().format(DB_TIMESTAMP_FORMAT)
                    : null);

            return response;
        }, city);

        return rows.isEmpty() ? null : rows.get(0);
    }

    private String firstNonBlank(String preferred, String fallback) {
        if (preferred != null && !preferred.trim().isEmpty()) {
            return preferred;
        }
        return fallback;
    }

    private boolean isTimeout(Throwable throwable) {
        Throwable current = throwable;
        while (current != null) {
            if (current instanceof SocketTimeoutException) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    private boolean isConnectionError(Throwable throwable) {
        Throwable current = throwable;
        while (current != null) {
            if (current instanceof ConnectException) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }
}

