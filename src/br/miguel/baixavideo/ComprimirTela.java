package br.miguel.baixavideo;

import android.net.Uri;
import android.os.*;
import android.view.View;
import android.widget.*;

public class ComprimirTela extends MidiaTela {
    private static final String[][] OPCOES = {
            {"Leve", "Até 1080p. Mantém quase toda a qualidade."},
            {"Média", "Até 720p. Ideal para enviar no WhatsApp."},
            {"Forte", "Até 480p. Arquivo bem menor, com perda de qualidade."}};
    private LinearLayout painel;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        cabecalho("Comprimir");
        col.addView(texto("Reduza o tamanho do vídeo. O original não é alterado.", 15, R.color.suave), margem(4));
        botaoEscolher("Escolher vídeo", "video/*");
        painel = new LinearLayout(this);
        painel.setOrientation(LinearLayout.VERTICAL);
        col.addView(painel, margem(8));
        pronto(b);
    }

    @Override boolean minha(Tarefa t) { return t.tipo == Tarefa.COMPRIMIR; }
    @Override void repetir(Tarefa t) { comprimir(t.origem, t.titulo, t.origemId, t.qualidade); }

    @Override void escolheu(final Midia m) {
        painel.removeAllViews();
        painel.addView(tituloCartao(m.nome), margem(12));
        painel.addView(texto(m.resumo(), 14, R.color.suave));
        for (int i = 0; i < OPCOES.length; i++) {
            final String nivel = Comando.NIVEIS[i];
            LinearLayout c = cartao();
            c.setPadding(dp(16), dp(12), dp(16), dp(12));
            c.setBackground(toque(fundo(R.color.cartao, R.color.linha)));
            c.addView(tituloCartao(OPCOES[i][0]));
            c.addView(texto(OPCOES[i][1], 14, R.color.suave));
            c.setFocusable(true);
            c.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { comprimir(m.uri, m.nome, m.id, nivel); }
            });
            painel.addView(c, margem(12));
        }
    }

    private void comprimir(final Uri u, final String nome, final long id, final String nivel) {
        if (!permissoes(new Runnable() { @Override public void run() { comprimir(u, nome, id, nivel); } })) return;
        painel.removeAllViews();
        Servico.comprimir(this, u, nome, id, nivel);
        desenhar();
    }
}
