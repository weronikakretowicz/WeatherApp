package com.example.weatherapp

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.NavUtils
import com.example.weatherapp.databinding.SettingsActivityBinding
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.File
import java.io.FileReader
import java.io.FileWriter


class SettingsActivity : AppCompatActivity() {
    private lateinit var binding: SettingsActivityBinding
    private val unitsKey = "UNITS"
    private val windSpeedKey = "WIND_SPEED"

    private val defaultUnits = "metric"
    private val defaultWindSpeed = "m/s"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = SettingsActivityBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.leftArrow.setOnClickListener {
            NavUtils.navigateUpFromSameTask(this)
        }

        binding.buttonChangeTemperatureUnit.setOnClickListener {
            showTemperatureUnitDialog()
        }

        binding.buttonChangeWindSpeedUnit.setOnClickListener {
            showWindSpeedUnitDialog()
        }

        binding.buttonManageFavourites.setOnClickListener {
            showManageFavouritesDialog()
        }

        binding.buttonClearAllFavourites.setOnClickListener {
            clearFavouriteLocations()
        }
    }

    private fun showTemperatureUnitDialog() {
        val units = arrayOf("Metric (°C)", "Imperial (°F)")
        val currentUnit = getSavedUnitPreference()
        val selectedUnit = if (currentUnit == "metric") 0 else 1

        val builder = AlertDialog.Builder(this)
        builder.setTitle("Select Temperature Unit")
            .setSingleChoiceItems(units, selectedUnit) { dialog, which ->
                val newUnit = if (which == 0) "metric" else "imperial"
                saveUnitPreference(newUnit)
                dialog.dismiss()
                Toast.makeText(
                    this,
                    "Temperature unit changed to ${units[which]}",
                    Toast.LENGTH_SHORT
                ).show()
            }
            .setNegativeButton("Cancel") { dialog, _ -> dialog.dismiss() }
        builder.create().show()
    }

    private fun showWindSpeedUnitDialog() {
        val windSpeeds = arrayOf("m/s", "km/h")
        val currentSpeedUnit = getSavedWindSpeedPreference()
        val selectedSpeedUnit = if (currentSpeedUnit == "m/s") 0 else 1

        val builder = AlertDialog.Builder(this)
        builder.setTitle("Select Wind Speed Unit")
            .setSingleChoiceItems(windSpeeds, selectedSpeedUnit) { dialog, which ->
                val newSpeedUnit = if (which == 0) "m/s" else "km/h"
                saveWindSpeedPreference(newSpeedUnit)
                dialog.dismiss()
                Toast.makeText(this, "Wind speed unit changed to ${windSpeeds[which]}", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel") { dialog, _ -> dialog.dismiss() }
        builder.create().show()
    }

    private fun showManageFavouritesDialog() {
        val favouriteLocations = loadFavouriteLocations().toTypedArray()

        if (favouriteLocations.isEmpty()) {
            Toast.makeText(this, "No favourite locations available.", Toast.LENGTH_SHORT).show()
            return
        }

        val builder = AlertDialog.Builder(this)
        builder.setTitle("Manage Favourite Locations")
        builder.setItems(favouriteLocations) { dialog, which ->
            val selectedLocation = favouriteLocations[which]
            showRemoveFavouriteDialog(selectedLocation)
        }

        builder.setNegativeButton("Cancel") { dialog, _ -> dialog.dismiss() }
        builder.show()
    }

    private fun showRemoveFavouriteDialog(location: String) {
        val builder = AlertDialog.Builder(this)
        builder.setTitle("Remove Favourite Location")
            .setMessage("Do you want to remove $location from your favourites?")
            .setPositiveButton("Remove") { dialog, _ ->
                removeFavouriteLocation(location)
                dialog.dismiss()
            }
            .setNegativeButton("Cancel") { dialog, _ -> dialog.dismiss() }
        builder.create().show()
    }

    private fun saveUnitPreference(unit: String) {
        val sharedPref = getSharedPreferences("weather_prefs", Context.MODE_PRIVATE) ?: return
        with(sharedPref.edit()) {
            putString(unitsKey, unit)
            apply()
        }
    }

    private fun getSavedUnitPreference(): String {
        val sharedPref = getSharedPreferences("weather_prefs", Context.MODE_PRIVATE)
        return sharedPref.getString(unitsKey, defaultUnits) ?: defaultUnits
    }

    private fun saveWindSpeedPreference(unit: String) {
        val sharedPref = getSharedPreferences("weather_prefs", Context.MODE_PRIVATE) ?: return
        with(sharedPref.edit()) {
            putString(windSpeedKey, unit)
            apply()
        }
    }

    private fun getSavedWindSpeedPreference(): String {
        val sharedPref = getSharedPreferences("weather_prefs", Context.MODE_PRIVATE)
        return sharedPref.getString(windSpeedKey, defaultWindSpeed) ?: defaultWindSpeed
    }

    private fun loadFavouriteLocations(): MutableList<String> {
        return try {
            val file = File(filesDir, "favourite_locations.json")
            if (file.exists()) {
                FileReader(file).use { reader ->
                    Gson().fromJson(reader, object : TypeToken<MutableList<String>>() {}.type)
                }
            } else {
                mutableListOf()
            }
        } catch (e: Exception) {
            e.printStackTrace()
            mutableListOf()
        }
    }

    private fun saveFavouriteLocations(favouriteLocations: MutableList<String>) {
        try {
            val file = File(filesDir, "favourite_locations.json")
            FileWriter(file).use { writer ->
                Gson().toJson(favouriteLocations, writer)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun clearFavouriteLocations() {
        try {
            val file = File(filesDir, "favourite_locations.json")
            if (file.exists()) {
                file.delete()
                Toast.makeText(this, "Favourite locations cleared.", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "No favourite locations to clear.", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, "Failed to clear favourite locations.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun removeFavouriteLocation(location: String) {
        val favouriteLocations = loadFavouriteLocations()
        if (favouriteLocations.remove(location)) {
            saveFavouriteLocations(favouriteLocations)
            Toast.makeText(this, "$location removed from favourites.", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, "Failed to remove $location from favourites.", Toast.LENGTH_SHORT)
                .show()
        }
    }

}
