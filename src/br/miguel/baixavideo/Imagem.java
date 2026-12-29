package br.miguel.baixavideo;

import android.content.Context;
import android.graphics.*;
import android.media.ExifInterface;
import android.os.Build;
import java.io.*;
import java.nio.channels.FileChannel;

/** Le, entrega ao ampliador e grava imagens. */
final class Imagem {
    private Imagem() {}

    /** Abre a imagem ja em pe. */
    static Bitmap abrir(File f) throws IOException {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getPath(), o);
        if (o.outWidth <= 0) throw new IOException("invalid data");
        if (Comando.vezes(o.outWidth, o.outHeight) == 0) throw new IOException("imagem grande: " + o.outWidth + "x" + o.outHeight);
        return emPe(f, opcoes());
    }

    /** Abre a imagem em pe, diminuida ate caber em tantos pontos. */
    static Bitmap reduzida(File f, long pontos) throws IOException {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getPath(), o);
        if (o.outWidth <= 0) throw new IOException("invalid data");
        int s = 1;
        while ((long) o.outWidth * o.outHeight / s / s > pontos) s *= 2;
        o = opcoes();
        o.inSampleSize = s;
        return emPe(f, o);
    }

    private static BitmapFactory.Options opcoes() {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inPreferredConfig = Bitmap.Config.ARGB_8888;
        if (Build.VERSION.SDK_INT >= 26) try { // API 26, por reflexao: todas as cores no mesmo padrao, o sRGB
            Class<?> cs = Class.forName("android.graphics.ColorSpace"), nomes = Class.forName("android.graphics.ColorSpace$Named");
            Object srgb = cs.getMethod("get", nomes).invoke(null, nomes.getField("SRGB").get(null));
            BitmapFactory.Options.class.getField("inPreferredColorSpace").set(o, srgb);
        } catch (Exception semEspaco) { }
        return o;
    }

    private static Bitmap emPe(File f, BitmapFactory.Options o) throws IOException {
        Bitmap b = BitmapFactory.decodeFile(f.getPath(), o);
        if (b == null) throw new IOException("invalid data");
        int g = 0;
        try {
            int e = new ExifInterface(f.getPath()).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1);
            g = e == ExifInterface.ORIENTATION_ROTATE_90 ? 90 : e == ExifInterface.ORIENTATION_ROTATE_180 ? 180 : e == ExifInterface.ORIENTATION_ROTATE_270 ? 270 : 0;
        } catch (IOException semExif) { }
        if (g == 0) return b;
        Matrix m = new Matrix();
        m.postRotate(g);
        return Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, false);
    }

    static void gravarPontos(Bitmap b, File f) throws IOException {
        RandomAccessFile r = new RandomAccessFile(f, "rw");
        try { b.copyPixelsToBuffer(r.getChannel().map(FileChannel.MapMode.READ_WRITE, 0, b.getWidth() * 4L * b.getHeight())); }
        finally { r.close(); }
    }

    static Bitmap lerPontos(File f, int largura, int altura, boolean transparente) throws IOException {
        Bitmap b = Bitmap.createBitmap(largura, altura, Bitmap.Config.ARGB_8888);
        b.setHasAlpha(transparente);
        RandomAccessFile r = new RandomAccessFile(f, "r");
        try { b.copyPixelsFromBuffer(r.getChannel().map(FileChannel.MapMode.READ_ONLY, 0, largura * 4L * altura)); }
        finally { r.close(); }
        return b;
    }

    static void salvar(Bitmap b, File f) throws IOException {
        OutputStream o = new BufferedOutputStream(new FileOutputStream(f), 65536);
        try {
            if (!b.compress(f.getName().endsWith(".png") ? Bitmap.CompressFormat.PNG : Bitmap.CompressFormat.JPEG, 95, o)) throw new IOException("no space left");
        } finally { o.close(); }
    }

    /** Copia da figurinha sem o fundo, ou null se ela ja vem sem fundo ou se nao deu para separar. */
    static Bitmap tirarFundo(Context c, Bitmap b) throws Exception {
        int w = b.getWidth(), h = b.getHeight();
        int[] p = new int[w * h];
        b.getPixels(p, 0, w, 0, 0, w, h);
        if (Recorte.semFundo(p, w, h)) return null;
        if (!Recorte.tirarLiso(p, w, h)) {
            File de = File.createTempFile("figura", null, c.getCacheDir()), para = File.createTempFile("figura", null, c.getCacheDir());
            try {
                gravarPontos(b, de);
                Process x = new Motor(c).recortar(de, w, h, para);
                BufferedReader r = new BufferedReader(new InputStreamReader(x.getInputStream(), "UTF-8"));
                String l, ultima = "";
                while ((l = r.readLine()) != null) ultima = l;
                if (x.waitFor() != 0) throw new IOException("recorte: " + ultima);
                byte[] figura = new byte[p.length];
                DataInputStream in = new DataInputStream(new FileInputStream(para));
                try { in.readFully(figura); } finally { in.close(); }
                if (!Recorte.aplicar(p, figura)) return null;
            } finally {
                de.delete();
                para.delete();
            }
        }
        return Bitmap.createBitmap(p, w, h, Bitmap.Config.ARGB_8888);
    }

    /** Um pedaco do meio, para a comparacao. */
    static Bitmap pedaco(Bitmap b, int vezes) {
        int w = b.getWidth() / vezes, h = b.getHeight() / vezes, l = Math.min(220, Math.min(w, h));
        // copia: o Bitmap original pode ser descartado depois
        return Bitmap.createBitmap(b, (w - l) / 2 * vezes, (h - l) * 2 / 5 * vezes, l * vezes, l * vezes).copy(Bitmap.Config.ARGB_8888, false);
    }
}
