const BACKEND_BASE_URL = window.BACKEND_BASE_URL || "http://localhost:8081";

const weatherForm = document.getElementById("weatherForm");
const cityInput = document.getElementById("cityInput");
const searchButton = document.getElementById("searchButton");
const statusMessage = document.getElementById("statusMessage");
const resultCard = document.getElementById("resultCard");

const cityName = document.getElementById("cityName");
const resultTimestamp = document.getElementById("resultTimestamp");
const temperatureValue = document.getElementById("temperatureValue");
const conditionValue = document.getElementById("conditionValue");
const windValue = document.getElementById("windValue");
const baseRecommendationText = document.getElementById("baseRecommendationText");
const aiMessageText = document.getElementById("aiMessageText");
const styleSummaryText = document.getElementById("styleSummaryText");
const extraTipsList = document.getElementById("extraTipsList");
const sourceValue = document.getElementById("sourceValue");
const generatedByValue = document.getElementById("generatedByValue");

weatherForm.addEventListener("submit", async (event) => {
  event.preventDefault();
  await getRecommendation();
});

async function getRecommendation() {
  const city = cityInput.value.trim();

  if (!city) {
    setStatus("error", "Debes ingresar una ciudad para consultar recomendaciones.");
    cityInput.focus();
    return;
  }

  setLoadingState(true);
  setStatus("loading", "Consultando clima y recomendaciones...");

  try {
    const response = await fetch(`${BACKEND_BASE_URL}/api/weather/recommendation`, {
      method: "POST",
      headers: {
        "Content-Type": "application/json"
      },
      body: JSON.stringify({ city })
    });

    if (!response.ok) {
      throw new Error(`Error HTTP: ${response.status}`);
    }

    const rawData = await response.json();
    console.log("Backend raw JSON:", rawData);

    const normalizedData = normalizePayload(rawData);
    console.log("Frontend normalized payload:", normalizedData);

    if (!normalizedData || typeof normalizedData !== "object") {
      throw new Error("Estructura JSON no valida desde backend");
    }

    renderResult(normalizedData, city);
    setStatus("success", `Resultado actualizado para ${city}.`);
  } catch (error) {
    console.error("Error al consultar la recomendacion:", error);
    setStatus("error", "No se pudo obtener la recomendacion. Verifica backend y n8n.");
  } finally {
    setLoadingState(false);
  }
}

function renderResult(data, fallbackCity) {
  const city = safeText(data.city) || fallbackCity;
  const condition = safeText(data.condition) || "No disponible";
  const baseRecommendation = safeText(data.baseRecommendation) || "No disponible";
  const aiMessage = safeText(data.aiMessage) || "No disponible";
  const styleSummary = safeText(data.styleSummary) || "No disponible";
  const source = safeText(data.source) || "No disponible";
  const generatedBy = safeText(data.generatedBy) || "No disponible";
  const timestamp = safeText(data.timestamp) || "No disponible";

  cityName.textContent = city;
  resultTimestamp.textContent = `Timestamp: ${timestamp}`;
  temperatureValue.textContent = formatNumber(data.temperature, " °C");
  conditionValue.textContent = condition;
  windValue.textContent = formatNumber(data.windSpeed, " m/s");
  baseRecommendationText.textContent = baseRecommendation;
  aiMessageText.textContent = aiMessage;
  styleSummaryText.textContent = styleSummary;
  sourceValue.textContent = source;
  generatedByValue.textContent = generatedBy;

  renderTips(data.extraTips);
  resultCard.classList.remove("is-hidden");
}

function renderTips(extraTips) {
  const tips = Array.isArray(extraTips)
    ? extraTips.map((item) => safeText(item)).filter((item) => item.length > 0)
    : [];

  extraTipsList.innerHTML = "";

  if (tips.length === 0) {
    const item = document.createElement("li");
    item.className = "tip-item muted";
    item.textContent = "Sin consejos adicionales.";
    extraTipsList.appendChild(item);
    return;
  }

  tips.forEach((tip) => {
    const item = document.createElement("li");
    item.className = "tip-item";
    item.textContent = tip;
    extraTipsList.appendChild(item);
  });
}

function setLoadingState(isLoading) {
  searchButton.disabled = isLoading;
  searchButton.textContent = isLoading ? "Consultando..." : "Consultar";
}

function setStatus(type, message) {
  statusMessage.className = "status-message";
  if (type) {
    statusMessage.classList.add(type);
  }
  statusMessage.textContent = message;
}

function formatNumber(value, suffix) {
  const parsed = Number(value);
  if (!Number.isFinite(parsed)) {
    return "No disponible";
  }
  return `${parsed.toFixed(1)}${suffix}`;
}

function safeText(value) {
  if (value === null || value === undefined) {
    return "";
  }
  return String(value).trim();
}

function normalizePayload(payload) {
  if (!payload) {
    return null;
  }

  if (Array.isArray(payload)) {
    return payload.length > 0 ? normalizePayload(payload[0]) : null;
  }

  if (typeof payload === "object") {
    const nestedKeys = ["data", "payload", "result", "output", "response", "item"];
    for (const key of nestedKeys) {
      if (Object.prototype.hasOwnProperty.call(payload, key) && payload[key] != null) {
        return normalizePayload(payload[key]);
      }
    }
  }

  return payload;
}
