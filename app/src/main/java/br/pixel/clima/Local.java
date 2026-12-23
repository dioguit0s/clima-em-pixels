package br.pixel.clima;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Looper;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** Onde o celular está. Usa só a localização aproximada, que basta para a previsão. */
final class Local {
    static final String APROXIMADA = Manifest.permission.ACCESS_COARSE_LOCATION;
    /** Permissão separada desde o Android 10 para o widget ler a localização com o app fechado. */
    static final String SEMPRE = "android.permission.ACCESS_BACKGROUND_LOCATION";
    private static final long MINUTO = 60000L;

    static boolean pode(Context c) { return c.checkSelfPermission(APROXIMADA) == PackageManager.PERMISSION_GRANTED; }
    static boolean podeSempre(Context c) { return pode(c) && (Build.VERSION.SDK_INT < 29 || c.checkSelfPermission(SEMPRE) == PackageManager.PERMISSION_GRANTED); }

    /** Espera até o limite por uma posição. Nunca chamar na thread principal. Devolve null se não conseguir. */
    static Location achar(Context c, long espera) {
        final LocationManager g = (LocationManager) c.getSystemService(Context.LOCATION_SERVICE);
        if (g == null || !pode(c)) return null;
        Location ultima = ultima(g);
        if (ultima != null && idade(ultima) < 10 * MINUTO) return ultima;
        final Location[] nova = new Location[1]; final CountDownLatch fim = new CountDownLatch(1);
        LocationListener ouvido = new LocationListener() {
            @Override public void onLocationChanged(Location l) { if (l != null && nova[0] == null) { nova[0] = l; fim.countDown(); } }
            @Override public void onStatusChanged(String p, int s, Bundle b) {}
            @Override public void onProviderEnabled(String p) {}
            @Override public void onProviderDisabled(String p) {}
        };
        boolean pediu = false;
        for (String p : new String[]{"fused", LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER}) {
            try { if (g.getAllProviders().contains(p) && g.isProviderEnabled(p)) { g.requestLocationUpdates(p, 0, 0, ouvido, Looper.getMainLooper()); pediu = true; } }
            catch (SecurityException | IllegalArgumentException e) { /* antes do Android 12, o GPS exige a permissão precisa */ }
        }
        try { if (pediu) fim.await(espera, TimeUnit.MILLISECONDS); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        g.removeUpdates(ouvido);
        if (nova[0] != null) return nova[0];
        return ultima != null && idade(ultima) < 120 * MINUTO ? ultima : null;
    }
    private static Location ultima(LocationManager g) {
        Location boa = null;
        for (String p : g.getAllProviders()) try { Location l = g.getLastKnownLocation(p); if (l != null && (boa == null || l.getTime() > boa.getTime())) boa = l; } catch (SecurityException e) { /* provedor não permitido */ }
        return boa;
    }
    private static long idade(Location l) { return Math.abs(System.currentTimeMillis() - l.getTime()); }

    /** O lugar da previsão para essa posição. Mantém o atual quando o celular andou menos de 3 km. */
    static Clima.Lugar lugar(Context c, Location l, Clima.Lugar atual, boolean atualVeioDaqui) {
        float[] d = new float[1]; Location.distanceBetween(l.getLatitude(), l.getLongitude(), atual.lat, atual.lon, d);
        if (atualVeioDaqui && d[0] < 3000 && !atual.nome.equals(SEM_NOME)) return atual;
        Clima.Lugar n = new Clima.Lugar();
        n.lat = Math.round(l.getLatitude() * 100) / 100.0; n.lon = Math.round(l.getLongitude() * 100) / 100.0; // cerca de 1 km
        n.nome = cidade(c, l); return n;
    }
    static final String SEM_NOME = "Minha localização";
    private static String cidade(Context c, Location l) {
        try {
            List<Address> r = new Geocoder(c, new Locale("pt", "BR")).getFromLocation(l.getLatitude(), l.getLongitude(), 3);
            if (r != null) {
                for (Address a : r) if (a.getLocality() != null) return a.getLocality();
                for (Address a : r) if (a.getSubAdminArea() != null) return a.getSubAdminArea(); // no Brasil o município costuma vir aqui
            }
        } catch (java.io.IOException | RuntimeException e) { /* sem serviço de nomes: a previsão funciona mesmo assim */ }
        return SEM_NOME;
    }

    private Local() {}
}
