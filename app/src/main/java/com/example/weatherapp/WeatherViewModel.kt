package com.example.weatherapp

import WeatherForecastResponse
import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.Locale

class WeatherViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: WeatherRepository

    init {
        val apiService = Retrofit.Builder()
            .baseUrl("https://api.openweathermap.org/")
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(WeatherApiService::class.java)

        repository = WeatherRepository(apiService)
    }

    val weatherData = MutableLiveData<WeatherResponse>()
    val weatherForecast = MutableLiveData<WeatherForecastResponse>()

    fun fetchWeather(city: String, apiKey: String, units: String, onWeatherUpdated: (WeatherResponse) -> Unit) {
        viewModelScope.launch {
            val data = repository.getWeather(city, apiKey, units)
            weatherData.postValue(data)
            onWeatherUpdated(data)
        }
    }

    fun fetchWeatherForecast(city: String, apiKey: String, units: String, onWeatherUpdated: (WeatherForecastResponse) -> Unit) {
        viewModelScope.launch {
            try {
                val data = repository.getWeatherForecast(city, apiKey, units)
                weatherForecast.postValue(data)
                onWeatherUpdated(data)
            } catch (e: Exception) {
                Log.e("WeatherViewModel", "Nie udało się pobrać danych", e)
            }
        }
    }
}
