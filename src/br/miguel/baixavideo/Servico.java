package br.miguel.baixavideo;

import android.app.*;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.net.Uri;
import java.io.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Baixa em segundo plano, um por vez, com notificacao. */
public class Servico extends Service {
    /** Fila unica: a atualizacao do motor usa a mesma, para nunca trocar o motor no meio de um download. */
    static final ExecutorService FILA = Executors.newSingleThreadExecutor();
    /** Mexer so na thread principal. */
    static final List<Tarefa> TAREFAS = new ArrayList<Tarefa>();
    private static final String CANAL = "downloads";

    private final Handler tela = new Handler(Looper.getMainLooper());
    private NotificationManager notif;
    private PowerManager.WakeLock acordado;
    private int pendentes;
    private long ultimaNotif;

    private static int ultimoId;

    static void baixar(Context c, String url, String qualidade) { pedir(c, new Tarefa(++ultimoId, url, qualidade)); }
    static void converter(Context c, Uri origem, String nome, long origemId) { pedir(c, new Tarefa(++ultimoId, Tarefa.MP3, origem, nome, origemId, "mp3", 0, 0)); }
    /** qualidade: "audio" ou "video". */
    static void cortar(Context c, Uri origem, String nome, long origemId, String qualidade, double ini, double fim) {
        pedir(c, new Tarefa(++ultimoId, Tarefa.CORTAR, origem, nome, origemId, qualidade, ini, fim));
    }
    static void comprimir(Context c, Uri origem, String nome, long origemId, String nivel) {
        pedir(c, new Tarefa(++ultimoId, Tarefa.COMPRIMIR, origem, nome, origemId, nivel, 0, 0));
    }

    /** modelo: "foto" ou "desenho". */
    static void melhorar(Context c, Uri origem, String nome, long origemId, String modelo) {
        pedir(c, new Tarefa(++ultimoId, Tarefa.MELHORAR, origem, nome, origemId, modelo, 0, 0));
    }

    private static void pedir(Context c, Tarefa t) {
        TAREFAS.add(0, t);
        c.startService(new Intent(c, Servico.class).putExtra("id", t.id));
    }

