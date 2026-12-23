package br.pixel.clima;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Previsão da Open-Meteo (sem chave), guardada no aparelho para o widget funcionar entre as buscas. */
final class Clima {
    static final class Lugar { String nome, detalhe = ""; double lat, lon; }

    /** As 24 horas de um dia, no fuso do lugar. */
    static final class Dia {
        final int[] temps = new int[24], chuvas = new int[24], codigos = new int[24], ventos = new int[24];
        float nascer, por;
        int agora;

        Cena.Momento momento(int h) { return Clima.momento(h, temps[h], codigos[h], chuvas[h], ventos[h], nascer, por); }
    }

    static Cena.Momento momento(int h, int temp, int codigo, int chuva, int vento, float nascer, float por) {
        Cena.Momento m = new Cena.Momento();
        m.hora = h; m.temp = temp; m.chuva = chuva; m.vento = vento; m.nascer = nascer; m.por = por;
        m.fase = Math.abs(h - nascer) <= .8f ? "amanhecer" : Math.abs(h - por) <= .8f ? "entardecer" : h > nascer && h < por ? "dia" : "noite";
        traduzir(codigo, m);
        return m;
    }

    /** Códigos de tempo da OMM (WMO) usados pela Open-Meteo. */
    private static void traduzir(int c, Cena.Momento m) {
        switch (c) {
            case 0: poe(m, "limpo", "Céu limpo", 0); break;
            case 1: poe(m, "limpo", "Quase limpo", 0); break;
            case 2: poe(m, "parcial", m.fase.equals("noite") ? "Algumas nuvens" : "Sol entre nuvens", 0); break;
            case 45: poe(m, "neblina", "Neblina", 0); break;
            case 48: poe(m, "neblina", "Neblina com geada", 0); break;
            case 51: poe(m, "chuva", "Garoa fraca", .15f); break;
            case 53: case 56: poe(m, "chuva", "Garoa", .25f); break;
            case 55: case 57: poe(m, "chuva", "Garoa forte", .35f); break;
            case 61: case 66: poe(m, "chuva", "Chuva fraca", .35f); break;
            case 63: poe(m, "chuva", "Chuva", .6f); break;
            case 65: case 67: poe(m, "chuva", "Chuva forte", 1); break;
            case 71: poe(m, "neve", "Neve fraca", .3f); break;
            case 73: case 77: poe(m, "neve", "Neve", .6f); break;
            case 75: poe(m, "neve", "Neve forte", 1); break;
            case 80: poe(m, "chuva", "Pancadas fracas", .4f); break;
            case 81: poe(m, "chuva", "Pancadas de chuva", .65f); break;
            case 82: poe(m, "chuva", "Pancadas fortes", 1); break;
            case 85: poe(m, "neve", "Pancadas de neve", .5f); break;
            case 86: poe(m, "neve", "Nevasca", 1); break;
            case 95: poe(m, "tempestade", "Tempestade", .8f); break;
            case 97: poe(m, "tempestade", "Tempestade forte", 1); break;
            case 96: case 99: poe(m, "tempestade", "Tempestade com granizo", 1); break;
            default: poe(m, "nublado", "Nublado", 0);
        }
    }
    private static void poe(Cena.Momento m, String cond, String texto, float forca) { m.cond = cond; m.texto = texto; m.forca = forca; }

    // ---------- guardado no aparelho ----------
    static SharedPreferences dados(Context c) { return c.getSharedPreferences("clima", Context.MODE_PRIVATE); }

    static Lugar lugar(Context c) {
        SharedPreferences p = dados(c); Lugar l = new Lugar();
        l.nome = p.getString("nome", "São Paulo");
        l.lat = Double.parseDouble(p.getString("lat", "-23.55")); l.lon = Double.parseDouble(p.getString("lon", "-46.63"));
        return l;
    }
    /** Escolha manual de cidade: para de seguir a localização. */
    static void mudarLugar(Context c, Lugar l) {
        dados(c).edit().putString("nome", l.nome).putString("lat", "" + l.lat).putString("lon", "" + l.lon).putBoolean("segue", false).putBoolean("daqui", false)
            .putInt("versao", versao(c) + 1).remove("previsao").remove("hora").commit();
    }
    static boolean segue(Context c) { return dados(c).getBoolean("segue", true); }
    static void seguir(Context c) { dados(c).edit().putBoolean("segue", true).putInt("versao", versao(c) + 1).commit(); }
    /** Muda a cada escolha da pessoa, para uma busca antiga não desfazer a escolha nova. */
    static int versao(Context c) { return dados(c).getInt("versao", 0); }

    static boolean velho(Context c, long agora) { long q = dados(c).getLong("quando", 0); return !dados(c).getString("previsao", "").contains("cloud_cover_low") || agora - q > 25 * 60000L || agora < q; }

    /** O dia de hoje no lugar escolhido, ou null se a previsão guardada não cobre hoje. */
    static Dia dia(Context c, long agora) {
        String s = dados(c).getString("previsao", null);
        try { return s == null ? null : ler(new JSONObject(s), agora); } catch (JSONException | RuntimeException e) { return null; }
    }

