package br.miguel.baixavideo;

import android.net.Uri;
import android.os.*;
import android.widget.LinearLayout;

public class ConverterTela extends MidiaTela {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        cabecalho("Converter em MP3");
        col.addView(texto("Escolha um vídeo ou áudio do celular. O original não é alterado.", 15, R.color.suave), margem(4));
        botaoEscolher("Escolher arquivo", "video/*", "audio/*");
        LinearLayout c = cartao();
        c.addView(tituloCartao("Áudio do WhatsApp"));
        c.addView(texto("1. Na conversa, segure o áudio\n2. Toque em Compartilhar\n3. Escolha o BaixaVideo e Converter em MP3", 14, R.color.suave), margem(4));
        c.setPadding(dp(16), dp(14), dp(16), dp(14));
        col.addView(c, margem(12));
        pronto(b);
    }

    @Override boolean minha(Tarefa t) { return t.tipo == Tarefa.MP3; }
    @Override void repetir(Tarefa t) { converter(t.origem, t.titulo, t.origemId); }
    @Override void escolheu(Midia m) { converter(m.uri, m.nome, m.id); }

    private void converter(final Uri u, final String nome, final long id) {
        if (!permissoes(new Runnable() { @Override public void run() { converter(u, nome, id); } })) return;
        Servico.converter(this, u, nome, id);
        desenhar();
    }
}
