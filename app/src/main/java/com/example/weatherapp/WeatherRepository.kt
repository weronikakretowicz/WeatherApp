package com.example.weatherapp

import WeatherForecastResponse
import android.util.Log

class WeatherRepository(private val apiService: WeatherApiService) {

    suspend fun getWeather(city: String, apiKey: String, units: String): WeatherResponse {
        return apiService.getCurrentWeather(city, apiKey, units)
    }

    suspend fun getWeatherForecast(city: String, apiKey: String, units: String): WeatherForecastResponse {
        try {
            apiService.getWeatherForecast(city, apiKey, units)
        } catch (e: Exception) {
            Log.e("WeatherRepository", "Nie udało się pobrać danych WR", e)
        }

        return apiService.getWeatherForecast(city, apiKey, units)
    }
}
