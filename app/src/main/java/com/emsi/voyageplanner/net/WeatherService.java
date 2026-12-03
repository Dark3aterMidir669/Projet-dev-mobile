package com.emsi.voyageplanner.net;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import com.emsi.voyageplanner.R;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Consomme l'API REST gratuite Open-Meteo (sans clé) :
 *  1) géocodage de la destination -> latitude / longitude
 *  2) météo actuelle à ces coordonnées (JSON)
 * L'appel réseau s'exécute dans un thread secondaire ; le résultat revient sur le thread UI.
 */
public final class WeatherService {

    public static class WeatherInfo {
        public final String ville;
        public final String description;
        public final double temperature;
        public final double vent;

        WeatherInfo(String ville, String description, double temperature, double vent) {
            this.ville = ville;
            this.description = description;
            this.temperature = temperature;
            this.vent = vent;
        }
    }

    public interface Callback {
        void onSuccess(WeatherInfo info);

        void onError(String message);
    }

    /** Erreur "métier" portant l'identifiant de la chaîne à afficher. */
    private static class WeatherException extends Exception {
        final int resId;
        final int arg;

        WeatherException(int resId) {
            this(resId, -1);
        }

        WeatherException(int resId, int arg) {
            this.resId = resId;
            this.arg = arg;
        }
    }

    private static final String GEOCODING_URL = "https://geocoding-api.open-meteo.com/v1/search?count=1&language=fr&format=json&name=";
    private static final String FORECAST_URL = "https://api.open-meteo.com/v1/forecast?current=temperature_2m,weather_code,wind_speed_10m&timezone=auto";
    private static final int TIMEOUT_MS = 8000;

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private WeatherService() {
    }

    public static void fetch(Context context, final String city, final Callback callback) {
        final Context app = context.getApplicationContext();
        EXECUTOR.execute(() -> {
            try {
                final WeatherInfo info = load(city);
                MAIN.post(() -> callback.onSuccess(info));
            } catch (WeatherException e) {
                final String message = e.arg >= 0 ? app.getString(e.resId, e.arg) : app.getString(e.resId);
                MAIN.post(() -> callback.onError(message));
            }
        });
    }

    private static WeatherInfo load(String city) throws WeatherException {
        try {
            String geoJson = httpGet(GEOCODING_URL + URLEncoder.encode(city, "UTF-8"));
            JSONArray results = new JSONObject(geoJson).optJSONArray("results");
            if (results == null || results.length() == 0) {
                throw new WeatherException(R.string.erreur_ville);
            }
            JSONObject place = results.getJSONObject(0);
            double lat = place.getDouble("latitude");
            double lon = place.getDouble("longitude");
            String name = place.optString("name", city);

            String forecastJson = httpGet(FORECAST_URL + "&latitude=" + lat + "&longitude=" + lon);
            JSONObject current = new JSONObject(forecastJson).getJSONObject("current");
            double temperature = current.getDouble("temperature_2m");
            double wind = current.getDouble("wind_speed_10m");
            int code = current.getInt("weather_code");
            return new WeatherInfo(name, describe(code), temperature, wind);
        } catch (IOException e) {
            throw new WeatherException(R.string.erreur_reseau);
        } catch (JSONException e) {
            throw new WeatherException(R.string.erreur_json);
        }
    }

    private static String httpGet(String address) throws IOException, WeatherException {
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(address).openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(TIMEOUT_MS);
            connection.setReadTimeout(TIMEOUT_MS);
            connection.setRequestProperty("Accept", "application/json");
            int code = connection.getResponseCode();
            if (code != HttpURLConnection.HTTP_OK) {
                throw new WeatherException(R.string.erreur_serveur, code);
            }
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) {
                    sb.append(line);
                }
                return sb.toString();
            }
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    /** Code météo WMO -> description en français. */
    static String describe(int code) {
        if (code == 0) return "Ciel dégagé";
        if (code <= 2) return "Peu nuageux";
        if (code == 3) return "Couvert";
        if (code == 45 || code == 48) return "Brouillard";
        if (code >= 51 && code <= 57) return "Bruine";
        if (code >= 61 && code <= 67) return "Pluie";
        if (code >= 71 && code <= 77) return "Neige";
        if (code >= 80 && code <= 82) return "Averses";
        if (code == 85 || code == 86) return "Averses de neige";
        if (code >= 95) return "Orage";
        return "Variable";
    }
}
