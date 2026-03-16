async function getRecommendation() {
  const city = document.getElementById("cityInput").value.trim();
  const resultDiv = document.getElementById("result");

  resultDiv.innerHTML = "<p>Consultando clima...</p>";

  if (!city) {
    resultDiv.innerHTML = "<p style=\"color:#b91c1c;\">Debes ingresar una ciudad.</p>";
    return;
  }

  try {
    const response = await fetch("http://localhost:8080/api/weather/recommendation", {
      method: "POST",
      headers: {
        "Content-Type": "application/json"
      },
      body: JSON.stringify({
        city: city
      })
    });

    if (!response.ok) {
      throw new Error(`Error HTTP: ${response.status}`);
    }

    const rawData = await response.json();
    console.log("Backend raw JSON:", rawData);

    const data = normalizePayload(rawData);
    console.log("Frontend normalized payload:", data);

    if (!data || typeof data !== "object") {
      throw new Error("Estructura JSON no valida desde backend");
    }

    const tips = Array.isArray(data.extraTips) ? data.extraTips : [];

    const tipsHtml = tips.length
      ? `<ul>${tips.map((tip) => `<li>${escapeHtml(String(tip))}</li>`).join("")}</ul>`
      : "<p>Sin consejos adicionales.</p>";

    const temperatureText = data.temperature !== null && data.temperature !== undefined
      ? `${Number(data.temperature).toFixed(1)} °C`
      : "No disponible";

    const windSpeedText = data.windSpeed !== null && data.windSpeed !== undefined
      ? `${Number(data.windSpeed).toFixed(1)} m/s`
      : "No disponible";

    resultDiv.innerHTML = `
      <h3>${escapeHtml(data.city || city)}</h3>
      <p><strong>Temperatura:</strong> ${temperatureText}</p>
      <p><strong>Condicion:</strong> ${escapeHtml(data.condition || "No disponible")}</p>
      <p><strong>Viento:</strong> ${windSpeedText}</p>
      <p><strong>Recomendacion base:</strong> ${escapeHtml(data.baseRecommendation || "No disponible")}</p>
      <p><strong>Mensaje IA:</strong> ${escapeHtml(data.aiMessage || "No disponible")}</p>
      <p><strong>Resumen de estilo:</strong> ${escapeHtml(data.styleSummary || "No disponible")}</p>
      <p><strong>Consejos adicionales:</strong></p>
      ${tipsHtml}
      <p><strong>Fuente:</strong> ${escapeHtml(data.source || "No disponible")}</p>
      <p><strong>Timestamp:</strong> ${escapeHtml(data.timestamp || "No disponible")}</p>
      <p><strong>Generado por:</strong> ${escapeHtml(data.generatedBy || "No disponible")}</p>
    `;
  } catch (error) {
    console.error("Error al consultar la recomendacion:", error);
    resultDiv.innerHTML = "<p style=\"color:#b91c1c;\">No se pudo obtener la recomendacion. Revisa backend y n8n.</p>";
  }
}

function escapeHtml(value) {
  return value
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/\"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

function normalizePayload(payload) {
  if (Array.isArray(payload)) {
    return payload.length > 0 ? payload[0] : null;
  }

  if (payload && typeof payload === "object" && payload.data) {
    if (Array.isArray(payload.data)) {
      return payload.data.length > 0 ? payload.data[0] : null;
    }
    if (typeof payload.data === "object") {
      return payload.data;
    }
  }

  return payload;
}
