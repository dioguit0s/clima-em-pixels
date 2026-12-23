package br.pixel.clima;

/**
 * Cena em pixel art, toda desenhada por código. Não usa nada do Android: recebe um momento do dia
 * e preenche um int[] ARGB. Cada ponto tem um tom de 0 (escuro) a 5 (claro), convertido nas
 * 6 cores da paleta com dithering ordenado.
 */
public final class Cena {
    public static final class Momento {
        public int hora, temp, chuva;
        public boolean vazio;           // sem previsão: não desenha número nem barras
        public String cond = "parcial"; // limpo, parcial, nublado, neblina, chuva, tempestade, neve
        public String texto = "";
        public String fase = "dia";     // amanhecer, dia, entardecer, noite
        public float forca, vento = 9, nascer = 5.5f, por = 18.5f;
        String faixa() { return temp <= 12 ? "frio" : temp >= 28 ? "quente" : "ameno"; }
    }

    public final int W, H;
    /** Duração do ciclo em segundos. 0 = tempo livre (tela do app); no widget os quadros se repetem. */
    public final float ciclo;
    private final int mar, chao, agua;
    private final float[] buf;
    private final float[] serra, morro, mata, grama;
    private final float altura, cx;

    public Cena(int w, int h, float ciclo) {
        W = w; H = h; this.ciclo = ciclo;
        agua = h < 185 ? 30 : 44; chao = h - 54; mar = chao - agua;
        altura = Math.min(72, mar * .54f); cx = w * .42f;
        buf = new float[w * h];
        serra = new float[w]; morro = new float[w]; mata = new float[w]; grama = new float[w];
        float e = altura / 55;
        for (int x = 0; x < w; x++) {
            serra[x] = (9 + 17 * ruido(x / 26f + 4, 1) + 3 * ruido(x / 6f, 2)) * e;
            morro[x] = Math.max(domo(x, cx, 23 * e, 55 * e, 2.3, .62), Math.max(domo(x, cx + 31 * e, 27 * e, 27 * e, 2, .85), domo(x, cx - 28 * e, 19 * e, 16 * e, 2, .8))) + 1.6f * ruido(x / 3f, 9);
            int d = x - (w - 80);
            mata[x] = 2 + 3 * ruido(x / 4f, 5) + (d > 0 ? Math.min(1, d / 22f) * (9 + 7 * ruido(x / 7f, 6)) : 0) + (x < 44 ? (44 - x) / 4f : 0) + 2 * acaso(x, 3);
            grama[x] = acaso(x, 8) * acaso(x, 8) * 9 + ruido(x / 12f, 3) * 4;
        }
    }

    // ---------- paletas ----------
    private static int[] p(String s) { String[] a = s.split(" "); int[] r = new int[6]; for (int i = 0; i < 6; i++) r[i] = 0xFF000000 | Integer.parseInt(a[i], 16); return r; }
    private static final int[] AMANHECER = p("1d2447 5b3a6e b9527a f08a78 fcc79a fff1d2"), ENTARDECER = p("2b1630 6e2347 b93a44 ec6f3d fbb552 ffecb0"),
        DIA_AMENO = p("0f3040 145a7a 1f8fb0 6cc5cf bfe6d8 fff8df"), DIA_QUENTE = p("43202f a03a2f e0682f f6a03c fbd06c fff3c4"), DIA_FRIO = p("17233f 34507c 6585ad 9db7cf d2e0e6 fbfaf0"),
        NOITE_AMENA = p("0a1026 15254c 24427a 4571a3 93b5c9 fbeec2"), NOITE_QUENTE = p("160f2e 2d1f57 53337f 8a559f d49ab5 ffedc8"), NOITE_FRIA = p("08131f 123044 1f5068 4b8296 a3c8cd f2f7ea"),
        NUBLADO_AMENO = p("1b2b33 37505a 5d7b80 8ea7a3 c0cfc3 f1f0dc"), NUBLADO_QUENTE = p("2f2320 5f4337 936a50 c0966f e0c597 fbf1d6"), NUBLADO_FRIO = p("1b2436 3a4a63 62748d 93a3b5 c3cdd4 f3f2ea"),
        CHUVA = p("10222d 23434f 3f6a74 6d979a a9c4bb eef0d8"), CHUVA_QUENTE = p("132a26 27504a 45796a 7ba488 b9cda2 f6f1cd"), TEMPESTADE = p("14142a 2b2d4c 4a5074 7980a0 b4b7c4 fbf3cf"),
        NEBLINA = p("2c3440 556070 84909b aeb7ba d3d6d0 f6f2e4"), NEVE = p("1c2740 425a82 7f9abb b4c8da dde8ee ffffff"), CINZA_NOITE = p("0b1320 1a2a3b 2f4759 56707d 93a8a8 ebe7cc");

