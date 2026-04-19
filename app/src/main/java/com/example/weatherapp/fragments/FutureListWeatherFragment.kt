package com.example.weatherapp.fragments

import android.content.Context
import androidx.fragment.app.Fragment
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.lifecycle.Observer
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import aws.smithy.kotlin.runtime.util.toNumber
import com.example.weatherapp.R
import com.example.weatherapp.WeatherForecastAdapter
import com.example.weatherapp.WeatherViewModel
import java.util.Locale
import com.example.weatherapp.databinding.FutureListWeatherFragmentBinding
import java.text.SimpleDateFormat
import java.util.Date


class FutureListWeatherFragment: Fragment()  {
    private lateinit var viewModel: WeatherViewModel
    private lateinit var binding: FutureListWeatherFragmentBinding

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FutureListWeatherFragmentBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        viewModel = ViewModelProvider(requireActivity())[WeatherViewModel::class.java]

        displayPlaceholderForecast()

        viewModel.weatherForecast.observe(viewLifecycleOwner, Observer { forecast ->
            val nextFiveDaysForecast = forecast.list.drop(3)
            displayForecast(calculateDailyAverages(nextFiveDaysForecast))
        })
    }

    private fun displayPlaceholderForecast() {
        val container = binding.forecastContainer
        container.removeAllViews()

        for (i in 1..5) {
            val itemView = LayoutInflater.from(requireContext()).inflate(R.layout.item_future_weather, container, false)

            val dateTextView = itemView.findViewById<TextView>(R.id.textViewDate)
            val tempTextView = itemView.findViewById<TextView>(R.id.textViewTemperature)
            val weatherIconImageView = itemView.findViewById<ImageView>(R.id.imageViewWeatherIcon)

            dateTextView.text = "Loading..."
            tempTextView.text = "--°"
            weatherIconImageView.setImageResource(R.drawable.ic_few_clouds)

            val params = LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1f
            )
            params.setMargins(16, 0, 16, 0) // Dodaje marginesy między elementami


            itemView.layoutParams = params
            container.addView(itemView)
        }
    }

    private fun calculateDailyAverages(forecast: List<WeatherForecastResponse.Forecast>): List<DailyAverage> {
        val dailyAverages = mutableMapOf<String, MutableList<Double>>()
        val dailyIcons = mutableMapOf<String, String>()

        forecast.forEach { forecastItem ->
            val date = SimpleDateFormat("MMM d", Locale.ENGLISH).format(Date(forecastItem.dt * 1000))
            dailyAverages.putIfAbsent(date, mutableListOf())
            dailyAverages[date]?.add(forecastItem.main.temp)
            dailyIcons[date] = forecastItem.weather[0].icon
        }

        return dailyAverages.map { entry ->
            DailyAverage(
                date = entry.key,
                averageTemp = entry.value.average(),
                icon = dailyIcons[entry.key] ?: "unknown"
            )
        }
    }

    private fun displayForecast(dailyAverages: List<DailyAverage>) {
        val container = binding.forecastContainer
        container.removeAllViews()

        dailyAverages.forEach { dailyAverage ->
            val itemView = LayoutInflater.from(requireContext()).inflate(R.layout.item_future_weather, container, false)

            val dateTextView = itemView.findViewById<TextView>(R.id.textViewDate)
            val tempTextView = itemView.findViewById<TextView>(R.id.textViewTemperature)
            val weatherIconImageView = itemView.findViewById<ImageView>(R.id.imageViewWeatherIcon)

            val tempUnit = getSavedTemperatureUnitPreference(requireContext())
            val temp = if (tempUnit == "metric") {
                dailyAverage.averageTemp
            } else {
                dailyAverage.averageTemp * 9 / 5 + 32
            }

            dateTextView.text = dailyAverage.date
            tempTextView.text = String.format(Locale.US,"%.2f %s", temp, if (tempUnit == "metric") "°C" else "°F")
            weatherIconImageView.setImageResource(getWeatherIconResource(dailyAverage.icon))

            container.addView(itemView)
        }
    }

    private fun getSavedTemperatureUnitPreference(context: Context): String {
        val sharedPref = context.getSharedPreferences("weather_prefs", Context.MODE_PRIVATE)
        return sharedPref.getString("UNITS", "metric") ?: "metric"
    }

    data class DailyAverage(
        val date: String,
        val averageTemp: Double,
        val icon: String
    )

    private fun getWeatherIconResource(icon: String): Int {
        return when (icon) {
            "01d" -> R.drawable.ic_clear_sky
            "01n" -> R.drawable.ic_clear_sky
            "02d" -> R.drawable.ic_few_clouds
            "02n" -> R.drawable.ic_few_clouds
            "03d" -> R.drawable.ic_few_clouds
            "03n" -> R.drawable.ic_few_clouds
            "04d" -> R.drawable.ic_few_clouds
            "04n" -> R.drawable.ic_few_clouds
            "09d" -> R.drawable.ic_shower_rain
            "09n" -> R.drawable.ic_shower_rain
            "10d" -> R.drawable.ic_rain
            "10n" -> R.drawable.ic_rain
            "11d" -> R.drawable.ic_lightning_rain
            "11n" -> R.drawable.ic_lightning_rain
            "13d" -> R.drawable.ic_snow
            "13n" -> R.drawable.ic_snow
            "50d" -> R.drawable.ic_mist
            "50n" -> R.drawable.ic_mist
            else -> R.drawable.ic_unknown
        }
    }

    fun updateUnits(tempUnit: String) {
        val oldTempUnit = getSavedTemperatureUnitPreference(requireContext())
        val container = binding.forecastContainer

        for (i in 0 until container.childCount) {
            val itemView = container.getChildAt(i)
            val tempTextView = itemView.findViewById<TextView>(R.id.textViewTemperature)

            val oldTemperature = tempTextView.text.toString().split(" ")[0].toDouble()

            val temperature =
                if (tempUnit == "metric") {
                    if (oldTempUnit == "imperial") (oldTemperature - 32) * 5 / 9 else oldTemperature
                } else {
                    if (oldTempUnit == "metric") (oldTemperature * 9 / 5) + 32 else oldTemperature
                }
            val tempUnitSymbol = if (tempUnit == "metric") "°C" else "°F"

            itemView.findViewById<TextView>(R.id.textViewTemperature).text = String.format(Locale.US, "%.2f %s", temperature, tempUnitSymbol)
        }
    }
}
