package br.pixel.clima;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;

/** A mesma cena do widget, em movimento contínuo. Arrastar nas barras muda a hora. */
final class VistaClima extends View {
    interface AoEscolher { void hora(int h); }
    AoEscolher aoEscolher;
    private Cena cena;
    private Cena.Momento m = new Cena.Momento();
    private int[] temps, chuvas, novo, antes, tela;
    private Bitmap imagem;
    private long virada = -1;
    private int u = 1;
    private boolean arrastando;
    private final Paint nitido = new Paint();
    private final Rect destino = new Rect();

    VistaClima(Context c) { super(c); nitido.setFilterBitmap(false); m.hora = 10; m.temp = 20; m.vazio = true; }

    void mostrar(Cena.Momento momento, int[] t, int[] ch) {
        if (tela != null && !m.vazio) { System.arraycopy(tela, 0, antes, 0, tela.length); virada = SystemClock.uptimeMillis(); }
        m = momento; temps = t; chuvas = ch; invalidate();
    }

    @Override protected void onSizeChanged(int w, int h, int a, int b) {
        if (w < 1 || h < 1) return;
        u = Math.max(1, Math.round(Math.min(w / 190f, h / 200f)));
        while (u > 1 && (w / u < 150 || h / u < 130)) u--;
        cena = new Cena(Math.max(150, (w + u - 1) / u), Math.max(130, (h + u - 1) / u), 0);
        int n = cena.W * cena.H; novo = new int[n]; antes = new int[n]; tela = new int[n]; virada = -1;
        imagem = Bitmap.createBitmap(cena.W, cena.H, Bitmap.Config.ARGB_8888);
    }

    @Override protected void onDraw(Canvas g) {
        if (cena == null) return;
        long agora = SystemClock.uptimeMillis();
        cena.pintar(novo, m, temps, chuvas, agora % 3600000L / 1000f);
        float k = virada < 0 ? 1 : (agora - virada) / 420f;
        if (k >= 1) { System.arraycopy(novo, 0, tela, 0, novo.length); virada = -1; }
        else for (int y = 0, i = 0; y < cena.H; y++) for (int x = 0; x < cena.W; x++, i++) tela[i] = Cena.acaso(x >> 1, y >> 1) < k ? novo[i] : antes[i];
        imagem.setPixels(tela, 0, cena.W, 0, 0, cena.W, cena.H);
        destino.set(0, 0, cena.W * u, cena.H * u); g.drawBitmap(imagem, null, destino, nitido);
        postInvalidateDelayed(virada < 0 ? 70 : 30);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (cena == null || m.vazio) return false;
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { arrastando = e.getY() >= (cena.painelY() - 6) * u; if (arrastando) getParent().requestDisallowInterceptTouchEvent(true); }
        if (!arrastando) return false;
        int h = cena.horaEm(e.getX() / u); if (h != m.hora && aoEscolher != null) aoEscolher.hora(h);
        return true;
    }
}