    public static int[] paleta(Momento m) {
        String f = m.faixa(); boolean noite = m.fase.equals("noite");
        if (m.cond.equals("limpo") || m.cond.equals("parcial")) {
            if (m.fase.equals("amanhecer")) return AMANHECER;
            if (m.fase.equals("entardecer")) return ENTARDECER;
            if (noite) return f.equals("frio") ? NOITE_FRIA : f.equals("quente") ? NOITE_QUENTE : NOITE_AMENA;
            return f.equals("frio") ? DIA_FRIO : f.equals("quente") ? DIA_QUENTE : DIA_AMENO;
        }
        if (m.cond.equals("tempestade")) return TEMPESTADE;
        if (noite) return CINZA_NOITE;
        if (m.cond.equals("chuva")) return f.equals("quente") ? CHUVA_QUENTE : CHUVA;
        if (m.cond.equals("neblina")) return NEBLINA;
        if (m.cond.equals("neve")) return NEVE;
        return f.equals("frio") ? NUBLADO_FRIO : f.equals("quente") ? NUBLADO_QUENTE : NUBLADO_AMENO;
    }

    // ---------- utilidades ----------
    private static final int[] BAYER = {0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5};
    private static final float PI = (float) Math.PI;
    private static float sin(double a) { return (float) Math.sin(a); }
    private static float cos(double a) { return (float) Math.cos(a); }
    private static float dist(float x, float y) { return (float) Math.sqrt(x * x + y * y); }
    private static float lerp(float a, float b, float k) { return a + (b - a) * k; }
    private static float prende(float v, float a, float b) { return v < a ? a : v > b ? b : v; }
    private static int chaoDe(float v) { int i = (int) v; return v < i ? i - 1 : i; }
    static float mod(float a, float b) { float r = a % b; return r < 0 ? r + b : r; }
    public static float acaso(int x, int y) { int n = x * 374761393 + y * 668265263; n = (n ^ n >>> 13) * 1274126177; return ((n ^ n >>> 16) & 0xFFFFFF) / 16777216f; }
    private static float ruido(float x, float y) {
        int a = chaoDe(x), b = chaoDe(y); float u = x - a, v = y - b; u = u * u * (3 - 2 * u); v = v * v * (3 - 2 * v);
        return lerp(lerp(acaso(a, b), acaso(a + 1, b), u), lerp(acaso(a, b + 1), acaso(a + 1, b + 1), u), v);
    }
    private static float fractal(float x, float y) { return ruido(x, y) * .55f + ruido(x * 2.1f + 7, y * 2.1f) * .3f + ruido(x * 4.3f, y * 4.3f + 3) * .15f; }
    private static float domo(float x, float c, float l, float a, double p, double q) { double u = Math.abs(x - c) / l; return u < 1 ? (float) (a * Math.pow(1 - Math.pow(u, p), q)) : 0; }
    private void ponto(float fx, float fy, float t) { int x = Math.round(fx), y = Math.round(fy); if (x >= 0 && x < W && y >= 0 && y < H) buf[y * W + x] = t; }
    private void caixa(float x, float y, int w, int h, float t) { for (int j = 0; j < h; j++) for (int i = 0; i < w; i++) ponto(x + i, y + j, t); }
    private void linha(float x0, float y0, float x1, float y1, float t) { int n = Math.max(1, Math.round(Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0)))); for (int i = 0; i <= n; i++) ponto(lerp(x0, x1, i / (float) n), lerp(y0, y1, i / (float) n), t); }

    // Movimentos que fecham o ciclo quando a animação se repete
    private float onda(float t, float w) { if (ciclo > 0) w = Math.max(1, Math.round(w * ciclo / (2 * PI))) * 2 * PI / ciclo; return t * w; }
    private float queda(float t, float v, float volta) { if (ciclo > 0) v = Math.max(1, Math.round(v * ciclo / volta)) * volta / ciclo; return t * v; }
    private float deriva(float t, float v) { return ciclo > 0 ? .5f * sin(2 * PI * t / ciclo) * Math.signum(v) : t * v; }

    /** Escurece o céu no canto da cidade, sem borda visível, para o texto claro ter contraste. */
    private float veu; // 0 a 1, conforme a claridade da cena
    private float sombra(float v, int x, int y) {
        float a = x / (W * .72f), b = Math.max(0, y - 8) / 58f, k = 1 - a * a - b * b;
        return k <= 0 || v < 1.2f ? v : lerp(v, 1.2f, veu * Math.min(1, k * 1.5f));
    }

    private void nuvem(float px, float base, float e, float alto, float baixo) {
        float[] b = {-13, -3, 6, -5, -7, 8, 5, -9, 9, 14, -4, 7, 21, -2, 4, -20, -1, 3};
        for (int y = Math.max(0, chaoDe(base - 19 * e)); y <= base && y < mar; y++) for (int x = Math.max(0, chaoDe(px - 25 * e)); x < px + 27 * e && x < W; x++) {
            float d = -9; for (int i = 0; i < 18; i += 3) d = Math.max(d, b[i + 2] * e - dist(x - px - b[i] * e, y - base - b[i + 1] * e));
            if (d > 0) buf[y * W + x] = lerp(alto, baixo, prende((y - base + 13 * e) / (13 * e), 0, 1) + (ruido((x - px + 60) / 4, y / 3f) - .5f) * .5f) - (d < 1 ? .3f : 0);
            if (d > 0) buf[y * W + x] = sombra(buf[y * W + x], x, y);
        }
    }

    private void coqueiro(float x, float y, float alt, float inclina, float copa, int s, float t, float vento, float tom) {
        boolean grande = alt > 34; float topo = x + inclina + sin(onda(t, 1.2f)) * vento * 1.4f, px = x;
        for (int i = 0; i <= alt; i++) {
            float k = i / alt; px = lerp(x, topo, k * k); int l = grande ? (k > .5 ? 2 : 3) : 1;
            for (int j = 0; j < l; j++) ponto(px + j, y - i, tom);
            if (grande && i % 5 == 0) ponto(px - 1, y - i, tom);
        }
        float cy = y - alt; int folhas = grande ? 8 : 7;
        for (int f = 0; f < folhas; f++) {
            float a = PI * (.93f + 1.14f * f / (folhas - 1)), bal = sin(onda(t, 1.7f) + f) * vento * .07f, c = copa * (.85f + .3f * acaso(f, s));
            float dx = cos(a + bal), dy = sin(a + bal) * .95f;
            for (int i = 0; i < c * 2; i++) {
                float k = i / (c * 2), fx = px + 1 + dx * i / 2 + vento * k * k * 2.5f, fy = cy + dy * i / 2 + k * k * c * .8f;
                ponto(fx, fy, tom);
                if (grande) { // folíolos pendurados, separados para a folha ficar vazada
                    if (k < .92f) ponto(fx, fy + 1, tom);
                    if (i % 4 == 0 && k > .12f) { float q = c * .3f * sin(PI * Math.min(1, k * .9f + .12f)); for (int j = 1; j <= q; j++) ponto(fx + dx * j * .45f, fy + j, tom); }
                } else if (i % 3 == 0 && k > .3f) ponto(fx, fy + 1, tom);
            }
        }
        if (grande) { caixa(px - 1, cy + 1, 3, 3, tom); caixa(px + 2, cy + 2, 2, 2, tom); }
    }

    // ---------- a cena ----------
    private void desenhar(Momento m, float t) {
        final boolean noite = m.fase.equals("noite"), aurora = m.fase.equals("amanhecer") || m.fase.equals("entardecer");
        final boolean aberto = m.cond.equals("limpo") || m.cond.equals("parcial"), raios = m.cond.equals("tempestade"), chove = m.cond.equals("chuva") || raios;
        final boolean nevoa = m.cond.equals("neblina"), neve = m.cond.equals("neve"), frio = m.faixa().equals("frio"), quente = m.faixa().equals("quente");
        final float vento = prende(m.vento / 16, .35f, 2) * (raios ? 1.5f : 1), e = altura / 55, larg = W / 192f;
        float ceuA = 2.3f, ceuB = 3.8f;
        if (noite) { ceuA = .55f; ceuB = aberto ? 2.3f : 1.7f; } else if (aurora && aberto) { ceuA = 1.6f; ceuB = 4.3f; } else if (aberto) { ceuA = 2; ceuB = 3.7f; }
        else if (raios) { ceuA = .9f; ceuB = 2.8f; } else if (chove) { ceuA = 1.5f; ceuB = 3.2f; } else if (nevoa) { ceuA = 3; ceuB = 4.3f; }

        veu = noite || raios ? 0 : neve || nevoa || m.cond.equals("nublado") ? .85f : .4f;
        // Sol ou lua percorrem um arco e desviam do número grande
        float f = noite ? mod(m.hora - m.por, 24) / mod(m.nascer - m.por, 24) : (m.hora - m.nascer) / (m.por - m.nascer);
        f = prende(f, .04f, .96f);
        final int raio = noite ? 8 : quente ? 11 : frio ? 8 : 10;
        final float ax = 26 + (W - 52) * f; float ay0 = mar * (.81f - .54f * sin(PI * f));
        if (ax + raio + 5 > W - 10 - larguraNumero(m)) ay0 = Math.max(ay0, 46 + raio);
        final float ay = ay0; final boolean astro = aberto || (nevoa && !noite);

        float al = noite ? 34 : quente ? 62 + 3 * sin(onda(t, 1.5f)) : 46, da = deriva(t, .035f) * (ciclo > 0 ? .25f : vento);
        for (int y = 0; y < mar; y++) {
            float g = lerp(ceuA, ceuB, (float) Math.pow(y / (float) mar, 1.25));
            for (int x = 0; x < W; x++) {
                float v = g;
                if (astro) { float d = dist(x - ax, y - ay); if (d < al) { float k = 1 - d / al; v += k * (float) Math.sqrt(k) * (noite ? 1.5f : 1.9f); } }
                if (!aberto && !nevoa) v += (fractal(x / 30f + da, y / 11f) - .5f) * (raios ? 3.4f : 2.6f);
                buf[y * W + x] = sombra(prende(v, 0, 4.7f), x, y);
            }
        }
        if (noite && aberto) {
            for (int i = 0; i < 70 * larg; i++) {
                float x = chaoDe(acaso(i, 1) * W), y = chaoDe(acaso(i, 2) * mar * .8f), b = sin(onda(t, 1 + acaso(i, 3) * 2) + i);
                if (b > -.6f) ponto(x, y, b > .5f ? 5 : 3.5f);
                if (i < 5 && b > .6f) { ponto(x + 1, y, 3); ponto(x - 1, y, 3); ponto(x, y + 1, 3); ponto(x, y - 1, 3); }
            }
            float k = ciclo > 0 ? t / ciclo * 2.6f : t % 11;
            if (m.cond.equals("limpo") && k < .7f) for (int i = 0; i < 9; i++) ponto(W * .4f + k * 80 - i, mar * .2f + k * 34 - i * .43f, i < 3 ? 5 : 3);
        }
        if (astro) {
            for (int y = -raio - 1; y <= raio + 1; y++) for (int x = -raio - 1; x <= raio + 1; x++) {
                if (x * x + y * y > raio * raio + raio * .6f) continue;
                boolean cratera = noite && (dist(x + 3, y + 2) < 2.4f || dist(x - 3, y - 3) < 2 || dist(x - 2, y + 4) < 1.4f);
                ponto(ax + x, ay + y, cratera ? 4 : nevoa ? 4.75f : 5);
            }
            if (quente && !noite) for (int i = 0; i < 12; i++) { float a = i * PI / 6 + (ciclo > 0 ? 0 : t * .12f), r = raio + 4 + i % 2 * 2 + sin(onda(t, 2.4f) + i); for (int j = 0; j < 4; j++) ponto(ax + cos(a) * (r + j), ay + sin(a) * (r + j), 5); }
        }
        float na = 5, nb = 3.6f;
        if (noite) { na = 2.5f; nb = 1.2f; } else if (raios) { na = 2.6f; nb = .8f; } else if (chove) { na = 3.3f; nb = 1.7f; } else if (aurora) { na = 4.8f; nb = 2.9f; }
        float[][] nuvens = m.cond.equals("parcial") ? new float[][]{{20, .55f, .95f}, {118, .62f, .8f}, {176, .47f, 1.1f}, {74, .38f, .6f}}
            : m.cond.equals("limpo") ? new float[][]{{150, .68f, .5f}} : nevoa ? new float[0][] : new float[][]{{8, .47f, 1.4f}, {66, .34f, 1.2f}, {122, .57f, 1.3f}, {186, .51f, 1.5f}};
        for (int i = 0; i < nuvens.length; i++) { float d = ciclo > 0 ? 1.4f * sin(onda(t, 1) + i) : t * (1.1f + i * .35f) * vento; nuvem(mod(nuvens[i][0] * larg + d + 40, W + 80) - 40, nuvens[i][1] * mar, nuvens[i][2], na, nb); }
        if (raios && (ciclo > 0 ? t < ciclo * .13f : t % 5.2f < .42f)) {
            int n = ciclo > 0 ? m.hora : (int) (t / 5.2f); float x = W * (.24f + acaso(n, 4) * .5f), y = mar * .32f;
            for (int j = 0; j < mar; j++) for (int i = 0; i < W; i++) buf[j * W + i] += .5f * Math.max(0, 1 - Math.abs(i - x) / 70);
            for (int i = 0; y < mar - 8; i++) {
                float nx = x + (acaso(n * 31 + i, 5) - .5f) * 17, ny = y + 5 + acaso(i, n) * 6; linha(x, y, nx, ny, 5); linha(x + 1, y, nx + 1, ny, 5);
                if (i == 3 || i == 5) linha(nx, ny, nx + (i == 3 ? 13 : -11), ny + 12, 5); x = nx; y = ny;
            }
        }

        // Serra, morros e mata
        final int luz = ax < cx ? -1 : 1;
        for (int x = 0; x < W; x++) {
            float trem = quente && !noite && aberto ? sin(onda(t, 5) + x * .8f) * .9f : 0, c = x < cx + 20 * e ? cx : cx + 31 * e, u = (x - c) / (24 * e);
            for (int y = Math.max(0, mar - 80); y < mar; y++) {
                float a = mar - y + (mar - y < 36 * e ? trem : 0); int q = y * W + x;
                if (a < serra[x]) buf[q] = noite ? 1.35f : aurora ? 2.7f : aberto ? 2.9f : 2.3f;
                if (a < morro[x]) {
                    float risco = ruido(x / 2.2f, y / 13f) - .5f, h = a / e;
                    float v = (noite ? 1 : aberto ? 2 : 1.7f) + (aberto ? u * luz * .95f : u * -.35f) + risco * 1.5f - (h < 12 ? .4f : 0);
                    if ((neve || frio) && h > (neve ? 14 : 38) + 18 * risco) v = noite ? 3 : 4.5f + risco;
                    buf[q] = prende(v, noite ? .3f : .9f, 5);
                }
                if (a < mata[x]) buf[q] = neve && a > mata[x] - 2 ? (noite ? 3 : 4.6f) : (noite ? .35f : .8f) + (acaso(x, y) > .72f ? .8f : 0);
            }
            buf[(mar - 1) * W + x] = x > W - 88 ? (noite ? 2.4f : 4.3f) : .7f; if (x > W - 80) buf[(mar - 2) * W + x] = noite ? 2 : 4;
        }
        // Casa colonial, com janelas acesas e fumaça no frio
        final float hx = W - 54, hy = mar - 12; final boolean acesa = noite || frio || chove || aurora; final float palma = noite ? .2f : .8f;
        coqueiro(W - 61, mar - 2, 19, -3, 9, 3, t, vento * .5f, palma); coqueiro(W - 19, mar - 2, 25, 4, 10, 5, t, vento * .5f, palma);
        caixa(hx, hy, 27, 10, noite ? 2.6f : 5); caixa(hx, hy + 9, 27, 1, 2); caixa(hx + 21, hy - 9, 3, 6, noite ? 1 : 3);
        for (int i = 0; i < 6; i++) for (int x = -2 + i; x < 29 - i; x++) ponto(hx + x, hy - 1 - i, neve ? (noite ? 4 : 5) : (x + i) % 3 != 0 ? 2 : 1);
        for (int x : new int[]{3, 9, 20}) { caixa(hx + x - 1, hy + 2, 5, 5, noite ? 1 : 2); caixa(hx + x, hy + 3, 3, 3, acesa ? 5 : 0); ponto(hx + x + 1, hy + 4, acesa ? 3.5f : 1); }
        caixa(hx + 14, hy + 2, 4, 8, 1);
        if (frio) for (int i = 0; i < 13; i++) {
            float k = mod(i / 13f + (ciclo > 0 ? t / ciclo * 3 / 13 : t * .09f), 1), r = 1 + k * 2.6f, x = hx + 22 + k * 12 * vento + sin(k * 9) * 1.5f, y = hy - 10 - k * 23;
            for (int a = -3; a <= 3; a++) for (int b = -3; b <= 3; b++) if (a * a + b * b < r * r && acaso(a * 7 + b, 60) > k * .6f) ponto(x + a, y + b, noite ? 3 : 4.6f);
        }
        if (quente && !noite && !chove) { // guarda-sol
            float gx = W - 74; int gy = mar - 11;
            int[] meia = {2, 4, 6, 7}; for (int j = 0; j < 4; j++) for (int x = -meia[j]; x <= meia[j]; x++) ponto(gx + x, gy + j, (x + 9) / 3 % 2 == 0 ? 5 : 3);
            linha(gx, gy + 4, gx, mar - 2, 1); caixa(gx + 4, mar - 4, 6, 1, 5); ponto(gx + 10, mar - 5, 5);
        }
        if (nevoa || (chove && m.forca > .8f)) {
            float alvo = noite ? 2.3f : nevoa ? 4.1f : 2.6f, q = nevoa ? .95f : .55f, d1 = deriva(t, -.12f), d2 = deriva(t, .07f);
            for (int y = mar * 2 / 5; y < mar; y++) for (int x = 0; x < W; x++) { int i = y * W + x; float n = ruido(x / 34f + d1, y / 7f) * .8f + ruido(x / 13f + d2, y / 4f) * .35f; buf[i] = lerp(buf[i], alvo, prende(n * 1.5f - .25f, 0, 1) * q); }
        }

        // Água: espelho da cena de cima, com ondulação
        final float razao = (mar - 4) / (float) (agua + 6) * .92f, o1 = onda(t, 2.1f), d1 = deriva(t, .35f), d2 = deriva(t, -.25f), d3 = deriva(t, .6f), d4 = ciclo > 0 ? .4f * cos(2 * PI * t / ciclo) : t * .25f;
        for (int y = mar; y < chao + 6; y++) {
            int d = y - mar, sy = Math.max(0, mar - 2 - (int) (d * Math.min(1.75f, razao))); float am = .4f + d * .055f * (.6f + vento * .5f), raia = 3 + d * .24f + 3 * ruido(y, 4);
            for (int x = 0; x < W; x++) {
                int o = Math.round(sin(y * 1.7f + o1 + ruido(x / 14f, y) * 5) * am); float v = buf[sy * W + (int) prende(x + o, 0, W - 1)];
                float n = ruido(x / (5 + d * .16f) + (y % 2 == 0 ? d1 : d2), y * .83f), r = lerp(v, noite ? 1.1f : aberto ? 2.6f : 2.2f, .4f) - .35f;
                if (n > .72f) r += noite ? .7f : 1.1f; else if (n < .24f) r -= .6f;
                if (astro && !nevoa) { float k = Math.abs(x - ax + o); if (k < raia && ruido(x / 4f + d3, y * .9f + d4) > .36f + k / raia * .3f) r = 5; }
                buf[y * W + x] = prende(r, noite ? .3f : .7f, 5);
            }
        }
        if (chove) for (int i = 0; i < (6 + 16 * m.forca) * larg; i++) {
            float c = queda(t, 1.6f, 1) + acaso(i, 11); int n = (int) c; float k = c - n; if (ciclo > 0) n %= Math.max(1, Math.round(1.6f * ciclo));
            float x = acaso(i, n) * W, y = mar + 5 + acaso(n, i + 50) * (agua - 8), r = 1 + k * 4;
            if (k < .75f) for (int a = 0; a < 12; a++) ponto(x + cos(a * PI / 6) * r, y + sin(a * PI / 6) * r * .4f, 4);
        }
        // Jangada: recolhe a vela na chuva e some na tempestade
        if (!raios) {
            float bx = W * .32f + (ciclo > 0 ? 0 : sin(t * .11f) * 9), by = mar + agua * .45f + Math.round(sin(onda(t, 1.5f)) * .8f); boolean vela = !chove && !neve; float tv = noite ? 3.4f : 5;
            if (vela) for (int i = 0; i < 17; i++) { int l = Math.round((1 - (float) Math.pow(i / 17f, 1.4)) * 11 * (.9f + .1f * sin(onda(t, 1) + i / 5f))); for (int j = 0; j < l; j++) ponto(bx + j - 1, by - 3 - i, j > l - 3 ? tv - 1 : tv); }
            linha(bx - 2, by - 2, bx - 1, by - (vela ? 21 : 12), 0);
            caixa(bx - 9, by - 1, 21, 2, 0); caixa(bx - 7, by + 1, 18, 1, 0); ponto(bx - 10, by - 2, 0); ponto(bx + 12, by - 2, 0);
            int passo = ciclo > 0 ? (int) (t / ciclo * 9) : (int) (t * 3);
            for (int i = 0; i < 7; i++) if ((i + passo) % 3 != 0) linha(bx - 6 + i, by + 3 + i, bx + 9 - i, by + 3 + i, .8f);
        }
        if (!noite && !chove && !neve && !nevoa) for (int i = 0; i < 4; i++) { // gaivotas
            float x = ciclo > 0 ? W * .27f + i * 9 + acaso(i, 2) * 5 : mod(t * 5 + i * 11 + acaso(i, 2) * 9, W + 60) - 30, y = mar * .47f + i % 2 * 5 + sin(onda(t, .6f) + i) * 2; int b = sin(onda(t, 6) + i * 2) > 0 ? -1 : 1;
            ponto(x, y, .5f); ponto(x - 1, y + Math.min(0, b), .5f); ponto(x + 1, y + Math.min(0, b), .5f); ponto(x - 2, y + b, .5f); ponto(x + 2, y + b, .5f);
        }

        // Primeiro plano
        coqueiro(9, chao + 5, (chao - mar) + 20 * e + 6, 13, 24 * Math.min(1, e + .1f), 1, t, vento, 0);
        for (int x = 0; x < W; x++) {
            float topo = chao + 3 - 5 * ruido(x / 21f, 7) - (x > W - 42 ? (x - W + 42) / 9f : 0);
            for (int y = (int) topo; y < H; y++) buf[y * W + x] = neve && y < topo + 5 * ruido(x / 9f, 12) ? (noite ? 3 : 4.6f) : 0;
            for (int i = 0; i < grama[x]; i++) ponto(x + sin(onda(t, 1.4f) + x / 9f) * vento * i * i / 27f, topo - i, 0);
        }
        int[][] taboas = {{W - 31, 22}, {W - 23, 30}, {W - 16, 26}, {W - 8, 19}, {W - 38, 15}, {40, 13}, {46, 17}};
        for (int[] b : taboas) { float s = sin(onda(t, 1.1f) + b[0]) * vento * 1.3f, a = b[1] * Math.min(1, e + .15f); for (int i = 0; i < a; i++) ponto(b[0] + s * (i / a) * (i / a), chao - i, 0); caixa(b[0] + s * .8f - .5f, chao - a + 2, 2, 5, 0); }
        if (noite && quente && !chove) for (int i = 0; i < 12; i++) if (sin(onda(t, 1.3f) + i * 2.2f) > .1f) { // vaga-lumes
            float x = 45 + acaso(i, 20) * (W - 52) + sin(onda(t, .5f) + i) * 5, y = mar + 12 + acaso(i, 21) * (agua - 14) + cos(onda(t, .7f) + i) * 3; ponto(x, y, 5); ponto(x + 1, y, 4);
        }

        if (chove) { // a chuva some antes do painel
            int n = (int) ((26 + 120 * m.forca) * larg); float inc = .12f + vento * .13f, volta = chao + 20;
            for (int i = 0; i < n; i++) {
                float y = mod(acaso(i, 31) * volta + queda(t, 120 + 60 * acaso(i, 30), volta), volta) - 10, x = mod(acaso(i, 32) * (W + 40) - y * inc, W + 40) - 10, c = 3 + 5 * acaso(i, 33) * (.4f + m.forca);
                for (int j = 0; j < c; j++) if (y + j < chao) ponto(x - j * inc, y + j, i % 3 != 0 ? 3.6f : 5);
            }
        }
        if (neve) for (int i = 0; i < (50 + 130 * m.forca) * larg; i++) {
            float volta = chao + 10, y = mod(acaso(i, 41) * volta + queda(t, 9 + 15 * acaso(i, 40), volta), volta) - 4, x = mod(acaso(i, 42) * W + sin(onda(t, .9f) + i) * 3 + (ciclo > 0 ? 0 : t * vento * 5), W);
            if (y < chao) { ponto(x, y, 5); if (i % 5 == 0) caixa(x, y, 2, 2, 5); }
        }
    }

    // ---------- letras: matriz 5x7, ampliada 4x com Scale2x para arredondar os cantos ----------
    private static final String TECLAS = "0123456789-°h";
    private static final String[] FONTE = {"01110100011000110001100011000101110", "00100011000010000100001000010001110", "01110100010000100110010001000011111", "01110100010000100110000011000101110", "00010001100101010010111110001000010", "11111100001111000001000011000101110", "01110100001000011110100011000101110", "11111000010001000010001000010000100", "01110100011000101110100011000101110", "01110100011000101111000010000101110", "00000000000000001110000000000000000", "01100100101001001100000000000000000", "10000100001011011001100011000110001"};
    private static final boolean[][][] GRANDES = new boolean[TECLAS.length()][][];
    static {
        for (int c = 0; c < FONTE.length; c++) {
            boolean[][] g = new boolean[7][5]; for (int i = 0; i < 35; i++) g[i / 5][i % 5] = FONTE[c].charAt(i) == '1';
            GRANDES[c] = dobra(dobra(g));
        }
    }
    private static boolean le(boolean[][] g, int x, int y) { return y >= 0 && y < g.length && x >= 0 && x < g[0].length && g[y][x]; }
    private static boolean[][] dobra(boolean[][] g) {
        int h = g.length, w = g[0].length; boolean[][] o = new boolean[h * 2][w * 2];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            boolean q = g[y][x], a = le(g, x, y - 1), b = le(g, x + 1, y), c = le(g, x - 1, y), d = le(g, x, y + 1);
            o[2 * y][2 * x] = c == a && c != d && a != b ? a : q; o[2 * y][2 * x + 1] = a == b && a != c && b != d ? b : q;
            o[2 * y + 1][2 * x] = d == c && d != b && c != a ? c : q; o[2 * y + 1][2 * x + 1] = b == d && b != a && d != c ? d : q;
        }
        return o;
    }
    private static int larguraNumero(Momento m) { return m.vazio ? 0 : (m.temp + "°").length() * 23 - 6; }
    private void numero(Momento m) {
        String s = m.temp + "°"; int x = W - 10 - larguraNumero(m);
        for (int c = 0; c < s.length(); c++, x += 23) { boolean[][] g = GRANDES[TECLAS.indexOf(s.charAt(c))]; for (int k = 2; k >= 0; k--) for (int j = 0; j < 28; j++) for (int i = 0; i < 20; i++) if (g[j][i]) ponto(x + i + k, 12 + j + k, k == 0 ? 5 : 0); }
    }
    private void miudo(String s, float centro, int y, float tom) {
        int x = Math.round(prende(centro - (s.length() * 6 - 1) / 2f, 4, W - 3 - s.length() * 6));
        for (int c = 0; c < s.length(); c++, x += 6) { String g = FONTE[TECLAS.indexOf(s.charAt(c))]; for (int i = 0; i < 35; i++) if (g.charAt(i) == '1') ponto(x + i % 5, y + i / 5, tom); }
    }

    // ---------- 24 horas: altura = temperatura, barra pontilhada = chuva provável ----------
    /** Início da barra da hora h, em pontos da cena. h = 24 dá o fim do gráfico. */
    public float barraX(int h) { return 14 + h * (W - 26) / 24f; }
    /** Primeira linha da faixa de baixo, onde se escolhe a hora. */
    public int painelY() { return chao; }
    public int horaEm(float x) { return (int) prende((x - 14) / ((W - 26) / 24f), 0, 23); }
    private void barras(Momento m, int[] temps, int[] chuvas) {
        int a = 99, b = -99; for (int v : temps) { a = Math.min(a, v); b = Math.max(b, v); }
        int base = H - 15, grossura = Math.max(4, (int) ((W - 26) / 24f) - 2);
        for (int i = 0; i < 24; i++) {
            if (i == m.hora) continue;
            int k = Math.max(1, Math.round((3 + 15f * (temps[i] - a) / Math.max(1, b - a)) * (Math.abs(i - m.hora) == 1 ? .35f : 1)));
            for (int y = 0; y < k; y++) for (int x = 0; x < grossura; x++) if (chuvas[i] < 50 || (x + y) % 2 == 1) ponto((int) barraX(i) + x, base - y, i < m.hora ? 3 : 2);
        }
        for (int i = 0; i < 24; i += 6) miudo(i + "h", barraX(i) + grossura / 2f, H - 11, 3);
        float px = (int) barraX(m.hora) + grossura / 2, py = base - 6; miudo(m.hora + "h", px, H - 38, 5);
        for (int y = -7; y <= 7; y++) for (int x = -7; x <= 7; x++) {
            float d = dist(x, y); boolean q;
            if (m.cond.equals("chuva") || m.cond.equals("tempestade")) q = y > -1 ? dist(x, y - 1) < 5.4f : Math.abs(x) < (y + 8) * .72f;
            else if (m.cond.equals("neve")) q = d < 6.5f && (x == 0 || y == 0 || Math.abs(x) == Math.abs(y)) || d < 2.3f;
            else if (m.cond.equals("nublado") || m.cond.equals("neblina")) q = y < 5 && (dist(x + 3, y - 1) < 4 || dist(x - 1, y + 1) < 4.6f || dist(x - 4, y - 2) < 3.2f);
            else q = m.fase.equals("noite") ? d < 6.5f && dist(x - 3.4f, y + 2) > 5.2f : d < 6.4f;
            if (q) ponto(px + x, py + y, 5);
        }
    }

    /** Pinta um quadro. temps e chuvas têm 24 valores, ou são null quando ainda não há previsão. */
    public void pintar(int[] saida, Momento m, int[] temps, int[] chuvas, float t) {
        desenhar(m, t);
        if (!m.vazio) { numero(m); barras(m, temps, chuvas); }
        int[] pal = paleta(m);
        for (int y = 0, i = 0; y < H; y++) for (int x = 0; x < W; x++, i++) saida[i] = pal[(int) prende(buf[i] + (BAYER[(y & 3) * 4 + (x & 3)] + .5f) / 16, 0, 5)];
    }
}
