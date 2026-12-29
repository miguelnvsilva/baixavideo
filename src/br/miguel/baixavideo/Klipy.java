package br.miguel.baixavideo;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/** Busca figurinhas e memes no KLIPY. Nada fica guardado no celular: as regras deles nao deixam. */
final class Klipy {
    static final String FIGURINHAS = "stickers", MEMES = "static-memes";
    private static final String BASE = "https://api.klipy.com/api/v1/";
    private static final int MAIOR = 12 << 20;

    static final class Item { String slug, titulo, miniatura, imagem; }

    static final class Pagina {
        final List<Item> itens = new ArrayList<Item>();
        boolean temMais;
    }

    private Klipy() {}

    private static String enc(String s) throws IOException { return URLEncoder.encode(s, "UTF-8").replace("+", "%20"); }

    /** busca vazia: o que esta em alta. */
    static String endereco(String chave, String tipo, String busca, int pagina) throws IOException {
        return BASE + enc(chave) + "/" + tipo + (busca.isEmpty() ? "/trending?" : "/search?q=" + enc(busca) + "&")
                + "page=" + pagina + "&per_page=24&content_filter=high";
    }

    static Pagina buscar(String chave, String tipo, String busca, int pagina) throws Exception {
        return ler(new String(baixar(endereco(chave, tipo, busca, pagina)), "UTF-8"));
    }

    static Pagina ler(String json) throws Exception {
        JSONObject r = new JSONObject(json);
        JSONObject d = r.optJSONObject("data");
        if (!r.optBoolean("result", true) || d == null) throw new IOException("O KLIPY não aceitou o pedido");
        Pagina p = new Pagina();
        p.temMais = d.optBoolean("has_next");
        JSONArray a = d.optJSONArray("data");
        for (int i = 0; a != null && i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i), f = o == null ? null : o.optJSONObject("file");
            if (f == null) continue; // propaganda nao tem arquivo
            Item t = new Item();
            t.slug = o.optString("slug");
            t.titulo = o.optString("title");
            for (String s : new String[] {"sm", "xs", "md", "hd"}) if (t.miniatura == null) t.miniatura = link(f, s);
            t.imagem = link(f, "md", "hd", "sm", "xs");
            if (t.miniatura != null && t.imagem != null) p.itens.add(t);
        }
        return p;
    }

    /** PNG e WebP guardam a transparencia inteira; o GIF deixa a borda serrilhada. */
    private static String link(JSONObject f, String... tamanhos) {
        for (String formato : new String[] {"png", "webp", "gif"}) for (String t : tamanhos) {
            JSONObject m = f.optJSONObject(t), x = m == null ? null : m.optJSONObject(formato);
            if (x != null && x.optString("url").startsWith("https://")) return x.optString("url");
        }
        return null;
    }

    static byte[] baixar(String url) throws IOException {
        HttpURLConnection c = abrir(url);
        try {
            int r = c.getResponseCode();
            if (r == 429) throw new IOException("Muitas buscas nesta hora. Tente de novo mais tarde.");
            if (r == 401 || r == 403) throw new IOException("O KLIPY não aceitou a chave.");
            if (r == 404 && url.startsWith(BASE) && chaveErrada(c.getErrorStream())) throw new IOException("O KLIPY não aceitou a chave.");
            if (r != 200) throw new IOException("O KLIPY respondeu " + r + ".");
            InputStream in = c.getInputStream();
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] b = new byte[16384];
            for (int n; (n = in.read(b)) > 0; ) {
                o.write(b, 0, n);
                if (o.size() > MAIOR) throw new IOException("Imagem grande demais.");
            }
            return o.toByteArray();
        } finally { c.disconnect(); }
    }

    /** Com a chave errada o KLIPY responde 404 e explica no texto. */
    private static boolean chaveErrada(InputStream in) throws IOException {
        if (in == null) return false;
        byte[] b = new byte[2048];
        int n = 0;
        try { for (int m; n < b.length && (m = in.read(b, n, b.length - n)) > 0; ) n += m; } finally { in.close(); }
        return new String(b, 0, n, "UTF-8").toLowerCase(java.util.Locale.US).contains("api key");
    }

    /** Tira espacos e quebras de linha. Se colaram o endereco inteiro, fica so com a chave. */
    static String limparChave(String s) {
        s = s.replaceAll("\\s", "");
        int i = s.indexOf("/api/v1/");
        return i < 0 ? s : s.substring(i + 8).replaceAll("[/?].*", "");
    }

    /** O KLIPY pede para saber qual figurinha foi usada. */
    static void usou(String chave, String tipo, String slug, String busca) throws Exception {
        HttpURLConnection c = abrir(BASE + enc(chave) + "/" + tipo + "/share/" + enc(slug));
        try {
            c.setRequestMethod("POST");
            c.setDoOutput(true);
            c.setRequestProperty("Content-Type", "application/json");
            OutputStream o = c.getOutputStream();
            o.write(new JSONObject().put("q", busca).toString().getBytes("UTF-8"));
            o.close();
            c.getResponseCode();
        } finally { c.disconnect(); }
    }

    private static HttpURLConnection abrir(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(20000);
        c.setUseCaches(false);
        c.setRequestProperty("User-Agent", "BaixaVideo");
        return c;
    }
}
