package br.pixel.clima;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Build;
import android.os.Bundle;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.WindowManager;
import android.widget.RemoteViews;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * O widget. A tela inicial não roda código do app, então a animação é um ciclo de quadros prontos
 * que um ViewFlipper troca sozinho.
 */
public class WidgetClima extends AppWidgetProvider {
    static final String HORA = "br.pixel.clima.HORA", VIRADA = "br.pixel.clima.VIRADA";
    /** Igual ao flipInterval de widget.xml, em segundos. */
    static final float PASSO = .17f;
    static final int QUADROS = 16;
    /** Raio dos cantos em dp, igual ao de cartao.xml. */
    private static final float CANTO = 24;
    private static final long ESPIADA = 2 * 60000L; // tempo mostrando a hora tocada antes de voltar para agora
    private static final ExecutorService FILA = Executors.newSingleThreadExecutor();

    @Override public void onReceive(final Context c, final Intent i) {
        final String a = i.getAction();
        if (HORA.equals(a)) {
            Clima.dados(c).edit().putInt("hora", i.getIntExtra("h", 0)).putLong("tocada", System.currentTimeMillis()).commit();
            trabalhar(c, false);
        } else if (VIRADA.equals(a) || AppWidgetManager.ACTION_APPWIDGET_UPDATE.equals(a)) trabalhar(c, true);
        else if (AppWidgetManager.ACTION_APPWIDGET_OPTIONS_CHANGED.equals(a)) trabalhar(c, false);
        else super.onReceive(c, i);
    }

    @Override public void onDisabled(Context c) { ((AlarmManager) c.getSystemService(Context.ALARM_SERVICE)).cancel(alarme(c)); }

    private void trabalhar(Context contexto, final boolean rede) {
        final Context c = contexto.getApplicationContext(); final PendingResult r = goAsync();
        FILA.execute(new Runnable() { @Override public void run() {
            try {
                long agora = System.currentTimeMillis();
                boolean busca = rede && Clima.velho(c, agora) && ids(c).length > 0;
                if (!busca || Clima.dia(c, agora) == null) desenharTodos(c, busca);
                if (busca) {
                    try { Clima.atualizar(c, agora, Local.podeSempre(c) ? 6000 : 0); } catch (Exception e) { Log.w("Clima", "previsão não atualizada", e); }
                    desenharTodos(c, false);
                }
            } finally { if (r != null) r.finish(); }
        } });
    }

    static int[] ids(Context c) { return AppWidgetManager.getInstance(c).getAppWidgetIds(new ComponentName(c, WidgetClima.class)); }

    /** Redesenha tudo em segundo plano. Usado pela tela do app quando a cidade muda. */
    static void atualizar(final Context contexto) {
        final Context c = contexto.getApplicationContext();
        FILA.execute(new Runnable() { @Override public void run() { desenharTodos(c, false); } });
    }

    static void desenharTodos(Context c, boolean buscando) {
        int[] ids = ids(c); if (ids.length == 0) return;
        AppWidgetManager w = AppWidgetManager.getInstance(c); long agora = System.currentTimeMillis();
        for (int id : ids) {
            Bundle o = w.getAppWidgetOptions(id);
            // Se a tela inicial recusar o ciclo inteiro por memória, tenta mais leve e por fim um quadro parado.
            for (int n : new int[]{QUADROS, QUADROS / 2, 1}) {
                try { w.updateAppWidget(id, montar(c, o, agora, n, buscando)); break; }
                catch (RuntimeException e) { Log.w("Clima", "widget recusado com " + n + " quadros", e); }
            }
        }
        agendar(c, agora);
    }

