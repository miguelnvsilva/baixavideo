package br.miguel.baixavideo;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import java.io.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/** Coloca o arquivo pronto na galeria do celular. */
final class Galeria {
    private Galeria() {}

    static String mime(String nome) {
        String e = nome.substring(nome.lastIndexOf('.') + 1).toLowerCase();
        if (e.equals("mp4") || e.equals("m4v")) return "video/mp4";
        if (e.equals("mkv")) return "video/x-matroska";
        if (e.equals("webm")) return "video/webm";
        if (e.equals("mov")) return "video/quicktime";
        if (e.equals("mp3")) return "audio/mpeg";
        if (e.equals("m4a")) return "audio/mp4";
        if (e.equals("jpg") || e.equals("jpeg")) return "image/jpeg";
        for (String i : new String[] {"png", "webp", "gif", "heic", "avif"}) if (e.equals(i)) return "image/" + i;
        return "application/octet-stream";
    }

    /** Muda o nome no celular e devolve o nome que ficou, com a extensao. */
    static String renomear(Context c, Uri u, String novo) throws IOException {
        ContentResolver r = c.getContentResolver();
        ContentValues v = new ContentValues();
        if (Build.VERSION.SDK_INT < 29) { // antes do Android 10 a galeria nao mexe no arquivo
            File f = new File(coluna(r, u, "_data")), d = new File(f.getParentFile(), novo);
            if (d.exists()) throw new IOException("Já existe um arquivo com esse nome.");
            if (!f.renameTo(d)) throw new IOException("O Android não permitiu renomear o arquivo.");
            v.put("_data", d.getPath());
        }
        v.put("_display_name", novo);
        try {
            if (r.update(u, v, null, null) == 0) throw new IOException("O arquivo não está mais no celular.");
        } catch (IllegalStateException repetido) {
            throw new IOException("Já existe um arquivo com esse nome.");
        }
        return coluna(r, u, "_display_name");
    }

    static String coluna(ContentResolver r, Uri u, String nome) throws IOException {
        Cursor c = r.query(u, new String[] {nome}, null, null, null);
        try {
            if (c == null || !c.moveToFirst() || c.isNull(0)) throw new IOException("O arquivo não está mais no celular.");
            return c.getString(0);
        } finally {
            if (c != null) c.close();
        }
    }

    static Uri salvar(Context c, File f, String mime) throws Exception {
        boolean video = mime.startsWith("video/"), audio = mime.startsWith("audio/"), imagem = mime.startsWith("image/");
        String pasta = video ? "Movies" : audio ? "Music" : imagem ? "Pictures" : "Download";
        if (Build.VERSION.SDK_INT >= 29) {
            Uri colecao = Uri.parse("content://media/external_primary/"
                    + (video ? "video/media" : audio ? "audio/media" : imagem ? "images/media" : "downloads"));
            ContentResolver r = c.getContentResolver();
            ContentValues v = new ContentValues();
            v.put("_display_name", f.getName());
            v.put("mime_type", mime);
            v.put("relative_path", pasta + "/BaixaVideo");
            v.put("is_pending", 1);
            Uri u = r.insert(colecao, v);
            if (u == null) throw new IOException("a galeria não aceitou o arquivo");
            try {
                OutputStream out = r.openOutputStream(u);
                if (out == null) throw new IOException("a galeria não aceitou o arquivo");
                Pacote.copiar(new FileInputStream(f), out);
                v.clear();
                v.put("is_pending", 0);
                r.update(u, v, null, null);
                return u;
            } catch (Exception e) {
                r.delete(u, null, null);
                throw e;
            }
        }
        File dir = new File(Environment.getExternalStoragePublicDirectory(pasta), "BaixaVideo");
        dir.mkdirs();
        String nome = f.getName();
        int p = nome.lastIndexOf('.');
        File destino = new File(dir, nome);
        for (int i = 1; destino.exists(); i++) destino = new File(dir, nome.substring(0, p) + " (" + i + ")" + nome.substring(p));
        Pacote.copiar(new FileInputStream(f), new FileOutputStream(destino));
        final AtomicReference<Uri> uri = new AtomicReference<Uri>();
        final CountDownLatch espera = new CountDownLatch(1);
        MediaScannerConnection.scanFile(c, new String[] {destino.getPath()}, new String[] {mime},
                new MediaScannerConnection.OnScanCompletedListener() {
                    @Override public void onScanCompleted(String caminho, Uri u) { uri.set(u); espera.countDown(); }
                });
        espera.await(10, TimeUnit.SECONDS);
        return uri.get();
    }
}
