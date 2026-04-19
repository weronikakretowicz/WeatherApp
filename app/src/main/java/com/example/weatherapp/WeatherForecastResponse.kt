//data class WeatherForecastResponse(
//    val list: List<DailyForecast>
//) {
//    data class DailyForecast(
//        val dt: Long,
//        val temp: Temp,
//        val weather: List<Weather>
//    ) {
//        data class Temp(
//            val day: Double
//        )
//
//        data class Weather(
//            val icon: String
//        )
//    }
//}

data class WeatherForecastResponse(
    val list: List<Forecast>
) {
    data class Forecast(
        val dt: Long,
        val main: Main,
        val weather: List<Weather>,
        val clouds: Clouds,
        val wind: Wind,
        val visibility: Int,
        val pop: Double,
        val sys: Sys,
        val dt_txt: String
    )

    data class Main(
        val temp: Double,
        val feels_like: Double,
        val temp_min: Double,
        val temp_max: Double,
        val pressure: Int,
        val sea_level: Int,
        val grnd_level: Int,
        val humidity: Int,
        val temp_kf: Double
    )

    data class Weather(
        val id: Int,
        val main: String,
        val description: String,
        val icon: String
    )

    data class Clouds(
        val all: Int
    )

    data class Wind(
        val speed: Double,
        val deg: Int,
        val gust: Double
    )

    data class Sys(
        val pod: String
    )
}
