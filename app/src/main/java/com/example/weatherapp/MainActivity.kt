package com.example.weatherapp

import WeatherForecastResponse
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.EditText
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Observer
import androidx.lifecycle.ViewModelProvider
import androidx.viewpager2.widget.ViewPager2
import com.example.weatherapp.databinding.MainActivityBinding
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.tasks.Task
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import com.example.weatherapp.Constants.API_KEY
import com.example.weatherapp.fragments.FutureListWeatherFragment
import com.example.weatherapp.fragments.WeatherBasicFragment
import com.google.android.gms.common.util.DeviceProperties.isTablet
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.navigation.NavigationBarView
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.File
import java.io.FileReader
import java.io.FileWriter


class MainActivity : AppCompatActivity() {
    private lateinit var viewPager: ViewPager2
    private lateinit var pagerAdapter: WeatherPagerAdapter
    private lateinit var binding: MainActivityBinding
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var viewModel: WeatherViewModel
    private lateinit var bottomNavigationView: BottomNavigationView
    private var conditionCode: Int = 0
    private var isTablet: Boolean = false

    private val handler = Handler(Looper.getMainLooper())
    private val updateInterval: Long = TimeUnit.MINUTES.toMillis(15)
    private val updateRunnable = object : Runnable {
        override fun run() {
            val lastUpdate = getLastUpdateTime()
            val currentTime = System.currentTimeMillis()
            val timeSinceLastUpdate = currentTime - lastUpdate

            if (timeSinceLastUpdate >= updateInterval) {
                refreshWeatherData()
                handler.postDelayed(this, updateInterval)
            } else {
                val initialDelay = updateInterval - timeSinceLastUpdate
                handler.postDelayed(this, initialDelay)
            }
        }
    }

    private val settingsActivityResultLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        val tempUnit = getSavedTemperatureUnitPreference()
        val windUnit = getSavedWindUnitPreference()

        updateFavouriteIconWithNewPreferences()
        updateFragmentWithNewPreferences(tempUnit, windUnit)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = MainActivityBinding.inflate(layoutInflater)
        setContentView(binding.root)

        isTablet = resources.configuration.smallestScreenWidthDp >= 600
        setRefreshingForApp()
        initializeViewModel()

        if (isTablet) {
            setupTabletLayout()
        } else {
            setupPhoneLayout()
        }

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        binding.imageViewEdit.setOnClickListener {
            showCityNameDialog()
        }

        binding.imageViewFavourite.setOnClickListener {
            toggleFavouriteLocation()
        }

