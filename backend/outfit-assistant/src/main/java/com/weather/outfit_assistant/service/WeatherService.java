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
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class WeatherService {

    private static final Logger log = LoggerFactory.getLogger(WeatherService.class);

    private final RestTemplate restTemplate;
    private final String n8nUrl;

    public WeatherService(
            RestTemplate restTemplate,
            @Value("${n8n.webhook.weather-recommendation-url:http://localhost:5678/webhook/weather-recommendation}") String n8nUrl
    ) {
        this.restTemplate = restTemplate;
        this.n8nUrl = n8nUrl;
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

            Map<String, Object> body = extractPayloadMap(rawBody);
            if (body == null) {
                return buildErrorResponse(
                        request,
                        "El servicio de recomendaciones respondio vacio. Intenta nuevamente en unos segundos."
                );
            }

            WeatherResponse result = new WeatherResponse();
            result.setCity(asString(body.get("city")));
            result.setTemperature(asDouble(body.get("temperature")));
            result.setCondition(asString(body.get("condition")));
            result.setWindSpeed(asDouble(body.get("windSpeed")));
            result.setBaseRecommendation(asString(body.get("baseRecommendation")));
            result.setAiMessage(asString(body.get("aiMessage")));
            result.setStyleSummary(asString(body.get("styleSummary")));
            result.setExtraTips(asStringList(body.get("extraTips")));
            result.setSource(asString(body.get("source")));
            result.setTimestamp(asString(body.get("timestamp")));
            result.setGeneratedBy(asString(body.get("generatedBy")));

            log.info("Mapped payload fields for city='{}': {}", request.getCity(), body);
            return result;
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
        if (rawBody == null) {
            return null;
        }

        if (rawBody instanceof Map<?, ?> directMap) {
            if (directMap.containsKey("data")) {
                Object dataNode = directMap.get("data");
                if (dataNode instanceof Map<?, ?> dataMap) {
                    return (Map<String, Object>) dataMap;
                }
                if (dataNode instanceof List<?> dataList) {
                    return firstMapFromList(dataList);
                }
            }
            return (Map<String, Object>) directMap;
        }

        if (rawBody instanceof List<?> rawList) {
            return firstMapFromList(rawList);
        }

        return null;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> firstMapFromList(List<?> values) {
        if (values.isEmpty()) {
            return null;
        }
        Object first = values.get(0);
        if (first instanceof Map<?, ?> mapValue) {
            return (Map<String, Object>) mapValue;
        }
        return null;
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
        return List.of();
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
