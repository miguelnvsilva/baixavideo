package br.miguel.baixavideo;

import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.os.Build;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import org.json.JSONArray;
import org.json.JSONObject;

/** Procura versao nova nas Releases do GitHub, baixa o APK, confere e entrega ao instalador do Android. */
final class Atualizador {
    private static final int VIGIA = 7, AGORA = 8;
    static final String REPO = "miguelnvsilva/baixavideo";

    static final class Versao {
        String nome, notas, url, sha;
        long tamanho;
        int baixada;
    }

    interface Progresso { void em(int pct); }

    private Atualizador() {}

    static String instalada(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            throw new RuntimeException(e);
        }
    }

    private static HttpURLConnection abrir(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(20000);
        c.setReadTimeout(30000);
        c.setRequestProperty("User-Agent", "BaixaVideo");
        if (c.getResponseCode() != 200) throw new IOException("O GitHub respondeu " + c.getResponseCode());
        return c;
    }

    /** A pessoa autorizou este app a instalar atualizacoes? */
    static boolean podeInstalar(Context c) {
        if (Build.VERSION.SDK_INT < 26) return true;
        try { // API 26, por reflexao
            return (Boolean) PackageManager.class.getMethod("canRequestPackageInstalls").invoke(c.getPackageManager());
        } catch (Exception e) {
            return true;
        }
    }

    static boolean sozinho(Context c) { return c.getSharedPreferences("app", Context.MODE_PRIVATE).getBoolean("sozinho", true); }

    /** Liga ou desliga a procura em segundo plano, so no Wi-Fi: a cada 6 horas, ou a cada hora no modo dono. */
    static void agendar(Context c) {
        JobScheduler js = (JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (!sozinho(c)) { js.cancel(VIGIA); js.cancel(AGORA); return; }
        long cada = (dono(c) ? 1 : 6) * 3600000L;
        for (JobInfo j : js.getAllPendingJobs()) if (j.getId() == VIGIA && j.getIntervalMillis() == cada) return;
        js.schedule(tarefa(c, VIGIA).setPeriodic(cada).setPersisted(true).build());
    }

    /** Achou versao nova com o app aberto: baixa ja, sem esperar a proxima ronda. */
    static void baixarAgora(Context c) {
        if (sozinho(c)) ((JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE)).schedule(tarefa(c, AGORA).build());
    }

    private static JobInfo.Builder tarefa(Context c, int id) {
        return new JobInfo.Builder(id, new ComponentName(c, Vigia.class)).setRequiredNetworkType(JobInfo.NETWORK_TYPE_UNMETERED);
    }

    static void avisar(Context c, String titulo, String texto, Intent abrir) {
        ((NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).notify(40,
                Servico.montar(c, abrir, titulo, texto).setAutoCancel(true).build());
    }

    /** Abre a tela de atualizar ja instalando. */
    static Intent telaInstalar(Context c) { return new Intent(c, AtualizarTela.class).putExtra("instalar", true); }

    /** No modo dono entram tambem as versoes de teste, que no GitHub sao pre-releases. */
    static boolean dono(Context c) { return c.getSharedPreferences("app", Context.MODE_PRIVATE).getBoolean("dono", false); }

    static Versao ultima(Context c) throws Exception {
        String base = "https://api.github.com/repos/" + REPO + "/releases";
        if (!dono(c)) return ler(new JSONObject(texto(base + "/latest")));
        Versao melhor = null;
        JSONArray rs = new JSONArray(texto(base + "?per_page=15"));
        for (int i = 0; i < rs.length(); i++) {
            if (rs.getJSONObject(i).optBoolean("draft")) continue;
            Versao v = ler(rs.getJSONObject(i));
            if (v.url != null && (melhor == null || Comando.maisNova(v.nome, melhor.nome))) melhor = v;
        }
        if (melhor == null) throw new IOException("Nenhuma versão publicada.");
        return melhor;
    }

    /** Versoes publicas, da mais nova para a mais antiga. */
    static java.util.List<Versao> publicas() throws Exception {
        java.util.List<Versao> r = new java.util.ArrayList<Versao>();
        JSONArray rs = new JSONArray(texto("https://api.github.com/repos/" + REPO + "/releases?per_page=100"));
        for (int i = 0; i < rs.length(); i++) {
            JSONObject j = rs.getJSONObject(i);
            if (!j.optBoolean("draft") && !j.optBoolean("prerelease")) r.add(ler(j));
        }
        return r;
    }

    private static String texto(String url) throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        Pacote.copiar(abrir(url).getInputStream(), o);
        return o.toString("UTF-8");
    }

    private static Versao ler(JSONObject j) throws Exception {
        Versao v = new Versao();
        v.nome = j.getString("tag_name").replaceFirst("^[vV]", "");
        v.notas = j.isNull("body") ? "" : j.getString("body").trim();
        JSONArray as = j.getJSONArray("assets");
        for (int i = 0; i < as.length(); i++) {
            JSONObject a = as.getJSONObject(i);
            if (!a.getString("name").endsWith(".apk")) continue;
            v.url = a.getString("browser_download_url");
            v.tamanho = a.getLong("size");
            String d = a.isNull("digest") ? "" : a.optString("digest");
            v.baixada = a.optInt("download_count");
            v.sha = d.startsWith("sha256:") ? d.substring(7) : null;
            break;
        }
        return v;
    }

    static synchronized File baixar(Context c, Versao v, Progresso p) throws Exception {
        File f = new File(c.getCacheDir(), "atualizacao.apk");
        if (v.sha != null && f.length() == v.tamanho && v.sha.equalsIgnoreCase(sha(f))) return f; // ja baixado
        InputStream in = abrir(v.url).getInputStream();
        OutputStream out = new FileOutputStream(f);
        try {
            byte[] b = new byte[65536];
            long feito = 0;
            int n, ultimo = -1;
            while ((n = in.read(b)) > 0) {
                out.write(b, 0, n);
                feito += n;
                int pct = (int) (100 * feito / Math.max(1, v.tamanho));
                if (pct != ultimo) p.em(ultimo = pct);
            }
        } finally {
            in.close();
            out.close();
        }
        if (f.length() != v.tamanho || v.sha != null && !v.sha.equalsIgnoreCase(sha(f))) {
            f.delete();
            throw new IOException("O download ficou incompleto. Tente de novo.");
        }
        return f;
    }

    private static String sha(File f) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        InputStream in = new FileInputStream(f);
        try {
            byte[] b = new byte[65536];
            int n;
            while ((n = in.read(b)) > 0) md.update(b, 0, n);
        } finally {
            in.close();
        }
        StringBuilder s = new StringBuilder();
        for (byte x : md.digest()) s.append(String.format("%02x", x));
        return s.toString();
    }

    /** O Android confere a assinatura e, se precisar, pede a confirmacao da pessoa; a resposta chega em Instalacao. */
    static void instalar(Context c, File f) throws Exception {
        PackageInstaller pi = c.getPackageManager().getPackageInstaller();
        PackageInstaller.SessionParams sp = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        sp.setAppPackageName(c.getPackageName());
        sp.setSize(f.length());
        if (Build.VERSION.SDK_INT >= 31) {
            try { // setRequireUserAction(USER_ACTION_NOT_REQUIRED), API 31: se o Android aceitar, atualiza sem perguntar
                sp.getClass().getMethod("setRequireUserAction", int.class).invoke(sp, 2);
            } catch (Exception pergunta) { }
        }
        c.getSharedPreferences("app", Context.MODE_PRIVATE).edit().putBoolean("instalando", true).commit();
        int id = pi.createSession(sp);
        PackageInstaller.Session s = pi.openSession(id);
        boolean ok = false;
        try {
            OutputStream out = s.openWrite("app", 0, f.length());
            InputStream in = new FileInputStream(f);
            try {
                byte[] b = new byte[65536];
                int n;
                while ((n = in.read(b)) > 0) out.write(b, 0, n);
                s.fsync(out);
            } finally {
                in.close();
                out.close();
            }
            // o instalador preenche a resposta neste intent, por isso precisa ser mutavel (FLAG_MUTABLE, API 31)
            int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 31 ? 0x02000000 : 0);
            s.commit(PendingIntent.getBroadcast(c, id, new Intent(c, Instalacao.class), flags).getIntentSender());
            ok = true;
        } finally {
            if (!ok) s.abandon();
            s.close();
        }
    }
}