    static Dia ler(JSONObject o, long agora) throws JSONException {
        long local = agora / 1000 + o.getLong("utc_offset_seconds");
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US);
        f.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
        String hoje = f.format(new java.util.Date(local * 1000));
        JSONObject H = o.getJSONObject("hourly"), D = o.getJSONObject("daily");
        JSONArray horas = H.getJSONArray("time"), dias = D.getJSONArray("time");
        Dia d = new Dia(); d.agora = (int) (local % 86400 / 3600);
        int n = -1; for (int i = 0; i < dias.length(); i++) if (dias.getString(i).equals(hoje)) n = i;
        if (n < 0) return null;
        d.nascer = hora(D.getJSONArray("sunrise").getString(n)); d.por = hora(D.getJSONArray("sunset").getString(n));
        int achadas = 0;
        for (int i = 0; i < horas.length(); i++) {
            String t = horas.getString(i); if (!t.startsWith(hoje)) continue;
            int h = Integer.parseInt(t.substring(11, 13)); achadas++;
            d.temps[h] = (int) Math.round(H.getJSONArray("temperature_2m").getDouble(i));
            d.codigos[h] = ceu(H.getJSONArray("weather_code").getInt(i), nuvem(H, "low", i), nuvem(H, "mid", i), nuvem(H, "high", i));
            d.chuvas[h] = H.getJSONArray("precipitation_probability").optInt(i, 0);
            d.ventos[h] = (int) Math.round(H.getJSONArray("wind_speed_10m").optDouble(i, 9));
        }
        return achadas < 23 ? null : d;
    }
    /** Cobertura em %, ou -1 se a previsão não trouxe. */
    private static int nuvem(JSONObject horas, String altura, int i) { JSONArray a = horas.optJSONArray("cloud_cover_" + altura); return a == null || a.isNull(i) ? -1 : a.optInt(i, -1); }

    /**
     * Refaz os códigos de céu (0 a 3) pelas nuvens baixas e médias. O código da API conta nuvens altas e finas
     * como céu coberto, mesmo quando se vê o sol; aqui elas pesam um quarto. Nunca deixa o céu mais fechado que na API.
     */
    static int ceu(int codigo, int baixas, int medias, int altas) {
        if (codigo > 3 || baixas < 0 || medias < 0 || altas < 0) return codigo;
        double coberto = 100 - 100 * (1 - baixas / 100.0) * (1 - medias / 100.0) * (1 - .25 * altas / 100.0);
        return Math.min(codigo, coberto < 15 ? 0 : coberto < 35 ? 1 : coberto < 80 ? 2 : 3);
    }
    private static float hora(String iso) { return Integer.parseInt(iso.substring(11, 13)) + Integer.parseInt(iso.substring(14, 16)) / 60f; }

    // ---------- rede (nunca na thread principal) ----------
    /**
     * Atualiza a previsão. Se segue a localização e recebe uma espera, confere antes onde o celular está.
     * Devolve false se a localização não foi encontrada; nesse caso a previsão continua a do último lugar.
     */
    static boolean atualizar(Context c, long agora, long espera) throws IOException, JSONException {
        int v = versao(c); Lugar antes = lugar(c), l = antes; boolean achou = true, daqui = dados(c).getBoolean("daqui", false);
        if (espera > 0 && segue(c)) {
            android.location.Location p = Local.achar(c, espera); achou = p != null;
            if (achou) { l = Local.lugar(c, p, antes, daqui); daqui = true; }
        }
        if (l == antes && !velho(c, agora)) return achou;
        String s = baixar(String.format(Locale.US, "https://api.open-meteo.com/v1/forecast?latitude=%.2f&longitude=%.2f&hourly=temperature_2m,weather_code,precipitation_probability,wind_speed_10m,cloud_cover_low,cloud_cover_mid,cloud_cover_high&daily=sunrise,sunset&timezone=auto&forecast_days=2", l.lat, l.lon));
        if (ler(new JSONObject(s), agora) == null) throw new JSONException("previsão sem o dia de hoje");
        guardar(c, v, l, daqui, s, agora); return achou;
    }
    /** Lugar e previsão mudam juntos, para o nome nunca aparecer com o tempo de outra cidade. */
    static void guardar(Context c, int v, Lugar l, boolean daqui, String s, long agora) {
        if (v == versao(c)) dados(c).edit().putString("nome", l.nome).putString("lat", "" + l.lat).putString("lon", "" + l.lon).putBoolean("daqui", daqui).putString("previsao", s).putLong("quando", agora).commit();
    }

    static List<Lugar> cidades(String nome) throws IOException, JSONException {
        JSONArray r = new JSONObject(baixar("https://geocoding-api.open-meteo.com/v1/search?count=8&language=pt&name=" + URLEncoder.encode(nome, "UTF-8"))).optJSONArray("results");
        List<Lugar> saida = new ArrayList<>();
        for (int i = 0; r != null && i < r.length(); i++) {
            JSONObject o = r.getJSONObject(i); Lugar l = new Lugar();
            l.nome = o.getString("name"); l.lat = o.getDouble("latitude"); l.lon = o.getDouble("longitude");
            String a = o.optString("admin1", ""), b = o.optString("country", ""); l.detalhe = a.isEmpty() || b.isEmpty() ? a + b : a + ", " + b;
            saida.add(l);
        }
        return saida;
    }

    private static String baixar(String url) throws IOException {
        HttpURLConnection u = (HttpURLConnection) new URL(url).openConnection();
        u.setConnectTimeout(4000); u.setReadTimeout(4000);
        try {
            if (u.getResponseCode() != 200) throw new IOException("HTTP " + u.getResponseCode());
            InputStream in = u.getInputStream(); ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[8192];
            for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n);
            return o.toString("UTF-8");
        } finally { u.disconnect(); }
    }

    private Clima() {}
}
