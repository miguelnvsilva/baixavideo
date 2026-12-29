package br.miguel.baixavideo;

import android.content.*;
import android.graphics.Typeface;
import android.os.*;
import android.view.View;
import android.widget.*;
import java.util.List;

/** Inicio. */
public class Inicio extends Base {
    private TextView novidade, conquistas;
    private LinearLayout aviso;
    private TextView qualVersao;
    private Mascote play;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        TextView nome = texto("BaixaVideo", 34, R.color.texto);
        nome.setTypeface(Typeface.DEFAULT_BOLD);
        col.addView(nome, margem(36));
        col.addView(texto("Cole, baixe, transforme.", 16, R.color.suave), margem(2));
        aviso = cartao();
        aviso.setPadding(dp(16), dp(12), dp(16), dp(12));
        aviso.setBackground(toque(fundo(R.color.cartao, R.color.destaque)));
        aviso.setFocusable(true);
        aviso.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { ir(AtualizarTela.class); } });
        qualVersao = tituloCartao("");
        aviso.addView(qualVersao);
        aviso.addView(texto("Toque para atualizar", 14, R.color.suave));
        aviso.setVisibility(View.GONE);
        col.addView(aviso, margem(16));
        play = new Mascote(this);
        col.addView(play, margem(16));

        LinearLayout baixar = botaoGrande(R.drawable.seta, 5, "Baixar vídeo, áudio ou imagem", "Cole um link do TikTok, Instagram, YouTube e outros", true, BaixarTela.class);
        LinearLayout.LayoutParams p = margem(16);
        baixar.setMinimumHeight(dp(128));
        col.addView(baixar, p);
        dupla(botaoGrande(R.drawable.musica, 6, "Converter em MP3", null, false, ConverterTela.class),
                botaoGrande(R.drawable.relogio, 2, "Histórico", null, false, HistoricoTela.class));
        dupla(botaoGrande(R.drawable.tesoura, 2, "Cortar", null, false, CortarTela.class),
                botaoGrande(R.drawable.comprimir, 4, "Comprimir", null, false, ComprimirTela.class));
        LinearLayout melhorar = botaoGrande(R.drawable.varinha, 1, "Melhorar imagem", "Deixe fotos ruins mais nítidas", false, MelhorarTela.class);
        melhorar.setMinimumHeight(dp(116));
        col.addView(melhorar, margem(12));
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
        aviso.setVisibility(Comando.maisNova(ultima, atual) ? View.VISIBLE : View.GONE);
        qualVersao.setText("Versão " + ultima + " disponível");
        novidade.setText(Comando.maisNova(ultima, atual) ? "Nova versão: " + ultima + "!" : "Versão " + atual);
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
        LinearLayout l = bloco(icone, borda, titulo, sub, cheio);
        l.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { ir(tela); } });
        return l;
    }
}
