package br.miguel.baixavideo;

import android.content.Context;
import android.system.Os;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Python + ffmpeg + yt-dlp dentro do app. */
final class Motor {
    private static final String OFICIAL = "https://github.com/yt-dlp/yt-dlp/releases/latest/download/";

    private final Context ctx;
    private final File base, python, ffmpeg, ytdlp, imagens, bin;

    Motor(Context c) {
        ctx = c.getApplicationContext();
        base = new File(ctx.getNoBackupFilesDir(), "motor");
        python = new File(base, "python");
        ffmpeg = new File(base, "ffmpeg");
        ytdlp = new File(base, "yt-dlp");
        imagens = new File(base, "imagens");
        bin = new File(ctx.getApplicationInfo().nativeLibraryDir);
    }

    /** So demora na primeira vez, ou depois de atualizar o app. */
    synchronized void preparar() throws Exception {
        long versao = ctx.getPackageManager().getPackageInfo(ctx.getPackageName(), 0).lastUpdateTime;
        File ok = new File(base, "ok-" + versao);
        if (ok.exists()) return;
        // se o yt-dlp daqui ja foi atualizado e e mais novo que o do APK, guarda ele
        File guardado = new File(base.getParentFile(), "yt-dlp.guardado");
        String antiga = linha(new File(base, "versao.txt"));
        ByteArrayOutputStream doApk = new ByteArrayOutputStream();
        Pacote.copiar(ctx.getAssets().open("ytdlp.versao"), doApk);
        if (antiga != null && Comando.maisNova(antiga, doApk.toString("UTF-8"))) ytdlp.renameTo(guardado);
        Pacote.apagar(base);
        base.mkdirs();
        Pacote.Ligador lig = new Pacote.Ligador() {
            @Override public void ligar(String alvo, String caminho) throws Exception { Os.symlink(alvo, caminho); }
        };
        Pacote.extrair(new File(bin, "libpython.zip.so"), python, lig);
        Pacote.extrair(new File(bin, "libffmpeg.zip.so"), ffmpeg, lig);
        if (!guardado.exists() || !guardado.renameTo(ytdlp)) Pacote.copiar(ctx.getAssets().open("ytdlp"), new FileOutputStream(ytdlp));
        Pacote.copiar(ctx.getAssets().open("imagens"), new FileOutputStream(imagens));
        if (!ok.createNewFile()) throw new IOException("nao consegui preparar o motor");
    }

    private Process iniciar(File programa, List<String> args) throws IOException {
        List<String> cmd = new ArrayList<String>();
        cmd.add(new File(bin, "libpython.so").getPath());
        cmd.add(programa.getPath());
        cmd.addAll(args);
        return rodar(cmd);
    }

    /** Roda o ffmpeg com estes argumentos. */
    Process ffmpeg(List<String> args) throws IOException {
        List<String> cmd = new ArrayList<String>();
        cmd.add(new File(bin, "libffmpeg.so").getPath());
        cmd.addAll(args);
        return rodar(cmd);
    }

    /** modelo: "foto" ou "desenho", em assets/ampliador. Os arquivos tem os pontos da imagem, sem compressao. */
    Process ampliar(String modelo, File de, int largura, int altura, int vezes, File para) throws IOException {
        List<String> cmd = new ArrayList<String>();
        cmd.add(new File(bin, "libampliador.so").getPath());
        for (String fim : new String[] {".param", ".bin"}) {
            File f = new File(base, modelo + fim), novo = new File(base, "modelo.novo");
            if (!f.exists()) {
                Pacote.copiar(ctx.getAssets().open("ampliador/" + modelo + fim), new FileOutputStream(novo));
                if (!novo.renameTo(f)) throw new IOException("nao consegui preparar o modelo");
            }
            cmd.add(f.getPath());
        }
        for (Object o : new Object[] {de, largura, altura, vezes, para}) cmd.add(String.valueOf(o));
        return rodar(cmd);
    }

    /** Separa a figura do fundo, com o modelo de assets/recorte. A saida tem um byte por ponto. */
    Process recortar(File de, int largura, int altura, File para) throws IOException {
        File pasta = new File(ctx.getNoBackupFilesDir(), "recorte");
        pasta.mkdirs();
        List<String> cmd = new ArrayList<String>();
        cmd.add(new File(bin, "libampliador.so").getPath());
        cmd.add("recortar");
        for (String nome : new String[] {"recorte.param", "recorte.bin"}) {
            File f = new File(pasta, nome), novo = new File(pasta, "novo");
            if (!f.exists()) {
                Pacote.copiar(ctx.getAssets().open("recorte/" + nome), new FileOutputStream(novo));
                if (!novo.renameTo(f)) throw new IOException("nao consegui preparar o modelo");
            }
            cmd.add(f.getPath());
        }
        for (Object o : new Object[] {de, largura, altura, para}) cmd.add(String.valueOf(o));
        return rodar(cmd);
    }

