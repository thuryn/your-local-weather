package org.thosp.yourlocalweather;

import static org.thosp.yourlocalweather.utils.LogToFile.appendLog;

import android.content.Context;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.thosp.yourlocalweather.licence.LicenseNotValidException;
import org.thosp.yourlocalweather.licence.TooEarlyUpdateException;
import org.thosp.yourlocalweather.model.CompleteWeatherForecast;
import org.thosp.yourlocalweather.model.DetailedWeatherForecast;
import org.thosp.yourlocalweather.model.Weather;
import org.thosp.yourlocalweather.utils.Utils;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class WeatherJSONParser {

    private static final String TAG = "WeatherJSONParser";

    private static SimpleDateFormat createInputDateFormat() {
        return new SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US);
    }

    public static double normalizeTemperatureToCelsius(double value, String unit) {
        if (unit == null) {
            return value;
        }
        String normalized = unit.trim().toLowerCase(Locale.ROOT);
        if (normalized.contains("f")) {
            return (value - 32.0) / 1.8;
        }
        if (normalized.contains("k")) {
            return value - 273.15;
        }
        return value;
    }

    public static double normalizeWindSpeedToMetersPerSecond(double value, String unit) {
        if (unit == null) {
            return value / 3.6;
        }
        String normalized = unit.trim().toLowerCase(Locale.ROOT);
        if (normalized.contains("m/s") || "ms".equals(normalized)) {
            return value;
        }
        if (normalized.contains("mp/h") || normalized.contains("mph")) {
            return value * 0.44704;
        }
        if (normalized.contains("kn") || normalized.contains("kt")) {
            return value * 0.514444;
        }
        return value / 3.6;
    }

    public static double normalizeRainToMillimeters(double value, String unit) {
        if (unit == null) {
            return value;
        }
        String normalized = unit.trim().toLowerCase(Locale.ROOT);
        if (normalized.contains("in")) {
            return value * 25.4;
        }
        if ("cm".equals(normalized)) {
            return value * 10.0;
        }
        return value;
    }

    public static double normalizeSnowfallToMillimeters(double value, String unit) {
        if (unit == null) {
            return value * 10.0;
        }
        String normalized = unit.trim().toLowerCase(Locale.ROOT);
        if (normalized.contains("in")) {
            return value * 25.4;
        }
        if ("mm".equals(normalized)) {
            return value;
        }
        return value * 10.0;
    }

    public static JSONParseResult parseServerResult(String serverResult) throws JSONException,
                                                                                LicenseNotValidException,
                                                                                TooEarlyUpdateException {
        JSONObject serverResponse = new JSONObject(serverResult);
        String result = serverResponse.getString("result");
        switch (result) {
            case "TOO_EARLY_UPDATE": throw new TooEarlyUpdateException();
            case "OK": return new JSONParseResult(serverResponse.getString("token"), serverResponse.getString("owm"));
        }
        throw new LicenseNotValidException("Result is not OK. Result = " + result);
    }

    public static Weather getWeather(JSONObject weatherData) throws JSONException, ParseException {
        Weather weather = new Weather();
        SimpleDateFormat inputDateTimes = createInputDateFormat();
        JSONObject currentUnits = weatherData.optJSONObject("current_units");
        String currentTempUnit = currentUnits != null ? currentUnits.optString("temperature_2m", null) : null;
        String currentWindUnit = currentUnits != null ? currentUnits.optString("wind_speed_10m", null) : null;

        if (weatherData.has("current")) {
            JSONObject current = weatherData.getJSONObject("current");
            if (current.has("weather_code")) {
                weather.setWeatherId(current.getInt("weather_code"));
            }
            if (current.has("temperature_2m")) {
                double rawTemp = Double.parseDouble(current.getString("temperature_2m"));
                weather.setTemperature((float) normalizeTemperatureToCelsius(rawTemp, currentTempUnit));
            }
            if (current.has("relative_humidity_2m")) {
                weather.setHumidity(current.getInt("relative_humidity_2m"));
            }
            if (current.has("pressure_msl")) { //or surface_pressure
                weather.setPressure(Float.parseFloat(current.getString("pressure_msl")));
            }
            if (current.has("wind_speed_10m")) {
                double rawWind = Double.parseDouble(current.getString("wind_speed_10m"));
                weather.setWindSpeed((float) normalizeWindSpeedToMetersPerSecond(rawWind, currentWindUnit));
            }
            if (current.has("wind_direction_10m")) {
                weather.setWindDirection(Float.parseFloat(current.getString("wind_direction_10m")));
            }
            if (current.has("cloud_cover")) {
                weather.setClouds(current.getInt("cloud_cover"));
            }
            if (current.has("uv_index")) {
                weather.setUvIndex(Float.parseFloat(current.getString("uv_index")));
            }
        }

        if (weatherData.has("daily")) {
            JSONObject daily = weatherData.getJSONObject("daily");

            JSONArray sunrises = daily.getJSONArray("sunrise");
            String firstSunrise = sunrises.getString(0);
            weather.setSunrise(inputDateTimes.parse(firstSunrise).getTime()/1000);

            JSONArray sunsets = daily.getJSONArray("sunset");
            String firstSunset = sunsets.getString(0);
            weather.setSunset(inputDateTimes.parse(firstSunset).getTime()/1000);
        }

        if (weatherData.has("longitude")) {
            weather.setLon(Float.parseFloat(weatherData.getString("longitude")));
        }
        if (weatherData.has("latitude")) {
            weather.setLat(Float.parseFloat(weatherData.getString("latitude")));
        }

        return weather;
    }

    public static CompleteWeatherForecast getWeatherForecast(Context context, JSONObject weatherForecastResponse) throws JSONException, ParseException {
        CompleteWeatherForecast completeWeatherForecast = new CompleteWeatherForecast();
        SimpleDateFormat inputDateTimes = createInputDateFormat();

        JSONObject hourlyUnits = weatherForecastResponse.optJSONObject("hourly_units");
        String hourlyTempUnit = hourlyUnits != null ? hourlyUnits.optString("temperature_2m", null) : null;
        String hourlyWindUnit = hourlyUnits != null ? hourlyUnits.optString("wind_speed_10m", null) : null;
        String hourlyRainUnit = hourlyUnits != null ? hourlyUnits.optString("rain", null) : null;
        String hourlySnowUnit = hourlyUnits != null ? hourlyUnits.optString("snowfall", null) : null;

        JSONObject hourly = weatherForecastResponse.getJSONObject("hourly");
        JSONArray timeList = hourly.getJSONArray("time");
        JSONArray temperatureList = hourly.getJSONArray("temperature_2m");
        JSONArray humidityList = hourly.getJSONArray("relative_humidity_2m");
        JSONArray rainList = hourly.getJSONArray("rain");
        JSONArray snowfallList = hourly.getJSONArray("snowfall");
        JSONArray weatherList = hourly.getJSONArray("weather_code");
        JSONArray pressureList = hourly.getJSONArray("pressure_msl");
        JSONArray cloudList = hourly.getJSONArray("cloud_cover");
        JSONArray windSpeedList = hourly.getJSONArray("wind_speed_10m");
        JSONArray windDirectionList = hourly.getJSONArray("wind_direction_10m");
        JSONArray uvIndexList = hourly.has("uv_index") ? hourly.getJSONArray("uv_index") : null;

        SimpleDateFormat sdf = new SimpleDateFormat("HH:mm dd.MM.yyyy", Locale.US);

        for (int weatherForecastCounter = 0; weatherForecastCounter < timeList.length(); weatherForecastCounter++) {
            DetailedWeatherForecast weatherForecast = new DetailedWeatherForecast();

            Date forecastDateTime = inputDateTimes.parse(timeList.getString(weatherForecastCounter));
            weatherForecast.setDateTime(forecastDateTime.getTime()/1000);
            appendLog(context, TAG, "weatherForecast.time:", sdf.format(forecastDateTime));
            double temperature = normalizeTemperatureToCelsius(
                    getDoubleValue(temperatureList, weatherForecastCounter),
                    hourlyTempUnit);
            weatherForecast.setTemperatureMin(temperature);
            weatherForecast.setTemperatureMax(temperature);
            weatherForecast.setTemperature(temperature);

            weatherForecast.setPressure(getDoubleValue(pressureList, weatherForecastCounter));
            weatherForecast.setHumidity(getIntegerValue(humidityList, weatherForecastCounter));
            weatherForecast.setWindSpeed(normalizeWindSpeedToMetersPerSecond(
                    getDoubleValue(windSpeedList, weatherForecastCounter),
                    hourlyWindUnit));
            weatherForecast.setWindDegree(getDoubleValue(windDirectionList, weatherForecastCounter));
            weatherForecast.setCloudiness(getIntegerValue(cloudList, weatherForecastCounter));
            if (uvIndexList != null) {
                weatherForecast.setUvIndex(getDoubleValue(uvIndexList, weatherForecastCounter));
            }
            double rain = normalizeRainToMillimeters(
                    getDoubleValue(rainList, weatherForecastCounter),
                    hourlyRainUnit);
            weatherForecast.setRain(rain);
            double snow = normalizeSnowfallToMillimeters(
                    getDoubleValue(snowfallList, weatherForecastCounter),
                    hourlySnowUnit);
            weatherForecast.setSnow(snow);
            int weatherId = getIntegerValue(weatherList, weatherForecastCounter);
            if ((Utils.isWeatherDescriptionWithRain(weatherId) && (rain == 0)) ||
                (Utils.isWeatherDescriptionWithSnow(weatherId) && (snow == 0))) {
                weatherId = 3;
            }
            weatherForecast.setWeatherId(getWeatherIdWithFix(weatherList, weatherForecastCounter, rain, snow));

            completeWeatherForecast.addDetailedWeatherForecast(weatherForecast);
        }
        return completeWeatherForecast;
    }

    /**
     *  Provider send weatherId with rain, but rain amount is zero, so we have to fix it
     * @return
     */
    private static int getWeatherIdWithFix(JSONArray weatherList, int weatherForecastCounter, double rain, double snow) throws JSONException {
        int weatherId = getIntegerValue(weatherList, weatherForecastCounter);
        if ((Utils.isWeatherDescriptionWithRain(weatherId) && (rain == 0)) ||
                (Utils.isWeatherDescriptionWithSnow(weatherId) && (snow == 0))) {
            weatherId = 3;
        }
        return weatherId;
    }

    private static double getDoubleValue(JSONArray inputArray, int index) throws JSONException {
        String valueTxt = inputArray.getString(index);
        if ("null".equals(valueTxt)) {
            return 0;
        } else {
            return Double.valueOf(valueTxt);
        }
    }

    private static int getIntegerValue(JSONArray inputArray, int index) throws JSONException {
        String valueTxt = inputArray.getString(index);
        if ("null".equals(valueTxt)) {
            return 0;
        } else {
            return Integer.valueOf(valueTxt);
        }
    }
    public static class JSONParseResult {
        String token;
        String owmResponse;

        public JSONParseResult(String token, String owmResponse) {
            this.token = token;
            this.owmResponse = owmResponse;
        }

        public String getToken() {
            return token;
        }

        public String getOwmResponse() {
            return owmResponse;
        }
    }
}
