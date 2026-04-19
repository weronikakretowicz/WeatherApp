package com.example.weatherapp

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class WeatherForecastAdapter : ListAdapter<WeatherForecastResponse.Forecast, WeatherForecastAdapter.ForecastViewHolder>(ForecastDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ForecastViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_future_weather, parent, false)
        return ForecastViewHolder(view)
    }

    override fun onBindViewHolder(holder: ForecastViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class ForecastViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val dateTextView: TextView = itemView.findViewById(R.id.textViewDate)
        private val tempTextView: TextView = itemView.findViewById(R.id.textViewTemperature)
        private val weatherIconImageView: ImageView = itemView.findViewById(R.id.imageViewWeatherIcon)

        fun bind(forecast: WeatherForecastResponse.Forecast) {
            dateTextView.text = SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(forecast.dt * 1000))
            tempTextView.text = String.format(Locale.US, "%.2f°C", forecast.main.temp)
            weatherIconImageView.setImageResource(getWeatherIconResource(forecast.weather[0].icon))
        }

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
    }

    class ForecastDiffCallback : DiffUtil.ItemCallback<WeatherForecastResponse.Forecast>() {
        override fun areItemsTheSame(oldItem: WeatherForecastResponse.Forecast, newItem: WeatherForecastResponse.Forecast): Boolean {
            return oldItem.dt == newItem.dt
        }

        override fun areContentsTheSame(oldItem: WeatherForecastResponse.Forecast, newItem: WeatherForecastResponse.Forecast): Boolean {
            return oldItem == newItem
        }
    }
}

