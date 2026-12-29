package br.miguel.baixavideo;

import android.content.Context;
import android.database.Cursor;
import android.media.MediaMetadataRetriever;
import android.net.Uri;

/** O que da para saber de um arquivo do celular. */
final class Midia {
    Uri uri;
    long id;
    String nome = "arquivo.mp4", mime, titulo = "", artista = "", album = "";
    double seg, mb;
    int largura, altura;

    boolean audio() { return mime != null && mime.startsWith("audio/"); }

    boolean imagem() { return mime != null && mime.startsWith("image/"); }

    String resumo() {
        String r = audio() ? "Áudio" : imagem() ? "Imagem" : "Vídeo";
        if (largura > 0) r += " · " + largura + "×" + altura;
        if (seg > 0) r += " · " + Comando.tempo(seg);
        if (mb > 0) r += " · " + Comando.mb(mb);
        return r;
    }

    static Midia ler(Context x, Uri u) {
        Midia m = new Midia();
        m.uri = u;
        try {
            m.mime = x.getContentResolver().getType(u);
            Cursor c = x.getContentResolver().query(u, new String[] {"_display_name", "_size"}, null, null, null);
            if (c != null) {
                if (c.moveToFirst()) {
                    if (c.getString(0) != null) m.nome = c.getString(0);
                    m.mb = c.getLong(1) / 1048576.0;
                }
                c.close();
            }
        } catch (RuntimeException semNome) { }
        if (m.imagem()) {
            android.graphics.BitmapFactory.Options o = new android.graphics.BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            try {
                java.io.InputStream in = x.getContentResolver().openInputStream(u);
                try { android.graphics.BitmapFactory.decodeStream(in, null, o); } finally { if (in != null) in.close(); }
                m.largura = Math.max(0, o.outWidth);
                m.altura = Math.max(0, o.outHeight);
            } catch (Exception naoAbre) { }
            return m;
        }
        MediaMetadataRetriever r = new MediaMetadataRetriever();
        try {
            r.setDataSource(x, u);
            m.seg = numero(r, MediaMetadataRetriever.METADATA_KEY_DURATION) / 1000.0;
            m.largura = numero(r, MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH);
            m.altura = numero(r, MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT);
            if (numero(r, MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION) % 180 != 0) {
                int l = m.largura;
                m.largura = m.altura;
                m.altura = l;
            }
            m.titulo = dado(r, MediaMetadataRetriever.METADATA_KEY_TITLE);
            m.artista = dado(r, MediaMetadataRetriever.METADATA_KEY_ARTIST);
            m.album = dado(r, MediaMetadataRetriever.METADATA_KEY_ALBUM);
        } catch (RuntimeException semDados) {
        } finally {
            try { r.release(); } catch (Exception jaFoi) { }
        }
        return m;
    }

    private static String dado(MediaMetadataRetriever r, int chave) {
        String s = r.extractMetadata(chave);
        return s == null ? "" : s.trim();
    }

    private static int numero(MediaMetadataRetriever r, int chave) {
        String s = dado(r, chave);
        return s.isEmpty() ? 0 : Integer.parseInt(s);
    }
}
