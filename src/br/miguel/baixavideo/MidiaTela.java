package br.miguel.baixavideo;

import android.content.*;
import android.database.Cursor;
import android.media.MediaMetadataRetriever;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.*;

/** Telas que comecam escolhendo um arquivo do celular: converter, cortar e comprimir. */
abstract class MidiaTela extends ComTarefas {
    /** Id do arquivo no historico, quando o pedido veio de la. */
    static final String ORIGEM = "origem";

    static final class Midia {
        Uri uri;
        long id;
        String nome, mime;
        double seg, mb;
        int largura, altura;

        boolean audio() { return mime != null && mime.startsWith("audio/"); }

        String resumo() {
            String r = audio() ? "Áudio" : "Vídeo";
            if (largura > 0) r += " · " + largura + "×" + altura;
            if (seg > 0) r += " · " + Comando.tempo(seg);
            if (mb > 0) r += " · " + Comando.mb(mb);
            return r;
        }
    }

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
        Midia m = new Midia();
        m.uri = u;
        m.id = id;
        m.nome = "arquivo.mp4";
        try {
            m.mime = getContentResolver().getType(u);
            Cursor c = getContentResolver().query(u, new String[] {"_display_name", "_size"}, null, null, null);
            if (c != null) {
                if (c.moveToFirst()) {
                    if (c.getString(0) != null) m.nome = c.getString(0);
                    m.mb = c.getLong(1) / 1048576.0;
                }
                c.close();
            }
        } catch (RuntimeException semNome) { }
        MediaMetadataRetriever r = new MediaMetadataRetriever();
        try {
            r.setDataSource(this, u);
            m.seg = numero(r, MediaMetadataRetriever.METADATA_KEY_DURATION) / 1000.0;
            m.largura = numero(r, MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH);
            m.altura = numero(r, MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT);
            if (numero(r, MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION) % 180 != 0) {
                int l = m.largura;
                m.largura = m.altura;
                m.altura = l;
            }
        } catch (RuntimeException semDados) {
        } finally {
            try { r.release(); } catch (Exception jaFoi) { }
        }
        escolheu(m);
    }

    private static int numero(MediaMetadataRetriever r, int chave) {
        String s = r.extractMetadata(chave);
        return s == null ? 0 : Integer.parseInt(s);
    }
}