    private Process rodar(List<String> cmd) throws IOException {
        ProcessBuilder pb = new ProcessBuilder(cmd).redirectErrorStream(true);
        Map<String, String> env = pb.environment();
        env.put("LD_LIBRARY_PATH", python + "/usr/lib:" + ffmpeg + "/usr/lib");
        env.put("SSL_CERT_FILE", python + "/usr/etc/tls/cert.pem");
        env.put("PYTHONHOME", python + "/usr");
        env.put("PYTHONUTF8", "1");
        env.put("PYTHONUNBUFFERED", "1");
        env.put("HOME", base.getPath());
        env.put("TMPDIR", ctx.getCacheDir().getPath());
        env.put("PATH", System.getenv("PATH") + ":" + bin);
        Process p = pb.start();
        p.getOutputStream().close();
        return p;
    }

    Process baixar(String url, String qualidade, File pasta) throws IOException {
        return iniciar(ytdlp, Comando.args(url, qualidade, pasta.getPath(),
                new File(ctx.getCacheDir(), "yt-dlp").getPath(),
                new File(bin, "libffmpeg.so").getPath(), new File(bin, "libqjs.so").getPath()));
    }

    /** Baixa ate 20 imagens do link, com o gallery-dl (imagens.py). */
    Process imagens(String url, File pasta) throws IOException {
        List<String> args = new ArrayList<String>();
        for (String a : new String[] {pasta.getPath(), "20", url}) args.add(a);
        return iniciar(imagens, args);
    }

    /** Versao do yt-dlp em uso. Fica guardada, porque perguntar ao programa demora. */
    synchronized String versaoAtual() throws Exception {
        String v = linha(new File(base, "versao.txt"));
        if (v != null) return v;
        v = versao(ytdlp);
        guardarVersao(v);
        return v;
    }

    /** Primeira linha do arquivo, ou null. */
    private static String linha(File f) throws IOException {
        if (!f.exists()) return null;
        BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(f), "UTF-8"));
        try {
            String v = r.readLine();
            return v == null || v.isEmpty() ? null : v;
        } finally {
            r.close();
        }
    }

    private void guardarVersao(String v) throws IOException {
        FileOutputStream o = new FileOutputStream(new File(base, "versao.txt"));
        try { o.write(v.getBytes("UTF-8")); } finally { o.close(); }
    }

    private String versao(File programa) throws Exception {
        List<String> a = new ArrayList<String>();
        a.add("--ignore-config");
        a.add("--version");
        Process p = iniciar(programa, a);
        BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), "UTF-8"));
        String l, ultima = "";
        while ((l = r.readLine()) != null) ultima = l.trim();
        if (p.waitFor() != 0) throw new IOException(ultima);
        return ultima;
    }

    /** Baixa o yt-dlp oficial, confere o SHA-256 e so troca se ele rodar. */
    synchronized String atualizar() throws Exception {
        preparar();
        String esperado = null;
        ByteArrayOutputStream somas = new ByteArrayOutputStream();
        Pacote.copiar(abrir("SHA2-256SUMS"), somas);
        for (String l : somas.toString("UTF-8").split("\n")) {
            String[] p = l.trim().split("\\s+");
            if (p.length == 2 && p[1].equals("yt-dlp")) esperado = p[0];
        }
        if (esperado == null) throw new IOException("lista de verificacao sem yt-dlp");
        File novo = new File(base, "yt-dlp.novo");
        try {
            Pacote.copiar(abrir("yt-dlp"), new FileOutputStream(novo));
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            InputStream in = new FileInputStream(novo);
            byte[] b = new byte[65536];
            int n;
            while ((n = in.read(b)) > 0) md.update(b, 0, n);
            in.close();
            StringBuilder hex = new StringBuilder();
            for (byte x : md.digest()) hex.append(String.format("%02x", x));
            if (!hex.toString().equalsIgnoreCase(esperado)) throw new IOException("arquivo corrompido");
            String v = versao(novo);
            if (!novo.renameTo(ytdlp)) throw new IOException("nao consegui trocar o arquivo");
            guardarVersao(v);
            return v;
        } finally {
            novo.delete();
        }
    }

    private InputStream abrir(String nome) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(OFICIAL + nome).openConnection();
        c.setConnectTimeout(20000);
        c.setReadTimeout(30000);
        if (c.getResponseCode() != 200) throw new IOException("GitHub respondeu " + c.getResponseCode());
        return c.getInputStream();
    }
}