    static RemoteViews montar(Context c, Bundle o, long agora, int quadros, boolean buscando) {
        DisplayMetrics d = new DisplayMetrics(); ((WindowManager) c.getSystemService(Context.WINDOW_SERVICE)).getDefaultDisplay().getRealMetrics(d);
        int lw = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0), lh = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0);
        float larg = (lw > 0 ? lw : 320) * d.density, alt = (lh > 0 ? lh : 340) * d.density;
        // Um ponto da arte ocupa um número inteiro de pixels; a cena ganha ou perde campo conforme o formato
        int u = Math.max(1, Math.round((float) Math.sqrt(larg * alt / 40000)));
        while (u > 1 && (larg / u < 150 || alt / u < 130)) u--;
        int W = Math.max(150, Math.min(420, Math.round(larg / u))), H = Math.max(130, Math.min(420, Math.round(alt / u)));

        Clima.Dia dia = Clima.dia(c, agora); int h = 0; Cena.Momento m;
        if (dia == null) { m = new Cena.Momento(); m.hora = 10; m.temp = 20; m.vazio = true; m.texto = buscando ? "Buscando previsão" : "Sem previsão. Toque para abrir"; }
        else { h = espiando(c, agora) ? Clima.dados(c).getInt("hora", dia.agora) : dia.agora; m = dia.momento(h); }

        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
        v.removeAllViews(R.id.filme);
        // O Android limita os bitmaps de um widget a 1,5 tela (4 bytes por pixel); RGB_565 gasta 2
        double teto = .72 * 1.5 * 4 * d.widthPixels * d.heightPixels / Math.max(1, ids(c).length);
        // Cantos: do Android 12 em diante o próprio sistema recorta pelo fundo arredondado do widget.
        // Antes disso não há esse comando, então os cantos saem transparentes no desenho, que gasta o dobro de memória.
        boolean recorte = Build.VERSION.SDK_INT >= 31;
        if (recorte) v.setBoolean(android.R.id.background, "setClipToOutline", true);
        int k = u; while (k > 1 && (recorte ? 2.0 : 4.0) * W * H * k * k * quadros > teto) k--;
        Cena cena = new Cena(W, H, QUADROS * PASSO); int[] px = new int[W * H];
        for (int i = 0; i < quadros; i++) {
            cena.pintar(px, m, dia == null ? null : dia.temps, dia == null ? null : dia.chuvas, i * (QUADROS / quadros) * PASSO);
            RemoteViews q = new RemoteViews(c.getPackageName(), R.layout.quadro);
            q.setImageViewBitmap(R.id.quadro, ampliar(px, W, H, k, recorte ? 0 : CANTO * d.density * W / larg)); v.addView(R.id.filme, q);
        }
        int[] pal = Cena.paleta(m);
        v.setTextViewText(R.id.cidade, Clima.lugar(c).nome); v.setTextViewText(R.id.estado, m.texto);
        for (int id : new int[]{R.id.cidade, R.id.estado}) { v.setTextColor(id, pal[5]); }
        v.setContentDescription(R.id.filme, dia == null ? m.texto : Clima.lugar(c).nome + ", " + h + " horas, " + m.temp + " graus, " + m.texto);

        int imut = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        v.setOnClickPendingIntent(R.id.filme, PendingIntent.getActivity(c, 0, new Intent(c, TelaClima.class), imut));
        float sx = larg / W, sy = alt / H;
        v.setViewPadding(R.id.horas, (int) (cena.barraX(0) * sx), (int) (cena.painelY() * sy), (int) ((W - cena.barraX(24)) * sx), 0);
        v.setViewVisibility(R.id.horas, dia == null ? android.view.View.GONE : android.view.View.VISIBLE);
        for (int i = 0; i < 24; i++) {
            v.setOnClickPendingIntent(HORAS[i], PendingIntent.getBroadcast(c, 100 + i, new Intent(c, WidgetClima.class).setAction(HORA).putExtra("h", i), imut));
            v.setContentDescription(HORAS[i], "Ver " + i + " horas");
        }
        return v;
    }

    static Bitmap ampliar(int[] px, int W, int H, int k, float raio) {
        int[] g = new int[W * k * H * k];
        for (int y = 0; y < H; y++) {
            int l = y * k * W * k;
            for (int x = 0; x < W; x++) java.util.Arrays.fill(g, l + x * k, l + x * k + k, px[y * W + x]);
            for (int j = 1; j < k; j++) System.arraycopy(g, l, g, l + j * W * k, W * k);
        }
        int w = W * k, h = H * k, r = (int) Math.ceil(raio * k);
        for (int y = 0; y < r; y++) for (int x = 0; x < r; x++) {
            float a = r - x - .5f, b = r - y - .5f; if (a * a + b * b <= (float) r * r) continue;
            g[y * w + x] = g[y * w + w - 1 - x] = g[(h - 1 - y) * w + x] = g[(h - 1 - y) * w + w - 1 - x] = 0;
        }
        return Bitmap.createBitmap(g, w, h, r > 0 ? Bitmap.Config.ARGB_8888 : Bitmap.Config.RGB_565);
    }

    private static boolean espiando(Context c, long agora) { long t = agora - Clima.dados(c).getLong("tocada", 0); return Clima.dados(c).contains("hora") && t >= 0 && t < ESPIADA; }
    private static PendingIntent alarme(Context c) { return PendingIntent.getBroadcast(c, 1, new Intent(c, WidgetClima.class).setAction(VIRADA), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE); }
    /** Próxima troca de cena: fim da espiada ou virada da hora. Alarme inexato, não acorda o celular. */
    private static void agendar(Context c, long agora) {
        long q = espiando(c, agora) ? Clima.dados(c).getLong("tocada", agora) + ESPIADA + 500
            : agora - agora % 1800000L + 1803000L; // de meia em meia hora, o que cobre fusos quebrados
        ((AlarmManager) c.getSystemService(Context.ALARM_SERVICE)).set(AlarmManager.RTC, q, alarme(c));
    }

    private static final int[] HORAS = {R.id.h0, R.id.h1, R.id.h2, R.id.h3, R.id.h4, R.id.h5, R.id.h6, R.id.h7, R.id.h8, R.id.h9, R.id.h10, R.id.h11,
        R.id.h12, R.id.h13, R.id.h14, R.id.h15, R.id.h16, R.id.h17, R.id.h18, R.id.h19, R.id.h20, R.id.h21, R.id.h22, R.id.h23};
}
