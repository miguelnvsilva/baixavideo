package br.miguel.baixavideo;

import android.content.*;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.*;

/** Telas que comecam escolhendo um arquivo do celular: converter, cortar e comprimir. */
abstract class MidiaTela extends ComTarefas {
    /** Id do arquivo no historico, quando o pedido veio de la. */
    static final String ORIGEM = "origem";

    abstract void escolheu(Midia m);

    View botaoEscolher(String nome, final String... tipos) {
        Button e = botao(nome, true);
        e.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(Intent.ACTION_GET_CONTENT).setType(tipos.length == 1 ? tipos[0] : "*/*").addCategory(Intent.CATEGORY_OPENABLE);
                if (tipos.length > 1) i.putExtra(Intent.EXTRA_MIME_TYPES, tipos);
                try { startActivityForResult(i, 1); }
                catch (ActivityNotFoundException x) { aviso("Nenhum app de arquivos encontrado"); }
            }
        });
        LinearLayout.LayoutParams p = margem(20);
        p.height = dp(52);
        col.addView(e, p);
        return e;
    }

    @Override void receber(Intent i) {
        if (i == null || !Intent.ACTION_SEND.equals(i.getAction())) return;
        Uri u = i.getParcelableExtra(Intent.EXTRA_STREAM);
        if (u == null) aviso("Não recebi o arquivo"); else abrirMidia(u, i.getLongExtra(ORIGEM, 0));
    }

    @Override protected void onActivityResult(int cod, int res, Intent d) {
        if (cod == 1 && res == RESULT_OK && d != null && d.getData() != null) abrirMidia(d.getData(), 0);
    }

    private void abrirMidia(Uri u, long id) {
        if ("file".equals(u.getScheme())) { aviso("Abra o arquivo pela galeria"); return; }
        Midia m = Midia.ler(this, u);
        m.id = id;
        escolheu(m);
    }
}
