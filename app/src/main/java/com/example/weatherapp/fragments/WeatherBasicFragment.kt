package com.example.weatherapp.fragments

import android.content.Context
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.annotation.MainThread
import androidx.fragment.app.Fragment
import androidx.lifecycle.Observer
import androidx.lifecycle.ViewModelProvider
import com.example.weatherapp.Constants
import com.example.weatherapp.WeatherViewModel
import com.example.weatherapp.databinding.WeatherBasicFragmentBinding
import java.util.Locale

class WeatherBasicFragment : Fragment() {
    private lateinit var binding: WeatherBasicFragmentBinding
    private lateinit var viewModel: WeatherViewModel

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = WeatherBasicFragmentBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        viewModel = ViewModelProvider(requireActivity())[WeatherViewModel::class.java]

        viewModel.weatherData.observe(viewLifecycleOwner, Observer { weather ->
            val tempUnit = getSavedTemperatureUnitPreference(requireContext())
            val windUnit = getSavedWindUnitPreference(requireContext())
            val windSpeed: Double

            if (tempUnit == "metric") {
//                ściągnęło nam odpowiednią temperaturę dla metryki
//                chcemy sprawdzić czy jest km/h czy m/s w windUnit, jeśli km/h to musi być konwersja bo ściągnęło nam m/s dla metric
                if (windUnit == "km/h") {
                    windSpeed = weather.wind.speed * 3.6
                } else {
                    windSpeed = weather.wind.speed
                }
            } else {
//                ściągnęło nam odpowiednią temperaturę dla metryki
//                chcemy sprawdzić czy jest km/h czy m/s w windUnit, jeśli m/s to musi być konwersja bo ściągnęło nam km/h dla metric
                if (windUnit == "m/s") {
                    windSpeed = weather.wind.speed / 3.6
                } else {
                    windSpeed = weather.wind.speed.toDouble()
                }
            }

            binding.textViewTemperature.text =
                String.format(
                    Locale.US,
                    "%.2f %s",
                    weather.main.temp,
                    if (tempUnit == "metric") "°C" else "°F"
                )
            binding.textViewCoordinates.text =
                String.format(Locale.US, "%.2f, %.2f", weather.coord.lat, weather.coord.lon)
            binding.textViewWind.text =
                String.format(Locale.US, "%.2f %s, %d°", windSpeed, windUnit, weather.wind.deg)
            binding.textViewPressure.text = "${weather.main.pressure} hPa"
            binding.textViewHumidity.text = "${weather.main.humidity}%"
            binding.textViewVisibility.text = "${weather.visibility} m"

        })
    }

    private fun getSavedWindUnitPreference(context: Context): String {
        val sharedPref = context.getSharedPreferences("weather_prefs", Context.MODE_PRIVATE)
        return sharedPref.getString("WIND_SPEED", "m/s") ?: "m/s"

    }

    private fun getSavedTemperatureUnitPreference(context: Context): String {
        val sharedPref = context.getSharedPreferences("weather_prefs", Context.MODE_PRIVATE)
        return sharedPref.getString("UNITS", "metric") ?: "metric"
    }

    fun updateUnits(tempUnit: String, windUnit: String) {
        val weather = viewModel.weatherData.value ?: return
        val lastCharTemp = binding.textViewTemperature.text.toString().takeLast(1)
        val oldTempUnit = if (lastCharTemp == "C") "metric" else "imperial"
        val oldWindUnit = if (binding.textViewWind.text.toString().contains("km/h")) "km/h" else "m/s"

        var newWindSpeed = weather.wind.speed
        var newTemp = weather.main.temp
        if (oldTempUnit == "metric" && tempUnit == "imperial") {
            newTemp *= 9/5 + 32
        } else if (oldTempUnit == "imperial" && tempUnit == "metric") {
            newTemp = (newTemp - 32) * 5/9
        }

        if (oldWindUnit == "m/s" && windUnit == "km/h") {
            newWindSpeed *= 3.6
        } else if (oldWindUnit == "km/h" && windUnit == "m/s") {
            newWindSpeed /= 3.6
        }


        val tempUnitSymbol = if (tempUnit == "metric") "°C" else "°F"
        val windSpeedUnitSymbol = if (windUnit == "m/s") "m/s" else "km/h"

        binding.textViewCoordinates.text = String.format(
            Locale.US,
            "%.2f, %.2f",
            weather.coord.lat,
            weather.coord.lon
        )
        binding.textViewTemperature.text =
            String.format(Locale.US, "%.2f %s", newTemp, tempUnitSymbol)
        binding.textViewPressure.text =
            String.format(Locale.US, "%d hPa", weather.main.pressure)
        binding.textViewHumidity.text =
            String.format(Locale.US, "%d%%", weather.main.humidity)
        binding.textViewWind.text = String.format(
            Locale.US,
            "%.2f %s, %d°",
            newWindSpeed,
            windSpeedUnitSymbol,
            weather.wind.deg
        )
        binding.textViewVisibility.text =
            String.format(Locale.US, "%d m", weather.visibility)
    }

}