        if (savedInstanceState != null) {
            val cityName = savedInstanceState.getString("textViewCityName")
            val description = savedInstanceState.getString("textViewDescription")
            conditionCode = savedInstanceState.getInt("conditionCode")

            binding.textViewCityName.text = cityName
            binding.textViewDescription.text = description
            setWeatherIconWithConditionCode(conditionCode)
            updateFavouriteIconWithNewPreferences()
        } else {
            loadWeatherUsingCurrentLocationData()
            initializeFavouriteIcon()
        }

//        startPeriodicUpdate()
    }

    private fun setupTabletLayout() {
        val fragmentManager = supportFragmentManager
        fragmentManager.beginTransaction()
            .replace(R.id.basicFragmentContainer, WeatherBasicFragment())
            .replace(R.id.forecastFragmentContainer, FutureListWeatherFragment())
            .commit()

        binding.buttonSettings?.setOnClickListener {
            val intent = Intent(this, SettingsActivity::class.java)
            settingsActivityResultLauncher.launch(intent)
        }
    }

    private fun setupPhoneLayout() {
        initializeViewPager()
        setupBottomNavigationView()
    }

    private fun updateFavouriteIconWithNewPreferences() {
        val currentCity = getSavedCityName()
        val favouriteLocations = loadFavouriteLocations()

        if (!favouriteLocations.contains(currentCity)) {
            binding.imageViewFavourite.setImageResource(R.drawable.ic_heart_open)
        } else {
            binding.imageViewFavourite.setImageResource(R.drawable.ic_heart_filled)
        }
    }

    private fun setWeatherIconWithConditionCode(conditionCode: Int) {
        val weatherIconRes = getWeatherIconResource(conditionCode)
        binding.imageViewWeatherIcon.setImageResource(weatherIconRes)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)

        outState.putString("textViewCityName", binding.textViewCityName.text.toString())
        outState.putString("textViewDescription", binding.textViewDescription.text.toString())
        outState.putInt("ConditionCode", conditionCode)
    }

    //    FORECAST WEATHER
    private fun fetchWeatherForecast(cityName: String, unit: String) {
        try {
            viewModel.fetchWeatherForecast(
                cityName,
                API_KEY,
                unit
            ) {
                Toast.makeText(
                    this,
                    "Weather forecast data updated",
                    Toast.LENGTH_LONG
                ).show()
                saveWeatherForecastToFile(it)
            }
        } catch (e: Exception) {
            Log.e("MainActivityError", "Fetching problem forecast", e)
        }

    }

    private fun saveWeatherForecastToFile(forecast: WeatherForecastResponse) {
        try {
            val file = File(filesDir, "weather_forecast.json")
            val writer = FileWriter(file)
            Gson().toJson(forecast, writer)
            writer.close()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun loadWeatherForecastFromFile() {
        try {
            val file = File(filesDir, "weather_forecast.json")
            if (file.exists()) {
                val reader = FileReader(file)
                val forecast = Gson().fromJson(reader, WeatherForecastResponse::class.java)
                viewModel.weatherForecast.postValue(forecast)
                reader.close()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    //    METRICS
    private fun getSavedWindUnitPreference(): String {
        val sharedPref = getSharedPreferences("weather_prefs", Context.MODE_PRIVATE)
        return sharedPref.getString("WIND_SPEED", "m/s") ?: "m/s"
    }

    private fun getSavedTemperatureUnitPreference(): String {
        val sharedPref = getSharedPreferences("weather_prefs", Context.MODE_PRIVATE)
        return sharedPref.getString("UNITS", "metric") ?: "metric"
    }


    //    FAV LOCATION
    private fun isLocationFavourite(cityName: String): Boolean {
        val favouriteLocations = loadFavouriteLocations()
        return favouriteLocations.contains(cityName)
    }

    private fun setFavouriteLocationIcon() {
        val cityName = getSavedCityName()

        if (cityName.isNullOrBlank()) {
            Toast.makeText(
                this,
                "No saved city name available to add to favourites.",
                Toast.LENGTH_SHORT
            ).show()
        } else {
            try {
                val favouriteLocations = loadFavouriteLocations()
                if (favouriteLocations.contains(cityName)) {
                    binding.imageViewFavourite.setImageResource(R.drawable.ic_heart_filled)
                } else {
                    binding.imageViewFavourite.setImageResource(R.drawable.ic_heart_open)
                }
            } catch (e: Exception) {
                Toast.makeText(this, "Failed to update favourite location.", Toast.LENGTH_SHORT)
                    .show()
            }
        }
    }

    private fun toggleFavouriteLocation() {
        val cityName = getSavedCityName()

        if (cityName.isNullOrBlank()) {
            Toast.makeText(
                this,
                "No saved city name available to add to favourites.",
                Toast.LENGTH_SHORT
            ).show()
        } else {
            try {
                val favouriteLocations = loadFavouriteLocations()
                if (favouriteLocations.contains(cityName)) {
                    favouriteLocations.remove(cityName)
                    saveFavouriteLocations(favouriteLocations)
                    binding.imageViewFavourite.setImageResource(R.drawable.ic_heart_open)

                    val weatherFile = File(filesDir, "${cityName}_weather_data.json")
                    if (weatherFile.exists()) {
                        weatherFile.delete()
                    }
                    val forecastFile = File(filesDir, "${cityName}_weather_forecast.json")
                    if (forecastFile.exists()) {
                        forecastFile.delete()
                    }

                    val weather = viewModel.weatherData.value
                    if (weather != null) {
                        saveWeatherDataForCity(weather, cityName)
                    }
                    val forecast = viewModel.weatherForecast.value
                    if (forecast != null) {
                        saveWeatherForecastForCity(forecast, cityName)
                    }
                    Toast.makeText(this, "$cityName removed from favourites.", Toast.LENGTH_SHORT)
                        .show()
                } else {
                    favouriteLocations.add(cityName)
                    saveFavouriteLocations(favouriteLocations)
                    binding.imageViewFavourite.setImageResource(R.drawable.ic_heart_filled)
                    Toast.makeText(this, "$cityName added to favourites.", Toast.LENGTH_SHORT)
                        .show()
                }
            } catch (e: Exception) {
                Toast.makeText(this, "Failed to update favourite location.", Toast.LENGTH_SHORT)
                    .show()
            }
        }
    }

    private fun initializeFavouriteIcon() {
        val cityName = getSavedCityName()

        if (!cityName.isNullOrBlank() && isLocationFavourite(cityName)) {
            binding.imageViewFavourite.setImageResource(R.drawable.ic_heart_filled)
        } else {
            binding.imageViewFavourite.setImageResource(R.drawable.ic_heart_open)
        }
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


    //      DIALOGS
    private fun showFavouriteLocationsDialog() {
        val currentCityName = getSavedCityName()
        val favouriteLocations =
            loadFavouriteLocations().filter { it != currentCityName }.toTypedArray()

        if (favouriteLocations.isEmpty()) {
            Toast.makeText(this, "No favourite locations available.", Toast.LENGTH_SHORT).show()
            return
        }

        val builder = AlertDialog.Builder(this)
        builder.setTitle("Select Favourite Location")

        builder.setItems(favouriteLocations) { dialog, which ->
            val selectedLocation = favouriteLocations[which]
            loadWeatherForSelectedLocation(selectedLocation)
        }

        builder.setNegativeButton("Cancel") { dialog, _ ->
            dialog.dismiss()
            showCityNameDialog()
        }

        builder.show()
    }

    private fun showCityNameDialog() {
        val builder = AlertDialog.Builder(this)
        builder.setTitle("Enter City Name")

        val customLayout = layoutInflater.inflate(R.layout.dialog_city_name, null)
        builder.setView(customLayout)

        val input = customLayout.findViewById<EditText>(R.id.editTextCityName)
        val btnOK = customLayout.findViewById<android.widget.Button>(R.id.btnOK)
        val btnCancel = customLayout.findViewById<android.widget.Button>(R.id.btnCancel)
        val btnSelectFavourite =
            customLayout.findViewById<android.widget.Button>(R.id.btnSelectFavourite)
        val dialog = builder.create()

        btnOK.setOnClickListener {
            if (!isInternetAvailable(this)) {
                Toast.makeText(
                    this,
                    "No internet connection. Please check your connection and try again.",
                    Toast.LENGTH_SHORT
                ).show()
                return@setOnClickListener
            }

            val cityName = input.text.toString().trim()
            if (cityName.isNotBlank()) {
                viewModel.fetchWeather(
                    cityName,
                    API_KEY,
                    units = "metric"
                ) { weatherResponse ->
                    Toast.makeText(this, "Weather data updated", Toast.LENGTH_SHORT).show()
                    saveWeatherDataToFile(weatherResponse)
                    fetchWeatherForecast(cityName, "metric")
                }
                saveCityName(cityName)
                setFavouriteLocationIcon()
                updateLastUpdateTime()
                dialog.dismiss()
            } else {
                Toast.makeText(this, "Please enter a city name", Toast.LENGTH_SHORT).show()
            }
        }

        btnCancel.setOnClickListener {
            dialog.dismiss()
        }

        btnSelectFavourite.setOnClickListener {
            dialog.dismiss()
            showFavouriteLocationsDialog()
        }

        dialog.show()
    }


    //      INITIALIZATION
    private fun setRefreshingForApp() {
        binding.swipeToRefresh.setOnRefreshListener {
            val cityName = getSavedCityName().toString()
            val unit = getSavedTemperatureUnitPreference()

            fetchAndSaveWeather(cityName, unit)
            binding.swipeToRefresh.isRefreshing = false
        }
    }

    private fun setupBottomNavigationView() {
        bottomNavigationView = binding.bottomNavigationView!!
        bottomNavigationView.setOnItemSelectedListener(NavigationBarView.OnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.currentWeatherFragment -> {
                    viewPager.currentItem = 0
                }

                R.id.futureListWeatherFragment -> {
                    viewPager.currentItem = 1
                }

                R.id.settingsFragment -> {
                    val intent = Intent(this, SettingsActivity::class.java)
                    intent.flags = Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                    settingsActivityResultLauncher.launch(intent)
                }
            }
            true
        })
    }

    private fun initializeViewPager() {
        viewPager = binding.viewPager!!
        pagerAdapter = WeatherPagerAdapter(this)
        pagerAdapter.addFragment(WeatherBasicFragment())
        pagerAdapter.addFragment(FutureListWeatherFragment())
        viewPager.adapter = pagerAdapter

        viewPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                super.onPageSelected(position)
                when (position) {
                    0 -> binding.bottomNavigationView?.menu?.findItem(R.id.currentWeatherFragment)?.isChecked
                        ?: true

                    1 -> binding.bottomNavigationView?.menu?.findItem(R.id.futureListWeatherFragment)?.isChecked
                        ?: true
                }
            }
        })
    }

    private fun initializeViewModel() {
        viewModel = ViewModelProvider(this)[WeatherViewModel::class.java]
        viewModel.weatherData.observe(this, Observer { weather ->
            binding.textViewCityName.text = weather.name

            val dateFormat = SimpleDateFormat("EEEE h:mm a", Locale.ENGLISH)
            val formattedDate = dateFormat.format(Date()).lowercase(Locale.ENGLISH)
                .replaceFirstChar { it.uppercase(Locale.getDefault()) }
            binding.textViewDateTime.text = formattedDate

            conditionCode = weather.weather[0].id
            val weatherIconRes = getWeatherIconResource(conditionCode)
            binding.imageViewWeatherIcon.setImageResource(weatherIconRes)

            binding.textViewDescription.text = weather.weather[0].description.replaceFirstChar {
                if (it.isLowerCase()) it.titlecase(
                    Locale.getDefault()
                ) else it.toString()
            }
        })
    }

    private fun refreshWeatherData() {
        val cityName = getSavedCityName().toString()
        val unit = getSavedTemperatureUnitPreference()
        fetchAndSaveWeather(cityName, unit)
    }


    //      WEATHER DATA LOADING
    private fun loadWeatherUsingCurrentLocationData() {
        if (isInternetAvailable(this)) {
            val locationPermissionRequest = registerForActivityResult(
                ActivityResultContracts.RequestMultiplePermissions()
            ) { permissions ->
                if (permissions.getOrDefault(Manifest.permission.ACCESS_FINE_LOCATION, false) ||
                    permissions.getOrDefault(Manifest.permission.ACCESS_COARSE_LOCATION, false)
                ) {
                    getLastLocation()
                } else {
                    handleNoLocationAccess()
                }
            }
            locationPermissionRequest.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        } else {
            loadWeatherDataFromFile()
            loadWeatherForecastFromFile()
        }
    }

//    WEATHER DATA FROM FILE
    private fun saveWeatherDataForCity(weather: WeatherResponse, cityName: String) {
        try {
            saveCityName(cityName)
            val file = File(filesDir, "${cityName}_weather_data.json")
            val writer = FileWriter(file)
            Gson().toJson(weather, writer)
            writer.close()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun saveWeatherForecastForCity(forecast: WeatherForecastResponse, cityName: String) {
        try {
            val file = File(filesDir, "${cityName}_weather_forecast.json")
            val writer = FileWriter(file)
            Gson().toJson(forecast, writer)
            writer.close()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun loadWeatherDataForCity(cityName: String): WeatherResponse? {
        return try {
            val file = File(filesDir, "${cityName}_weather_data.json")
            if (file.exists()) {
                val reader = FileReader(file)
                val weather = Gson().fromJson(reader, WeatherResponse::class.java)
                reader.close()
                weather
            } else {
                null
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun loadWeatherForecastForCity(cityName: String): WeatherForecastResponse? {
        return try {
            val file = File(filesDir, "${cityName}_weather_forecast.json")
            if (file.exists()) {
                val reader = FileReader(file)
                val forecast = Gson().fromJson(reader, WeatherForecastResponse::class.java)
                reader.close()
                forecast
            } else {
                null
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun loadWeatherForSelectedLocation(cityName: String) {
        if (!isInternetAvailable(this)) {
            val basicWeather = loadWeatherDataForCity(cityName)
            val futureWeather = loadWeatherForecastForCity(cityName)

            if (basicWeather != null && futureWeather != null) {
                viewModel.weatherData.postValue(basicWeather)
                viewModel.weatherForecast.postValue(futureWeather)
                binding.imageViewFavourite.setImageResource(R.drawable.ic_heart_filled)
                saveCityName(cityName)

                Toast.makeText(this, "Loaded weather data for $cityName from file.", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "No cached weather data available for $cityName.", Toast.LENGTH_SHORT).show()
            }
            return
        }

        val unit = getSavedTemperatureUnitPreference()
        fetchAndSaveWeather(cityName, unit)

    }


    private fun saveCityName(cityName: String) {
        val sharedPref = getSharedPreferences("weather_prefs", Context.MODE_PRIVATE) ?: return
        with(sharedPref.edit()) {
            putString("CITY_NAME", cityName)
            apply()
        }
    }

    private fun getSavedCityName(): String? {
        val sharedPref = getSharedPreferences("weather_prefs", Context.MODE_PRIVATE)
        return sharedPref.getString("CITY_NAME", null)
    }

    private fun fetchAndSaveWeather(cityName: String, unit: String) {
        if (!isInternetAvailable(this)) {
            Toast.makeText(
                this,
                "No internet connection. Please check your connection and try again.",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        viewModel.fetchWeather(
            cityName,
            API_KEY,
            unit
        ) { weatherResponse ->
            Toast.makeText(this, "Weather data updated", Toast.LENGTH_SHORT)
                .show()
            saveWeatherDataToFile(weatherResponse)
        }
        saveCityName(cityName)
        updateLastUpdateTime()
        updateFavouriteIconWithNewPreferences()
        fetchWeatherForecast(cityName, unit)
    }

    private fun saveWeatherDataToFile(weather: WeatherResponse) {
        try {
            val file = File(filesDir, "weather_data.json")
            val writer = FileWriter(file)
            Gson().toJson(weather, writer)
            writer.close()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun loadWeatherDataFromFile() {
        try {
            val file = File(filesDir, "weather_data.json")
            if (file.exists()) {
                val reader = FileReader(file)
                val weather = Gson().fromJson(reader, WeatherResponse::class.java)
                reader.close()
                viewModel.weatherData.postValue(weather)
                Log.d("MainActivity", "Loaded weather data: $weather")
                Toast.makeText(
                    this,
                    "No internet connection. Loaded cached weather data.",
                    Toast.LENGTH_LONG
                ).show()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun isInternetAvailable(context: Context): Boolean {
        val connectivityManager =
            context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val activeNetwork = connectivityManager.activeNetwork ?: return false
        val networkCapabilities =
            connectivityManager.getNetworkCapabilities(activeNetwork) ?: return false

        return networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }


    //    TIME UPDATE
    override fun onResume() {
        val sharedPref = getPreferences(Context.MODE_PRIVATE) ?: return
        val lastUpdate = sharedPref.getLong("LAST_UPDATE_TIME", 0)
        val currentTime = System.currentTimeMillis()

        if (currentTime - lastUpdate > TimeUnit.MINUTES.toMillis(15)) {
            refreshWeatherData()
        }
        handler.post(updateRunnable)

        super.onResume()
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(updateRunnable)
    }

    private fun updateFragmentWithNewPreferences(tempUnit: String, windUnit: String) {
        val weatherFragment = pagerAdapter.createFragment(0) as? WeatherBasicFragment
        val forecastWeatherFragment = pagerAdapter.createFragment(1) as? FutureListWeatherFragment

        if (weatherFragment is WeatherBasicFragment && forecastWeatherFragment is FutureListWeatherFragment) {
            weatherFragment.updateUnits(tempUnit, windUnit)
            forecastWeatherFragment.updateUnits(tempUnit)
        }
    }

    private fun updateLastUpdateTime() {
        val sharedPref = getPreferences(Context.MODE_PRIVATE) ?: return
        with(sharedPref.edit()) {
            putLong("LAST_UPDATE_TIME", System.currentTimeMillis())
            apply()
        }
    }

    private fun getLastUpdateTime(): Long {
        val sharedPref = getPreferences(Context.MODE_PRIVATE)
        return sharedPref.getLong("LAST_UPDATE_TIME", 0)
    }

//    private fun startPeriodicUpdate() {
//        handler.post(updateRunnable)
//    }

    private fun getWeatherIconResource(conditionCode: Int): Int {
        return when (conditionCode) {
            200, 201, 202, 210, 211, 212, 221, 230, 231, 232 -> R.drawable.ic_lightning_rain
            300, 301, 302, 310, 311, 312, 313, 314, 321 -> R.drawable.ic_drizzle
            500, 501 -> R.drawable.ic_rain
            502, 503, 504, 511, 520, 521, 522, 531 -> R.drawable.ic_shower_rain
            600, 601, 602, 611, 612, 613, 615, 616, 620, 621, 622 -> R.drawable.ic_snow
            701, 711, 721, 731, 741, 751, 761, 762, 771, 781 -> R.drawable.ic_mist
            800 -> R.drawable.ic_clear_sky
            801, 802, 803, 804 -> R.drawable.ic_few_clouds
            else -> R.drawable.ic_unknown
        }
    }

    private fun getLastLocation() {
        if (ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED &&
            ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            handleNoLocationAccess()
            return
        }

        fusedLocationClient.lastLocation.addOnCompleteListener { task: Task<Location> ->
            if (task.isSuccessful && task.result != null) {
                val location = task.result
                val geocoder = Geocoder(this, Locale.getDefault())

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    geocoder.getFromLocation(
                        location.latitude,
                        location.longitude,
                        1,
                        object : Geocoder.GeocodeListener {
                            override fun onGeocode(addresses: List<Address>) {
                                if (addresses.isNotEmpty()) {
                                    val cityName = addresses[0].locality
                                    val unit = getSavedTemperatureUnitPreference()

                                    viewModel.fetchWeather(
                                        cityName,
                                        API_KEY,
                                        unit
                                    ) {
                                        Toast.makeText(
                                            this@MainActivity,
                                            "Weather data updated",
                                            Toast.LENGTH_SHORT
                                        ).show()

                                        saveWeatherDataToFile(it)
                                        saveCityName(cityName)
                                        updateLastUpdateTime()
                                        fetchWeatherForecast(cityName, unit)
                                        updateFavouriteIconWithNewPreferences()
                                    }
                                }
                            }

                            override fun onError(errorMessage: String?) {
                                println("Geocoding error: $errorMessage")
                            }
                        })
                } else {
                    @Suppress("DEPRECATION")
                    val addresses =
                        geocoder.getFromLocation(location.latitude, location.longitude, 1)
                    if (!addresses.isNullOrEmpty()) {
                        val cityName = addresses[0].locality
                        val unit = getSavedTemperatureUnitPreference()

                        viewModel.fetchWeather(
                            cityName,
                            API_KEY,
                            unit
                        ) { weatherResponse ->
                            Toast.makeText(this, "Weather data updated", Toast.LENGTH_SHORT).show()
                            saveWeatherDataToFile(weatherResponse)
                        }

                        saveCityName(cityName)
                        updateLastUpdateTime()
                        fetchWeatherForecast(cityName, unit)
                        updateFavouriteIconWithNewPreferences()
                    }
                }
            } else {
                println("Lokalizacja niedostępna")
                Toast.makeText(
                    this,
                    "Unable to retrieve location. Please try again later.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun handleNoLocationAccess() {
        val cityName = getSavedCityName()
        val unit = getSavedTemperatureUnitPreference()

        if (cityName.isNullOrBlank()) {
            Toast.makeText(
                this,
                "No saved city name available and location access is required to provide weather information.",
                Toast.LENGTH_LONG
            ).show()
        } else {
            viewModel.fetchWeather(cityName, API_KEY, unit) {
                Toast.makeText(
                    this,
                    "Weather data updated using cached location.",
                    Toast.LENGTH_SHORT
                ).show()
                saveWeatherDataToFile(it)
            }
            updateLastUpdateTime()
            updateFavouriteIconWithNewPreferences()
            fetchWeatherForecast(cityName, unit)
        }
    }
}




