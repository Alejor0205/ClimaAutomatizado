CREATE DATABASE IF NOT EXISTS weather_outfit_db;
USE weather_outfit_db;

CREATE TABLE IF NOT EXISTS weather_queries (
    id INT AUTO_INCREMENT PRIMARY KEY,
    city VARCHAR(100) NOT NULL,
    temperature DECIMAL(5,2) NOT NULL,
    weather_condition VARCHAR(100) NOT NULL,
    recommended_clothes TEXT NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

SHOW TABLES;

INSERT INTO weather_queries (
    city,
    temperature,
    weather_condition,
    recommended_clothes
) VALUES (
    'Bogota',
    12.50,
    'Rain',
    'Usa chaqueta impermeable, pantalon largo y botas.'
);

SELECT * FROM weather_queries;