    @Override public void onCreate() {
        notif = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        acordado = ((PowerManager) getSystemService(POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "BaixaVideo:download");
        acordado.setReferenceCounted(false);
    }

    private Notification.Builder notificacao(Tarefa t, String titulo, String texto) {
        return notificacao(new Class<?>[] {BaixarTela.class, ConverterTela.class, CortarTela.class, ComprimirTela.class, MelhorarTela.class}[t.tipo], titulo, texto);
    }

    private Notification.Builder notificacao(Class<?> abre, String titulo, String texto) { return montar(this, new Intent(this, abre), titulo, texto); }

    static Notification.Builder montar(Context c, Intent abre, String titulo, String texto) {
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) {
            try { // API 26, chamada por reflexao porque o app e compilado com o SDK 23
                Class<?> cl = Class.forName("android.app.NotificationChannel");
                Object canal = cl.getConstructor(String.class, CharSequence.class, int.class).newInstance(CANAL, "Downloads", 2);
                NotificationManager.class.getMethod("createNotificationChannel", cl).invoke(c.getSystemService(NOTIFICATION_SERVICE), canal);
                b = Notification.Builder.class.getConstructor(Context.class, String.class).newInstance(c, CANAL);
            } catch (Exception e) { throw new RuntimeException(e); }
        } else {
            b = new Notification.Builder(c);
        }
        PendingIntent abrir = PendingIntent.getActivity(c, 0, abre.setAction(Intent.ACTION_MAIN), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        return b.setSmallIcon(R.drawable.seta).setContentTitle(titulo).setContentText(texto).setContentIntent(abrir);
    }

    @Override public int onStartCommand(Intent i, int flags, int startId) {
        Tarefa achada = null;
        int id = i == null ? -1 : i.getIntExtra("id", -1);
        for (Tarefa t : TAREFAS) if (t.id == id) achada = t;
        if (achada == null) {
            if (pendentes == 0) stopSelf();
            return START_NOT_STICKY;
        }
        final Tarefa t = achada;
        pendentes++;
        startForeground(1, notificacao(t, "BaixaVideo", "Preparando…").setOngoing(true).build());
        acordado.acquire(3 * 60 * 60 * 1000L);
        FILA.execute(new Runnable() {
            @Override public void run() {
                trabalhar(t);
                conquistas();
                tela.post(new Runnable() {
                    @Override public void run() { terminou(t); }
                });
            }
        });
        return START_NOT_STICKY;
    }

    private void conquistas() {
        try {
            for (String nome : Historico.de(this).conferirConquistas()) {
                getSharedPreferences("app", MODE_PRIVATE).edit().putString("ganhou", nome).apply(); // o Play comemora
                notif.notify(50 + Icones.posicao(nome), notificacao(ConquistasTela.class, "Ícone novo liberado: " + nome + "!",
                        "Toque para ver e usar").setAutoCancel(true).build());
            }
        } catch (RuntimeException semBanco) { }
    }

    private void terminou(Tarefa t) {
        if (t.estado != Tarefa.CANCELADO)
            notif.notify(100 + t.id, notificacao(t, t.estado == Tarefa.PRONTO ? t.pronto() : t.falhou(),
                    t.estado == Tarefa.PRONTO ? t.titulo : t.erro).setAutoCancel(true).build());
        if (--pendentes == 0) {
            if (acordado.isHeld()) acordado.release();
            stopForeground(true);
            stopSelf();
        }
    }

    private void trabalhar(Tarefa t) {
        File pasta = new File(getCacheDir(), "baixando");
        String versao = null;
        long inicio = 0;
        try {
            if (t.cancelar) { t.estado = Tarefa.CANCELADO; return; }
            t.estado = Tarefa.PREPARANDO;
            Motor motor = new Motor(this);
            motor.preparar();
            if (t.origem == null) t.motor = versao = motor.versaoAtual();
            inicio = SystemClock.elapsedRealtime();
            Pacote.apagar(pasta);
            pasta.mkdirs();
            if (t.origem == null && "imagem".equals(t.qualidade)) {
                t.motor = versao = "?"; // o proprio programa diz a versao dele
                List<File> fs = imagens(t, motor, pasta);
                if (t.cancelar) { t.estado = Tarefa.CANCELADO; return; }
                versao = t.motor;
                t.estado = Tarefa.FINALIZANDO;
                List<Object[]> salvas = new ArrayList<Object[]>();
                for (File f : fs) {
                    String m = Galeria.mime(f.getName()), n = f.getName();
                    salvas.add(new Object[] {n.substring(0, n.lastIndexOf('.')), m, Galeria.salvar(this, f, m), f.length()});
                }
                t.mime = (String) salvas.get(0)[1];
                t.uri = (Uri) salvas.get(0)[2];
                t.titulo = salvas.get(0)[0] + (salvas.size() == 1 ? "" : " e mais " + (salvas.size() - 1));
                Historico.de(this).baixouImagens(t.url, versao, segundos(inicio), salvas);
                t.estado = Tarefa.PRONTO;
                return;
            }
            File pronto = t.origem != null ? editar(t, motor, pasta) : baixar(t, motor, pasta);
            if (t.cancelar) { t.estado = Tarefa.CANCELADO; return; }
            t.estado = Tarefa.FINALIZANDO;
            String nome = pronto.getName();
            t.mime = Galeria.mime(nome);
            long tamanho = pronto.length();
            t.uri = Galeria.salvar(this, pronto, t.mime);
            t.titulo = nome.substring(0, nome.lastIndexOf('.'));
            if (t.origem != null) Historico.de(this).converteu(t.origemId, t.titulo, t.mime, t.uri, tamanho,
                    t.tipo == Tarefa.COMPRIMIR ? t.qualidade : null, t.mbAntes);
            else Historico.de(this).baixou(t.url, t.qualidade, versao, segundos(inicio), t.titulo, t.mime, t.uri, tamanho);
            t.estado = Tarefa.PRONTO;
        } catch (Throwable e) {
            if (t.cancelar) { t.estado = Tarefa.CANCELADO; return; }
            t.detalhe = String.valueOf(e.getMessage() != null ? e.getMessage() : e);
            t.erro = t.origem != null ? Comando.explicarArquivo(t.detalhe, t.tipo == Tarefa.MP3) : "imagem".equals(t.qualidade) ? Comando.explicarImagem(t.detalhe) : Comando.explicar(t.detalhe);
            if (versao != null && t.motor != null) versao = t.motor;
            if (versao != null && t.uri == null) {
                try { Historico.de(this).falhou(t.url, t.qualidade, versao, segundos(inicio), t.detalhe); }
                catch (RuntimeException semBanco) { }
            }
            t.estado = Tarefa.ERRO;
        } finally {
            t.processo = null;
            Pacote.apagar(pasta);
        }
    }

    private static long segundos(long inicio) { return Math.round((SystemClock.elapsedRealtime() - inicio) / 1000.0); }

    private static BufferedReader acompanhar(Tarefa t, Process p) throws IOException {
        t.processo = p;
        if (t.cancelar) p.destroy();
        return new BufferedReader(new InputStreamReader(p.getInputStream(), "UTF-8"));
    }

    private File baixar(Tarefa t, Motor motor, File pasta) throws Exception {
        List<String> doSom = Som.videos(this, t.url, t);
        if (doSom == null) return baixar(t, t.url, motor, pasta);
        t.qualidade = "mp3";
        IOException falha = null;
        for (String v : doSom) {
            if (t.cancelar) break;
            try { return baixar(t, v, motor, pasta); }
            catch (IOException e) { falha = e; Pacote.apagar(pasta); pasta.mkdirs(); }
        }
        throw new IOException("som do TikTok: " + (falha == null ? "nenhum vídeo na página do som" : falha.getMessage()));
    }

    private File baixar(Tarefa t, String url, Motor motor, File pasta) throws Exception {
        Process p = motor.baixar(url, t.qualidade, pasta);
        BufferedReader r = acompanhar(t, p);
        String l, ultima = "", erro = "";
        while ((l = r.readLine()) != null) {
            double[] g = Comando.progresso(l);
            if (g != null) {
                t.pct = g[0];
                t.vel = g[1];
                t.audio = g[2] == 1;
                t.estado = Tarefa.BAIXANDO;
                avisar(t);
            } else {
                if (l.startsWith("ERROR:")) erro = l;
                if (!l.trim().isEmpty()) ultima = l;
                if (l.startsWith("[Merger]") || l.startsWith("[ExtractAudio]")) t.estado = Tarefa.FINALIZANDO;
            }
        }
        int saida = p.waitFor();
        File pronto = null;
        File[] fs = pasta.listFiles();
        if (fs != null) for (File f : fs) if (pronto == null || f.length() > pronto.length()) pronto = f;
        if (saida != 0 || pronto == null) throw new IOException(!erro.isEmpty() ? erro : saida != 0 ? ultima : "no video");
        return pronto;
    }

    private List<File> imagens(Tarefa t, Motor motor, File pasta) throws Exception {
        t.estado = Tarefa.BAIXANDO;
        avisar(t);
        Process p = motor.imagens(t.url, pasta);
        BufferedReader r = acompanhar(t, p);
        String l, erro = "";
        while ((l = r.readLine()) != null) {
            if (l.startsWith("VERSAO ")) t.motor = l.substring(7).trim();
            else if (l.startsWith("ERROR:") || l.contains("[error]") || l.startsWith("gallery-dl:") || l.startsWith("instagram:")) erro += l + "\n";
        }
        p.waitFor();
        List<File> r2 = new ArrayList<File>();
        File[] fs = pasta.listFiles();
        if (fs != null) for (File f : fs) if (f.length() > 0 && Galeria.mime(f.getName()).startsWith("image/")) r2.add(f);
        java.util.Collections.sort(r2);
        if (r2.isEmpty() && !t.cancelar) throw new IOException(erro.isEmpty() ? "nenhuma imagem" : erro.trim());
        return r2;
    }

    /** Converter, cortar, comprimir ou melhorar. */
    private File editar(Tarefa t, Motor motor, File pasta) throws Exception {
        // o ffmpeg precisa de um arquivo de verdade: copia para a pasta temporaria do app
        File entrada = new File(pasta, "entrada"), saida;
        boolean som = t.tipo == Tarefa.MP3 || "audio".equals(t.qualidade);
        String nivel = "media".equals(t.qualidade) ? "média" : t.qualidade;
        saida = new File(pasta, Comando.nomeSaida(t.titulo, t.tipo == Tarefa.CORTAR ? " (corte)"
                : t.tipo == Tarefa.COMPRIMIR ? " (compressão " + nivel + ")" : "", som ? ".mp3" : ".mp4"));
        InputStream in = getContentResolver().openInputStream(t.origem);
        if (in == null) throw new IOException("não abre");
        FileOutputStream out = new FileOutputStream(entrada);
        try {
            byte[] b = new byte[262144];
            int n;
            while (!t.cancelar && (n = in.read(b)) > 0) out.write(b, 0, n);
        } finally {
            in.close();
            out.close();
        }
        if (t.cancelar) return null;
        t.mbAntes = entrada.length() / 1048576.0;
        if (t.tipo == Tarefa.MELHORAR) return melhorar(t, motor, entrada, pasta);
        Process p = motor.ffmpeg(t.tipo == Tarefa.MP3 ? Comando.argsMp3(entrada.getPath(), saida.getPath())
                : t.tipo == Tarefa.CORTAR ? Comando.argsCortar(entrada.getPath(), saida.getPath(), t.ini, t.fim, som)
                : Comando.argsComprimir(entrada.getPath(), saida.getPath(), t.qualidade));
        BufferedReader r = acompanhar(t, p);
        t.estado = Tarefa.BAIXANDO;
        double total = t.tipo == Tarefa.CORTAR ? t.fim - t.ini : -1;
        StringBuilder fim = new StringBuilder();
        String l;
        while ((l = r.readLine()) != null) {
            if (total < 0) total = Comando.duracao(l);
            double feito = Comando.convertido(l);
            if (feito >= 0 && total > 0) {
                t.pct = Math.min(100, 100 * feito / total);
                avisar(t);
            }
            if (l.indexOf('=') < 0 || l.indexOf(' ') >= 0) {
                fim.append(l).append('\n');
                if (fim.length() > 1500) fim.delete(0, fim.length() - 1500);
            }
        }
        if (p.waitFor() != 0 || saida.length() == 0) throw new IOException(fim.toString().trim());
        t.mbDepois = saida.length() / 1048576.0;
        if (t.tipo == Tarefa.COMPRIMIR && t.mbDepois > t.mbAntes * 0.97) throw new IOException("nao diminuiu: de " + entrada.length() + " para " + saida.length() + " bytes");
        return saida;
    }

    private File melhorar(Tarefa t, Motor motor, File entrada, File pasta) throws Exception {
        android.graphics.Bitmap b = Imagem.abrir(entrada);
        int w = b.getWidth(), h = b.getHeight(), vezes = Comando.vezes(w, h);
        boolean transparente = b.hasAlpha();
        android.graphics.Bitmap antes = Imagem.pedaco(b, 1);
        File de = new File(pasta, "de"), para = new File(pasta, "para");
        Imagem.gravarPontos(b, de);
        b.recycle();
        Process p = motor.ampliar(t.qualidade, de, w, h, vezes, para);
        BufferedReader r = acompanhar(t, p);
        t.estado = Tarefa.BAIXANDO;
        t.pct = 0;
        long comeco = SystemClock.elapsedRealtime();
        String l, ultima = "";
        while ((l = r.readLine()) != null) {
            if (l.startsWith("P ")) { 
                t.pct = Integer.parseInt(l.substring(2).trim());
                double foi = (SystemClock.elapsedRealtime() - comeco) / 1000.0;
                if (t.pct >= 5 && t.pct < 100) t.falta = foi * (100 - t.pct) / t.pct;
                avisar(t);
            }
            else if (!l.trim().isEmpty()) ultima = l;
        }
        int fim = p.waitFor();
        if (t.cancelar) return null;
        if (fim != 0) throw new IOException("ampliador, código " + fim + ": " + ultima);
        t.estado = Tarefa.FINALIZANDO;
        b = Imagem.lerPontos(para, w * vezes, h * vezes, transparente);
        File saida = new File(pasta, Comando.nomeSaida(t.titulo, " (melhorada)", transparente ? ".png" : ".jpg"));
        Imagem.salvar(b, saida);
        t.depois = Imagem.pedaco(b, vezes);
        t.antes = antes;
        t.levou = (SystemClock.elapsedRealtime() - comeco) / 1000.0;
        b.recycle();
        return saida;
    }

    private void avisar(Tarefa t) {
        long agora = SystemClock.elapsedRealtime();
        if (agora - ultimaNotif < 1000) return;
        ultimaNotif = agora;
        notif.notify(1, notificacao(t, "BaixaVideo", t.status()).setOngoing(true)
                .setProgress(100, (int) Math.max(0, t.pct), t.pct < 0).build());
    }

    @Override public IBinder onBind(Intent i) { return null; }
}
