package br.miguel.baixavideo;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.*;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.util.Locale;

/** O que todas as telas tem em comum: tema, cabecalho, botoes e permissoes. */
abstract class Base extends Activity {
    static final Locale BR = new Locale("pt", "BR");
    static final String[] TEMAS = {"Igual ao celular", "Claro", "Escuro"};
    SharedPreferences prefs;
    LinearLayout col;
    /** Quantas telas do app estao na frente. */
    static int visiveis;
    private int temaUsado;
    private Runnable esperandoPermissao, depoisDaMidia;

    private static int tema(Context c) { return c.getSharedPreferences("app", MODE_PRIVATE).getInt("tema", 0); }

    @Override protected void attachBaseContext(Context c) {
        super.attachBaseContext(c);
        temaUsado = tema(c);
        if (temaUsado == 0) return;
        Configuration conf = new Configuration();
        conf.fontScale = 0; // mantem o tamanho de letra do celular
        conf.uiMode = (c.getResources().getConfiguration().uiMode & ~Configuration.UI_MODE_NIGHT_MASK)
                | (temaUsado == 2 ? Configuration.UI_MODE_NIGHT_YES : Configuration.UI_MODE_NIGHT_NO);
        applyOverrideConfiguration(conf);
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("app", MODE_PRIVATE);
        boolean escuro = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        if (Build.VERSION.SDK_INT >= 26) {
            getWindow().setNavigationBarColor(getColor(R.color.fundo));
            // 0x10 = SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR (API 26)
            if (!escuro) getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | 0x10);
        }
        col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(20), dp(12), dp(20), dp(28));
        ScrollView s = new ScrollView(this);
        s.addView(col);
        setContentView(s);
    }

    @Override protected void onStart() { super.onStart(); visiveis++; }
    @Override protected void onStop() { visiveis--; super.onStop(); }

    @Override protected void onResume() {
        super.onResume();
        if (tema(this) != temaUsado) recreate();
    }

    void cabecalho(String titulo) {
        ImageButton v = new ImageButton(this);
        v.setImageResource(R.drawable.voltar);
        v.setColorFilter(getColor(R.color.texto));
        v.setBackground(null);
        v.setPadding(0, 0, dp(24), 0);
        v.setContentDescription("Voltar");
        v.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View x) { voltar(); } });
        col.addView(v, new LinearLayout.LayoutParams(dp(48), dp(48)));
        TextView t = texto(titulo, 28, R.color.texto);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        col.addView(t, margem(4));
    }

    /** Vindo do Compartilhar ou da notificacao nao ha tela anterior: vai para o inicio. */
    void voltar() {
        if (isTaskRoot()) startActivity(new Intent(this, Inicio.class));
        finish();
    }

    void ir(Class<?> tela) { startActivity(new Intent(this, tela)); }

    interface Escolha { void feita(int i); }

    void escolher(String titulo, String[] opcoes, int atual, final Escolha e) {
        new AlertDialog.Builder(this).setTitle(titulo).setSingleChoiceItems(opcoes, atual, new DialogInterface.OnClickListener() {
            @Override public void onClick(DialogInterface d, int i) { d.dismiss(); e.feita(i); }
        }).setNegativeButton("Cancelar", null).show();
    }

    int qualidade() {
        // ate a 1.4 era guardada a posicao na lista, que mudou de ordem na 1.5
        String[] antiga = {"1080", "max", "720", "480", "mp3"};
        String q = prefs.getString("qual", antiga[Math.max(0, Math.min(prefs.getInt("qualidade", 0), 4))]);
        for (int i = 0; i < Comando.NOMES.length; i++) if (Comando.QUALIDADES[i].equals(q)) return i;
        return 0;
    }

    /** Baixar so o som? Ate a 1.11 isso era uma das qualidades. */
    private boolean soAudio() { return prefs.getBoolean("audio", "mp3".equals(prefs.getString("qual", ""))); }
    /** O que baixar do link: "video", "mp3" ou "imagem". Ate a 1.14 era so video ou audio. */
    String formato() { return prefs.getString("formato", soAudio() ? "mp3" : "video"); }
    void guardarFormato(String f) { prefs.edit().putString("formato", f).apply(); }

    void guardarQualidade(int i) { prefs.edit().putString("qual", Comando.QUALIDADES[i]).apply(); }

    void copiar(String nome, String s) {
        ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText(nome, s));
        aviso("Copiado");
    }

    void ver(Uri u, String mime) { abrir(new Intent(Intent.ACTION_VIEW).setDataAndType(u, mime)); }

    void compartilhar(Uri u, String mime) {
        Intent e = new Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, u);
        e.setClipData(ClipData.newRawUri("", u));
        abrir(Intent.createChooser(e.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Compartilhar"));
    }

    RippleDrawable toque(GradientDrawable g) { return new RippleDrawable(ColorStateList.valueOf(0x33888888), g, null); }

    /** Devolve false se precisou pedir permissao; nesse caso repete a acao depois que voce permitir. */
    boolean permissoes(Runnable acao) {
        if (Build.VERSION.SDK_INT < 29 && falta("android.permission.WRITE_EXTERNAL_STORAGE")) {
            esperandoPermissao = acao;
            requestPermissions(new String[] {"android.permission.WRITE_EXTERNAL_STORAGE"}, 1);
            return false;
        }
        if (Build.VERSION.SDK_INT >= 33 && falta("android.permission.POST_NOTIFICATIONS") && !prefs.getBoolean("pediu", false)) {
            prefs.edit().putBoolean("pediu", true).apply();
            requestPermissions(new String[] {"android.permission.POST_NOTIFICATIONS"}, 2);
        }
        return true;
    }

    /** Depois de reinstalar ou restaurar em outro celular, os videos antigos so aparecem com esta permissao. */
    void comMidia(Runnable acao) {
        String[] ps = Build.VERSION.SDK_INT >= 33
                ? new String[] {"android.permission.READ_MEDIA_VIDEO", "android.permission.READ_MEDIA_AUDIO"}
                : new String[] {"android.permission.READ_EXTERNAL_STORAGE"};
        boolean falta = false;
        for (String p : ps) falta |= falta(p);
        if (!falta) { acao.run(); return; }
        depoisDaMidia = acao;
        requestPermissions(ps, 3);
    }

    boolean falta(String p) { return checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED; }

    @Override public void onRequestPermissionsResult(int cod, String[] ps, int[] resp) {
        if (cod == 3 && depoisDaMidia != null) { // com ou sem permissao, continua
            Runnable r = depoisDaMidia;
            depoisDaMidia = null;
            r.run();
        }
        if (cod != 1) return;
        Runnable acao = esperandoPermissao;
        esperandoPermissao = null;
        if (resp.length > 0 && resp[0] == PackageManager.PERMISSION_GRANTED && acao != null) acao.run();
        else aviso("Sem essa permissão não é possível salvar o vídeo");
    }

    void acao(LinearLayout onde, String nome, final Runnable r) {
        Button b = botao(nome, false);
        b.setBackground(null);
        b.setTextSize(15);
        b.setPadding(0, 0, dp(20), 0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { r.run(); } });
        onde.addView(b, new LinearLayout.LayoutParams(-2, dp(48)));
    }

    /** Quadrado com desenho, titulo e, embaixo, um texto (terceiro filho). borda: margem do desenho, em 24 avos. */
    LinearLayout bloco(int icone, int borda, String titulo, String sub, boolean cheio) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.BOTTOM);
        l.setPadding(dp(16), dp(14), dp(16), dp(14));
        l.setBackground(toque(cheio ? fundo(R.color.destaque, R.color.destaque) : fundo(R.color.cartao, R.color.linha)));
        ImageView i = new ImageView(this);
        i.setImageResource(icone);
        i.setTranslationX(-dp(28) * borda / 24f); // tira a margem do desenho, para alinhar com o texto
        i.setColorFilter(getColor(cheio ? R.color.sobre : R.color.texto));
        l.addView(i, new LinearLayout.LayoutParams(dp(28), dp(28)));
        TextView t = texto(titulo, cheio ? 20 : 16, cheio ? R.color.sobre : R.color.texto);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        l.addView(t, margem(8));
        if (sub != null) l.addView(texto(sub, 14, cheio ? R.color.sobre : R.color.suave));
        l.setClickable(true);
        l.setFocusable(true);
        return l;
    }

    LinearLayout cartao() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(14), dp(12), dp(14), dp(6));
        c.setBackground(fundo(R.color.cartao, R.color.linha));
        return c;
    }

    TextView tituloCartao(String s) {
        TextView t = texto(s, 16, R.color.texto);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setMaxLines(2);
        t.setEllipsize(TextUtils.TruncateAt.END);
        return t;
    }

    /** A primeira linha tem os nomes das colunas. */
    View tabela(java.util.List<String[]> linhas) {
        TableLayout tab = new TableLayout(this);
        for (int i = 0; i < linhas.size(); i++) {
            TableRow r = new TableRow(this);
            String[] l = linhas.get(i);
            for (int j = 0; j < l.length; j++) {
                TextView c = texto(l[j], i == 0 ? 13 : 15, i == 0 ? R.color.suave : R.color.texto);
                c.setPadding(0, dp(4), j == l.length - 1 ? 0 : dp(12), dp(4));
                if (j > 0) c.setGravity(Gravity.END);
                r.addView(c);
            }
            tab.addView(r);
        }
        tab.setColumnStretchable(0, true);
        tab.setColumnShrinkable(0, true);
        return tab;
    }

    void abrir(Intent i) {
        try { startActivity(i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)); }
        catch (ActivityNotFoundException e) { aviso("Nenhum app consegue abrir este arquivo"); }
    }

    void aviso(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
    int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    LinearLayout.LayoutParams margem(int topo) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(topo);
        return p;
    }

    TextView texto(String s, int tamanho, int cor) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(tamanho);
        t.setTextColor(getColor(cor));
        return t;
    }

    Button botao(String s, boolean cheio) {
        Button b = new Button(this, null, 0, android.R.style.Widget_Material_Button_Borderless);
        b.setText(s);
        b.setAllCaps(false);
        b.setTextSize(16);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(getColor(cheio ? R.color.sobre : R.color.destaque));
        b.setBackground(cheio ? toque(fundo(R.color.destaque, R.color.destaque)) : toque(fundo(R.color.cartao, R.color.linha)));
        return b;
    }

    GradientDrawable fundo(int cor, int borda) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(getColor(cor));
        g.setCornerRadius(dp(12));
        g.setStroke(dp(1), getColor(borda));
        return g;
    }
}
