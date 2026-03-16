async function getRecommendation() {
  const city = document.getElementById("cityInput").value;
  const resultDiv = document.getElementById("result");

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

    const data = await response.json();

    resultDiv.innerHTML = `
      <h3>${data.city}</h3>
      <p>Temperatura: ${data.temperature} °C</p>
      <p>Condición: ${data.condition}</p>
      <p><b>${data.recommendation}</b></p>
    `;
  } catch (error) {
    console.error("Error al consultar la recomendación:", error);
    resultDiv.innerHTML = `<p style="color:red;">No se pudo obtener la recomendación. Revisa backend y n8n.</p>`;
  }
}