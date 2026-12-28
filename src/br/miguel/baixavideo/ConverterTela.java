package br.miguel.baixavideo;

import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.os.*;
import android.view.View;
import android.widget.*;

public class ConverterTela extends ComTarefas {
    /** Id do arquivo no historico, quando a conversao foi pedida por la. */
    static final String ORIGEM = "origem";

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        cabecalho("Converter em MP3");
        col.addView(texto("Escolha um vídeo do celular. O original não é alterado.", 15, R.color.suave), margem(4));
        Button e = botao("Escolher vídeo", true);
        e.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                Intent i = new Intent(Intent.ACTION_GET_CONTENT).setType("video/*").addCategory(Intent.CATEGORY_OPENABLE);
                try { startActivityForResult(i, 1); }
                catch (ActivityNotFoundException x) { aviso("Nenhum app de arquivos encontrado"); }
            }
        });
        LinearLayout.LayoutParams p = margem(20);
        p.height = dp(52);
        col.addView(e, p);
        pronto(b);
    }

    @Override boolean minha(Tarefa t) { return t.origem != null; }
    @Override void repetir(Tarefa t) { converter(t.origem, t.origemId); }

    @Override void receber(Intent i) {
        if (i == null || !Intent.ACTION_SEND.equals(i.getAction())) return;
        Uri u = i.getParcelableExtra(Intent.EXTRA_STREAM);
        if (u == null) aviso("Não recebi o vídeo"); else converter(u, i.getLongExtra(ORIGEM, 0));
    }

    @Override protected void onActivityResult(int cod, int res, Intent d) {
        if (cod == 1 && res == RESULT_OK && d != null && d.getData() != null) converter(d.getData(), 0);
    }

    private void converter(final Uri u, final long id) {
        if ("file".equals(u.getScheme())) { aviso("Abra o vídeo pela galeria"); return; }
        if (!permissoes(new Runnable() { @Override public void run() { converter(u, id); } })) return;
        String nome = null;
        try {
            Cursor c = getContentResolver().query(u, new String[] {"_display_name"}, null, null, null);
            if (c != null) {
                if (c.moveToFirst()) nome = c.getString(0);
                c.close();
            }
        } catch (RuntimeException semNome) { }
        Servico.converter(this, u, nome == null ? "audio.mp4" : nome, id);
        desenhar();
    }
}
