package br.pixel.clima;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;
import java.util.List;

/** Tela do app: a cena grande, a escolha da cidade e um teste de todas as artes. */
public class TelaClima extends Activity {
    private static final String[] NOMES = {"Previsão", "Limpo", "Entre nuvens", "Nublado", "Neblina", "Chuva", "Tempestade", "Neve"};
    private static final int[] CODIGOS = {-1, 0, 2, 3, 45, 63, 95, 73};
    private VistaClima vista;
    private TextView cidade, estado, aviso, rotulo;
    private SeekBar grau;
    private LinearLayout fundo, cenas;
    private Clima.Dia dia;
    private int hora = -1, teste = -1, tempTeste = 20;
    private boolean viva;
    private long conferida;
    private int vez;
    private Button minha, sempre;
    private final Handler maos = new Handler();
    private final Runnable relogio = new Runnable() { @Override public void run() { carregar(false); maos.postDelayed(this, 60000); } };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b); viva = true;
        fundo = coluna(); fundo.setFitsSystemWindows(true);
        FrameLayout palco = new FrameLayout(this); vista = new VistaClima(this); palco.addView(vista);
        LinearLayout nome = coluna(); nome.setPadding(dp(20), dp(18), dp(150), 0);
        cidade = texto(22); estado = texto(15); nome.addView(cidade); nome.addView(estado); palco.addView(nome);
        fundo.addView(palco, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout baixo = coluna(); baixo.setPadding(dp(16), dp(8), dp(16), dp(12));
        aviso = texto(14); baixo.addView(aviso);
        LinearLayout linha = new LinearLayout(this); linha.setGravity(Gravity.CENTER_VERTICAL);
        minha = botao("Minha localização", new View.OnClickListener() { @Override public void onClick(View v) { usarMinha(); } }); linha.addView(minha);
        linha.addView(botao("Mudar cidade", new View.OnClickListener() { @Override public void onClick(View v) { pedirCidade(); } }));
        linha.addView(botao("Agora", new View.OnClickListener() { @Override public void onClick(View v) { teste = -1; if (dia != null) hora = dia.agora; mostrar(); } }));
        baixo.addView(linha);
        sempre = botao("Atualizar a cidade com o app fechado", new View.OnClickListener() { @Override public void onClick(View v) { pedirSempre(); } }); baixo.addView(sempre);
        cenas = new LinearLayout(this);
        for (int i = 0; i < NOMES.length; i++) { final int n = i; cenas.addView(botao(NOMES[i], new View.OnClickListener() { @Override public void onClick(View v) { if (teste < 0 && dia != null) tempTeste = dia.temps[hora]; teste = CODIGOS[n]; mostrar(); } })); }
        HorizontalScrollView rolo = new HorizontalScrollView(this); rolo.setHorizontalScrollBarEnabled(false); rolo.addView(cenas); baixo.addView(rolo);
        rotulo = texto(14); baixo.addView(rotulo);
        grau = new SeekBar(this); grau.setMax(47); baixo.addView(grau, new LinearLayout.LayoutParams(-1, dp(44)));
        grau.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean pessoa) { if (pessoa) { tempTeste = p - 5; mostrar(); } }
            @Override public void onStartTrackingTouch(SeekBar s) {} @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        TextView fonte = texto(13); fonte.setText("Dados: Open-Meteo.com"); fonte.setPadding(0, dp(6), 0, dp(6));
        fonte.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://open-meteo.com/"))); } catch (RuntimeException e) { /* sem navegador */ } } });
        baixo.addView(fonte); fundo.addView(baixo); setContentView(fundo);
        vista.aoEscolher = new VistaClima.AoEscolher() { @Override public void hora(int h) { hora = h; mostrar(); } };
        mostrar();
        if (b == null && Clima.segue(this) && !Local.pode(this) && !Clima.dados(this).getBoolean("negou", false)) requestPermissions(new String[]{Local.APROXIMADA}, 1);
    }
    @Override protected void onResume() { super.onResume(); maos.post(relogio); }
    @Override protected void onPause() { maos.removeCallbacks(relogio); super.onPause(); }
    @Override protected void onDestroy() { viva = false; super.onDestroy(); }

    private void carregar(boolean conferir) {
        final long agora = System.currentTimeMillis(); usar(Clima.dia(this, agora));
        final boolean onde = Clima.segue(this) && Local.pode(this) && (conferir || agora - conferida > 10 * 60000L);
        if (!onde && !Clima.velho(this, agora)) return;
        if (onde) conferida = agora;
        final int n = ++vez;
        if (onde && (conferir || dia == null)) aviso.setText("Procurando sua localização"); else if (dia == null) aviso.setText("Buscando a previsão");
        new Thread() { @Override public void run() {
            boolean ok, achou = true; try { achou = Clima.atualizar(getApplicationContext(), agora, onde ? 15000 : 0); ok = true; } catch (Exception e) { ok = false; }
            final boolean deu = ok, achada = achou;
            runOnUiThread(new Runnable() { @Override public void run() {
                if (deu) WidgetClima.atualizar(TelaClima.this);
                if (!viva || n != vez) return;
                usar(Clima.dia(TelaClima.this, System.currentTimeMillis()));
                aviso.setText(!achada ? "Não achei sua localização. Confira se ela está ligada no celular." : deu ? "" : dia == null ? "Não consegui buscar a previsão. Confira a internet; tento de novo em um minuto." : "Sem atualização agora. Mostrando a última previsão.");
            } });
        } }.start();
    }

    /** Liga o acompanhamento da localização, pedindo a permissão se faltar. */
    private void usarMinha() {
        teste = -1; Clima.seguir(this);
        if (Local.pode(this)) carregar(true); else requestPermissions(new String[]{Local.APROXIMADA}, 1);
        mostrar();
    }
    private void pedirSempre() {
        new AlertDialog.Builder(this).setTitle("Atualizar com o app fechado").setMessage("Para o widget trocar de cidade sozinho, o Android pede a opção \"Permitir o tempo todo\". Sem ela, a cidade muda quando você abre o app.")
            .setNegativeButton("Agora não", null).setPositiveButton("Continuar", new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface d, int w) { requestPermissions(new String[]{Local.SEMPRE}, 2); } }).show();
    }
    @Override public void onRequestPermissionsResult(int pedido, String[] nomes, int[] r) {
        if (r.length == 0) return; // pedido interrompido
        if (pedido == 1 && Local.pode(this)) carregar(true);
        else if (pedido == 1) {
            aviso.setText("Sem permissão de localização. Mostrando " + Clima.lugar(this).nome + ".");
            if (!shouldShowRequestPermissionRationale(Local.APROXIMADA) && Clima.dados(this).getBoolean("negou", false)) // o Android não pergunta mais: só pelos ajustes
                new AlertDialog.Builder(this).setMessage("A localização está bloqueada para este app. Libere em Permissões, Localização.").setNegativeButton("Cancelar", null)
                    .setPositiveButton("Abrir ajustes", new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface d, int w) { startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))); } }).show();
            Clima.dados(this).edit().putBoolean("negou", true).commit();
        }
        mostrar();
    }
    private void usar(Clima.Dia d) { boolean segue = dia == null || hora == dia.agora; dia = d; if (d != null && segue) hora = d.agora; mostrar(); }

    private void mostrar() {
        Cena.Momento m; int[] t = null, ch = null;
        if (dia == null && teste < 0) { m = new Cena.Momento(); m.hora = 10; m.temp = 20; m.vazio = true; }
        else {
            if (hora < 0) hora = 12;
            t = dia == null ? new int[24] : dia.temps; ch = dia == null ? new int[24] : dia.chuvas;
            m = teste < 0 ? dia.momento(hora) : Clima.momento(hora, tempTeste, teste, 0, teste == 95 ? 28 : 9, dia == null ? 6 : dia.nascer, dia == null ? 18 : dia.por);
        }
        vista.mostrar(m, t, ch);
        int[] p = Cena.paleta(m); fundo.setBackgroundColor(p[0]); getWindow().setStatusBarColor(p[0]); getWindow().setNavigationBarColor(p[0]);
        cidade.setText(Clima.lugar(this).nome); estado.setText(teste >= 0 ? m.texto + " (teste)" : m.vazio ? "" : m.texto + "\nChuva " + m.chuva + "%");
        vista.setContentDescription(m.vazio ? "Sem previsão" : hora + " horas, " + m.temp + " graus, " + m.texto);
        rotulo.setVisibility(teste < 0 ? View.GONE : View.VISIBLE); grau.setVisibility(teste < 0 ? View.GONE : View.VISIBLE);
        rotulo.setText("Temperatura do teste: " + tempTeste + "°"); if (grau.getProgress() != tempTeste + 5) grau.setProgress(tempTeste + 5);
        minha.setAlpha(Clima.segue(this) && Local.pode(this) ? 1 : .6f);
        sempre.setVisibility(Clima.segue(this) && Local.pode(this) && !Local.podeSempre(this) ? View.VISIBLE : View.GONE);
        for (int i = 0; i < CODIGOS.length; i++) cenas.getChildAt(i).setAlpha(teste == CODIGOS[i] ? 1 : .6f);
    }

    private void pedirCidade() {
        final EditText campo = new EditText(this); campo.setSingleLine(); campo.setHint("Nome da cidade"); campo.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        FrameLayout margem = new FrameLayout(this); margem.setPadding(dp(20), dp(8), dp(20), 0); margem.addView(campo);
        new AlertDialog.Builder(this).setTitle("Mudar cidade").setView(margem).setNegativeButton("Cancelar", null)
            .setPositiveButton("Buscar", new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface d, int w) { String q = campo.getText().toString().trim(); if (!q.isEmpty()) procurar(q); } }).show();
    }
    private void procurar(final String q) {
        aviso.setText("Procurando " + q);
        new Thread() { @Override public void run() {
            List<Clima.Lugar> r; try { r = Clima.cidades(q); } catch (Exception e) { r = null; }
            final List<Clima.Lugar> achadas = r;
            runOnUiThread(new Runnable() { @Override public void run() {
                if (!viva) return;
                if (achadas == null || achadas.isEmpty()) { aviso.setText(achadas == null ? "Não consegui buscar cidades. Confira a internet." : "Nenhuma cidade chamada " + q + "."); return; }
                aviso.setText(""); String[] nomes = new String[achadas.size()]; for (int i = 0; i < nomes.length; i++) nomes[i] = achadas.get(i).nome + (achadas.get(i).detalhe.isEmpty() ? "" : ", " + achadas.get(i).detalhe);
                new AlertDialog.Builder(TelaClima.this).setTitle("Qual delas?").setItems(nomes, new DialogInterface.OnClickListener() { @Override public void onClick(DialogInterface d, int i) { escolher(achadas.get(i)); } }).show();
            } });
        } }.start();
    }
    void escolher(Clima.Lugar l) { Clima.mudarLugar(this, l); teste = -1; dia = null; WidgetClima.atualizar(this); carregar(false); }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    private LinearLayout coluna() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    private TextView texto(float sp) { TextView t = new TextView(this); t.setTextSize(sp); t.setTextColor(0xFFFFF8DF); t.setShadowLayer(2, 0, 2, 0xA0000000); return t; }
    private Button botao(String s, View.OnClickListener a) { Button b = new Button(this, null, android.R.attr.borderlessButtonStyle); b.setText(s); b.setAllCaps(false); b.setTextColor(0xFFFFF8DF); b.setMinHeight(dp(48)); b.setOnClickListener(a); return b; }
}
