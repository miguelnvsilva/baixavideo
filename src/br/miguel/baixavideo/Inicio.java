package br.miguel.baixavideo;

import android.content.*;
import android.graphics.Typeface;
import android.os.*;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.util.List;

/** Inicio. */
public class Inicio extends Base {
    private TextView novidade, conquistas;
    private Mascote play;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        TextView nome = texto("BaixaVideo", 34, R.color.texto);
        nome.setTypeface(Typeface.DEFAULT_BOLD);
        col.addView(nome, margem(36));
        col.addView(texto("Baixe, converta e organize seus vídeos.", 16, R.color.suave), margem(2));
        play = new Mascote(this);
        col.addView(play, margem(16));

        LinearLayout baixar = botaoGrande(R.drawable.seta, 5, "Baixar vídeo", "Cole um link do TikTok, YouTube, X e outros", true, BaixarTela.class);
        LinearLayout.LayoutParams p = margem(16);
        baixar.setMinimumHeight(dp(128));
        col.addView(baixar, p);
        dupla(botaoGrande(R.drawable.musica, 6, "Converter em MP3", null, false, ConverterTela.class),
                botaoGrande(R.drawable.relogio, 2, "Histórico", null, false, HistoricoTela.class));
        dupla(botaoGrande(R.drawable.tesoura, 2, "Cortar", null, false, CortarTela.class),
                botaoGrande(R.drawable.comprimir, 4, "Comprimir", null, false, ComprimirTela.class));
        dupla(botaoGrande(R.drawable.grafico, 5, "Estatísticas", null, false, Estatisticas.class),
                botaoGrande(R.drawable.ajustes, 4, "Configurações", null, false, Configuracoes.class));
        LinearLayout at = botaoGrande(R.drawable.renovar, 4, "Atualizar app", " ", false, AtualizarTela.class);
        novidade = (TextView) at.getChildAt(2);
        LinearLayout ic = botaoGrande(R.drawable.estrela, 2, "Ícones", " ", false, ConquistasTela.class);
        conquistas = (TextView) ic.getChildAt(2);
        dupla(ic, at);
        Atualizador.agendar(this);
    }

    @Override protected void onResume() {
        super.onResume();
        play.conferir();
        mostrarVersao();
        int ganhas = 0;
        List<Historico.Conquista> todas = Historico.de(this).conquistas();
        for (Historico.Conquista c : todas) if (c.ganhou) ganhas++;
        conquistas.setText(ganhas + " de " + todas.size());
        // olha se saiu versao nova: no maximo a cada 3 horas, ou a cada 5 minutos no modo dono
        final long agora = System.currentTimeMillis();
        if (Math.abs(agora - prefs.getLong("olhou", 0)) < (Atualizador.dono(this) ? 5 * 60000L : 3 * 3600000L)) return;
        prefs.edit().putLong("olhou", agora).apply();
        final Context app = getApplicationContext();
        new Thread() {
            @Override public void run() {
                try {
                    final Atualizador.Versao v = Atualizador.ultima(app);
                    prefs.edit().putString("ultima", v.nome).apply();
                    if (Comando.maisNova(v.nome, Atualizador.instalada(app)) && !v.nome.equals(prefs.getString("tentou", ""))) Atualizador.baixarAgora(app);
                    runOnUiThread(new Runnable() { @Override public void run() { mostrarVersao(); } });
                } catch (Exception semInternet) { }
            }
        }.start();
    }

    private void mostrarVersao() {
        String atual = Atualizador.instalada(this), ultima = prefs.getString("ultima", atual);
        novidade.setText(Comando.maisNova(ultima, atual) ? "Saiu a versão " + ultima + "!" : "Versão " + atual);
    }

    private void dupla(View a, View b) {
        LinearLayout l = new LinearLayout(this);
        l.addView(a, new LinearLayout.LayoutParams(0, -1, 1));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1);
        p.leftMargin = dp(12);
        l.addView(b, p);
        a.setMinimumHeight(dp(116));
        b.setMinimumHeight(dp(116));
        col.addView(l, margem(12));
    }

    private LinearLayout botaoGrande(int icone, int borda, String titulo, String sub, boolean cheio, final Class<?> tela) {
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
        l.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { ir(tela); } });
        return l;
    }
}
