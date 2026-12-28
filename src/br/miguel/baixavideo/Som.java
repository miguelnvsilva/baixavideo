package br.miguel.baixavideo;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.webkit.ValueCallback;
import android.webkit.WebView;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** O yt-dlp nao le paginas de som do TikTok: aqui o app acha videos que usam o som, o original primeiro. */
final class Som {
    private static final String NAVEGADOR = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/140.0.0.0 Safari/537.36";

    private Som() {}

    /** Devolve null se o link nao for de um som; lista vazia se for, mas nenhum video apareceu. */
    static List<String> videos(Context c, String link, Tarefa t) throws IOException {
        if (!Comando.podeSerSom(link)) return null;
        String fim = link;
        for (int i = 0; i < 5 && Comando.idDoSom(fim) == null && Comando.podeSerSom(fim); i++) {
            HttpURLConnection h = abrir(fim);
            h.setInstanceFollowRedirects(false);
            try {
                int r = h.getResponseCode();
                String para = h.getHeaderField("Location");
                if (r < 300 || r > 399 || para == null) break;
                fim = new URL(new URL(fim), para).toString();
            } finally { h.disconnect(); }
        }
        String id = Comando.idDoSom(fim);
        if (id == null) return null;
        String pagina = "https://www.tiktok.com/embed/music/" + id;
        List<String> r = new ArrayList<String>();
        HttpURLConnection h = abrir(pagina);
        try {
            if (h.getResponseCode() == 200) r = Comando.videosDoSom(ler(h.getInputStream()), id);
        } finally { h.disconnect(); }
        return r.isEmpty() && !t.cancelar ? comNavegador(c, pagina, id, t) : r;
    }

    private static HttpURLConnection abrir(String url) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
        h.setConnectTimeout(20000);
        h.setReadTimeout(20000);
        h.setRequestProperty("User-Agent", NAVEGADOR);
        return h;
    }

    private static String ler(InputStream in) throws IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        try {
            byte[] b = new byte[16384];
            int n;
            while ((n = in.read(b)) > 0 && o.size() < 5000000) o.write(b, 0, n);
        } finally { in.close(); }
        return o.toString("UTF-8");
    }

    /** A lista pode ser montada so depois, por JavaScript: abre a pagina escondida e espera os videos aparecerem. */
    private static List<String> comNavegador(final Context c, final String pagina, final String id, final Tarefa t) {
        final Handler tela = new Handler(Looper.getMainLooper());
        final CountDownLatch fim = new CountDownLatch(1);
        final List<String> achados = java.util.Collections.synchronizedList(new ArrayList<String>());
        tela.post(new Runnable() {
            private int voltas;
            private WebView w;
            private void fechar() { if (w != null) w.destroy(); w = null; fim.countDown(); }
            @Override public void run() {
                try {
                    if (w == null) {
                        w = new WebView(c);
                        w.setWebViewClient(new android.webkit.WebViewClient());
                        w.getSettings().setJavaScriptEnabled(true);
                        w.getSettings().setDomStorageEnabled(true);
                        w.getSettings().setUserAgentString(NAVEGADOR);
                        w.layout(0, 0, 800, 1200);
                        w.loadUrl(pagina);
                    } else if (++voltas > 20 || t.cancelar) { fechar(); return; }
                    final Runnable eu = this;
                    w.evaluateJavascript("document.documentElement.outerHTML", new ValueCallback<String>() {
                        @Override public void onReceiveValue(String html) {
                            if (w == null) return;
                            if (html != null) achados.addAll(Comando.videosDoSom(html, id));
                            if (!achados.isEmpty()) fechar(); else tela.postDelayed(eu, 1000);
                        }
                    });
                } catch (RuntimeException semNavegador) { fechar(); }
            }
        });
        try { fim.await(30, TimeUnit.SECONDS); } catch (InterruptedException e) { }
        return new ArrayList<String>(achados);
    }
}
