
CREATE DATABASE IF NOT EXISTS weather_outfit_db;

USE weather_outfit_db;

CREATE TABLE weather_queries (
    id INT AUTO_INCREMENT PRIMARY KEY,
    city VARCHAR(100) NOT NULL,
    temperature DECIMAL(5,2) NOT NULL,
    weather_condition VARCHAR(50) NOT NULL,
    wind_speed DECIMAL(5,2),
    base_recommendation TEXT,
    ai_message TEXT NOT NULL,
    style_summary TEXT,
    extra_tips JSON,
    source VARCHAR(50),
    generated_by VARCHAR(50),
    weather_timestamp DATETIME,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);