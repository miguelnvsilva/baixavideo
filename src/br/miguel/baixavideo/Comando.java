package br.miguel.baixavideo;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Monta os argumentos do yt-dlp e interpreta a saida. Java puro, sem Android, para poder testar no PC. */
final class Comando {
    static final String[] QUALIDADES = {"max", "1080", "720", "480", "mp3"};
    static final String[] NOMES = {"Máxima", "Até 1080p", "Até 720p", "Até 480p"}; // so de video; o mp3 tem botao proprio
    private static final String MARCA = "@@BV|";
    private static final Pattern LINK = Pattern.compile("https?://\\S+");

    private Comando() {}

    static String acharLink(String texto) {
        if (texto == null) return null;
        Matcher m = LINK.matcher(texto);
        if (!m.find()) return null;
        // link colado duas vezes seguidas, sem espaco: fica so com o primeiro
        return m.group().split("(?<=\\w)(?=https?://)")[0];
    }

    /** Todos os links do texto, sem repetir o mesmo video. */
    static List<String> acharLinks(String texto) {
        List<String> r = new ArrayList<String>(), chaves = new ArrayList<String>();
        if (texto == null) return r;
        for (String p : texto.replaceAll("(?=https?://)", " ").split("\\s+")) {
            String l = p.startsWith("http") ? acharLink(p.replaceFirst("[,;]+$", "")) : null;
            if (l == null || chaves.contains(chave(l))) continue;
            chaves.add(chave(l));
            r.add(l);
        }
        return r;
    }

    /** O mesmo video costuma vir com enderecos um pouco diferentes: tira o que nao muda o video. */
    static String chave(String link) {
        String s = link.replaceFirst("#.*$", "").replaceFirst("(?i)^https?://(www\\.|m\\.|mobile\\.)?", "");
        int q = s.indexOf('?');
        String caminho = (q < 0 ? s : s.substring(0, q)).replaceFirst("/+$", ""), resto = "";
        int b = caminho.indexOf('/');
        String site = (b < 0 ? caminho : caminho.substring(0, b)).toLowerCase(java.util.Locale.US);
        caminho = site.replaceFirst("^twitter\\.com$", "x.com") + (b < 0 ? "" : caminho.substring(b));
        List<String> ps = new ArrayList<String>();
        if (q >= 0) for (String p : s.substring(q + 1).split("&"))
            if (!p.isEmpty() && !p.matches("(?i)(utm_[^=]*|si|igsh|igshid|fbclid|feature|pp|s|t|_t|_r|is_from_webapp|sender_device|web_id|ref|ref_src|ref_url|mibextid|rdid|share_url)(=.*)?")) ps.add(p);
        java.util.Collections.sort(ps);
        for (String p : ps) resto += (resto.isEmpty() ? "?" : "&") + p;
        if (caminho.startsWith("youtu.be/")) return "youtube.com/watch?v=" + caminho.substring(9);
        if (caminho.startsWith("youtube.com/shorts/")) return "youtube.com/watch?v=" + caminho.substring(19);
        if (caminho.equals("youtube.com/watch")) for (String p : ps) if (p.startsWith("v=")) return "youtube.com/watch?" + p;
        return caminho + resto;
    }

    static List<String> args(String url, String qualidade, String pasta, String cache, String ffmpeg, String qjs) {
        List<String> a = new ArrayList<String>(Arrays.asList(
                "--ignore-config", "--no-playlist", "--playlist-items", "1", "--no-warnings", "--no-mtime",
                "--color", "never", "--newline", "--windows-filenames", "--socket-timeout", "30",
                "--progress-template", "download:" + MARCA + "%(progress.downloaded_bytes)s|%(progress.total_bytes)s|"
                        + "%(progress.total_bytes_estimate)s|%(progress.speed)s|%(info.vcodec)s",
                "--cache-dir", cache,
                "--ffmpeg-location", ffmpeg,
                "--js-runtimes", "quickjs:" + qjs,
                "-P", pasta, "-o", "%(title).80B.%(ext)s"));
        if ("mp3".equals(qualidade)) {
            a.addAll(Arrays.asList("-f", "ba/b", "-x", "--audio-format", "mp3", "--audio-quality", "192K"));
        } else {
            String res = "max".equals(qualidade) ? "res" : "res:" + qualidade;
            a.addAll(Arrays.asList("-f", "bv*+ba/b", "-S", res + ",vcodec:h264,acodec:aac",
                    "--merge-output-format", "mp4/mkv"));
        }
        a.add("--");
        a.add(url);
        return a;
    }

    static List<String> argsMp3(String entrada, String saida) {
        return Arrays.asList("-hide_banner", "-nostdin", "-nostats", "-y", "-progress", "pipe:1", "-i", entrada,
                "-map", "0:a:0", "-vn", "-c:a", "libmp3lame", "-b:a", "192k", saida);
    }

    static final String[] NIVEIS = {"leve", "media", "forte"};
    private static final int[][] LADO_CRF = {{1080, 26}, {720, 28}, {480, 30}};

    /** Recodifica, porque copiar sem recodificar so corta em alguns pontos do video e o trecho sairia errado. */
    static List<String> argsCortar(String entrada, String saida, double ini, double fim, boolean audio) {
        List<String> a = comeco(ponto(ini), entrada);
        a.addAll(Arrays.asList("-t", ponto(fim - ini)));
        if (audio) a.addAll(Arrays.asList("-map", "0:a:0", "-vn", "-c:a", "libmp3lame", "-b:a", "192k"));
        else video(a, "scale=trunc(iw/2)*2:trunc(ih/2)*2", 20, "160k");
        a.add(saida);
        return a;
    }

    static List<String> argsComprimir(String entrada, String saida, String nivel) {
        int[] n = LADO_CRF[Arrays.asList(NIVEIS).indexOf(nivel)];
        List<String> a = comeco(null, entrada);
        // limita o lado menor, para servir em video deitado e em pe
        String lado = "trunc(min(" + n[0] + "\\,%s)/2)*2";
        video(a, "scale=w='if(gt(iw\\,ih)\\,-2\\," + String.format(lado, "iw") + ")':h='if(gt(iw\\,ih)\\," + String.format(lado, "ih") + "\\,-2)'",
                n[1], "forte".equals(nivel) ? "96k" : "128k");
        a.add(saida);
        return a;
    }

    /** Grava titulo, artista e album sem recodificar. Valor vazio apaga o dado. */
    static List<String> argsDados(String entrada, String saida, String titulo, String artista, String album) {
        List<String> a = comeco(null, entrada);
        a.addAll(Arrays.asList("-map", "0:v?", "-map", "0:a?", "-map", "0:s?", "-c", "copy", "-map_metadata", "0",
                "-metadata", "title=" + titulo, "-metadata", "artist=" + artista, "-metadata", "album=" + album));
        if (saida.endsWith(".mp3")) a.addAll(Arrays.asList("-id3v2_version", "3"));
        if (saida.endsWith(".mp4") || saida.endsWith(".m4a")) a.addAll(Arrays.asList("-movflags", "+faststart"));
        a.add(saida);
        return a;
    }

    /** Tira o que nao pode num nome de arquivo. Devolve vazio se nao sobrar nada. */
    static String nomeLimpo(String s) {
        s = s.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "_").trim().replaceFirst("^\\.+", "");
        return s.length() > 80 ? s.substring(0, s.offsetByCodePoints(0, s.codePointCount(0, 80))).trim() : s;
    }

    private static List<String> comeco(String ini, String entrada) {
        List<String> a = new ArrayList<String>(Arrays.asList("-hide_banner", "-nostdin", "-nostats", "-y", "-progress", "pipe:1"));
        if (ini != null) a.addAll(Arrays.asList("-ss", ini));
        a.addAll(Arrays.asList("-i", entrada));
        return a;
    }

    private static void video(List<String> a, String filtro, int crf, String audio) {
        a.addAll(Arrays.asList("-map", "0:v:0", "-map", "0:a:0?", "-sn", "-dn", "-vf", filtro, "-c:v", "libx264", "-preset", "veryfast",
                "-crf", String.valueOf(crf), "-pix_fmt", "yuv420p", "-c:a", "aac", "-b:a", audio, "-movflags", "+faststart"));
    }

    private static String ponto(double s) { return String.format(java.util.Locale.US, "%.3f", s); }

    /** Segundos como "1:02,5" ou "1:00:02,5". */
    static String tempo(double seg) {
        long d = Math.round(seg * 10), h = d / 36000, m = d / 600 % 60, s = d / 10 % 60;
        return (h > 0 ? String.format("%d:%02d", h, m) : String.valueOf(m)) + String.format(":%02d,%d", s, d % 10);
    }

    static String mb(double v) { return String.format(new java.util.Locale("pt", "BR"), "%.1f MB", v); }

    /** Uma linha de CSV do jeito que o Excel e o Power BI em portugues leem. */
    static String csv(String[] campos) {
        StringBuilder r = new StringBuilder();
        for (int i = 0; i < campos.length; i++) {
            String c = campos[i] == null ? "" : campos[i];
            if (c.matches("(?s)[=+@\\-].*")) c = "'" + c; // para um titulo nao virar formula
            if (i > 0) r.append(';');
            r.append(c.matches("(?s).*[;\"\r\n].*") ? '"' + c.replace("\"", "\"\"") + '"' : c);
        }
        return r.append("\r\n").toString();
    }

    /** Duracao em segundos, de uma linha como "  Duration: 00:01:02.50, start", ou -1. */
    static double duracao(String linha) {
        Matcher m = Pattern.compile("^\\s*Duration: (\\d+):(\\d+):([\\d.]+)").matcher(linha);
        return m.find() ? num(m.group(1)) * 3600 + num(m.group(2)) * 60 + num(m.group(3)) : -1;
    }

    /** Segundos ja convertidos, ou -1. */
    static double convertido(String linha) {
        return linha.startsWith("out_time_us=") ? num(linha.substring(12)) / 1e6 : -1;
    }

    /** Nome do site a partir do link. */
    static String site(String link) {
        Matcher m = Pattern.compile("^https?://(?:[^/@]*@)?([^/:?#]+)", Pattern.CASE_INSENSITIVE).matcher(link);
        String h = m.find() ? m.group(1).toLowerCase() : "outro";
        String[][] conhecidos = {{"TikTok", "tiktok.com"}, {"YouTube", "youtube.com", "youtu.be"}, {"X", "x.com", "twitter.com", "t.co"},
                {"Facebook", "facebook.com", "fb.watch", "fb.com"}, {"Instagram", "instagram.com"}, {"Kwai", "kwai.com", "kw.ai", "kwai-video.com"},
                {"Reddit", "reddit.com", "redd.it"}, {"Pinterest", "pinterest.com", "pin.it"}, {"Vimeo", "vimeo.com"},
                {"Twitch", "twitch.tv"}, {"Dailymotion", "dailymotion.com", "dai.ly"}};
        for (String[] s : conhecidos)
            for (int i = 1; i < s.length; i++) if (h.equals(s[i]) || h.endsWith("." + s[i])) return s[0];
        return h.startsWith("www.") ? h.substring(4) : h;
    }

    /** Separa um arquivo .sql em comandos (sem ponto e virgula dentro de textos). */
    static List<String> comandos(String sql) {
        List<String> r = new ArrayList<String>();
        for (String s : sql.replaceAll("(?m)^--.*$", "").split(";")) if (!s.trim().isEmpty()) r.add(s.trim());
        return r;
    }

    /** Le blocos "-- titulo: X" seguidos de uma consulta. Devolve {titulo, sql}. */
    static List<String[]> consultas(String sql) {
        List<String[]> r = new ArrayList<String[]>();
        for (String b : sql.split("(?m)^-- titulo: ")) {
            int p = b.indexOf('\n');
            if (p > 0 && b.contains("SELECT")) r.add(new String[] {b.substring(0, p).trim(), b.substring(p).trim().replaceAll(";$", "")});
        }
        return r;
    }

    /** 147 vira "2 min 27 s". */
    static String demora(double seg) {
        long s = Math.max(1, Math.round(seg));
        return s < 60 ? s + " s" : s / 60 + " min" + (s % 60 == 0 ? "" : " " + s % 60 + " s");
    }

    static String explicarImagem(String erro) {
        String t = erro.toLowerCase();
        if (t.contains("no space left")) return "Não há espaço suficiente no celular.";
        if (tem(t, "resolve", "no address associated", "name resolution", "timed out", "connectionerror", "unreachable", "connection aborted"))
            return "Falha de conexão. Verifique sua internet e tente de novo.";
        if (tem(t, "blocked", "429", "captcha")) return "O site não deixou o app acessar esta página. Se o app dele tiver a opção de salvar a imagem, use por lá.";
        if (tem(t, "login", "log in", "cookies", "authentication", "authorization", "private", "401", "403")) return "Este site pede uma conta para mostrar a imagem. O app baixa apenas o que é público.";
        if (t.contains("404")) return "Link não encontrado. Confira se ele foi copiado por completo.";
        return "Nenhuma imagem encontrada neste link. Tente o link da própria publicação.";
    }

    /** Texto que a pessoa manda para quem cuida do app. Valor null fica de fora. */
    static String diagnostico(String app, String android, String celular, String acao, String formato, String motor, String link, String erro) {
        StringBuilder r = new StringBuilder("Diagnóstico do BaixaVideo");
        String[][] ls = {{"App", app}, {"Android", android}, {"Celular", celular}, {"Ação", acao}, {"Site", link == null ? null : site(link)},
                {"Formato", formato}, {"Motor", motor}, {"Link", link}, {"Erro", erro == null ? null : erro.length() > 1500 ? erro.substring(0, 1500) + "…" : erro}};
        for (String[] l : ls) if (l[1] != null) r.append('\n').append(l[0]).append(": ").append(l[1].trim());
        return r.toString();
    }

    /** Minusculas e sem acento, para a busca achar "epico" e "Épico". */
    static String simples(String s) {
        return java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(java.util.Locale.US).trim();
    }

    static String sha256(String s) {
        try {
            StringBuilder r = new StringBuilder();
            for (byte b : java.security.MessageDigest.getInstance("SHA-256").digest(s.getBytes("UTF-8"))) r.append(String.format("%02x", b));
            return r.toString();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    static List<String> tags(String texto) {
        List<String> r = new ArrayList<String>();
        for (String t : texto.split(",")) {
            t = t.trim().toLowerCase();
            if (!t.isEmpty() && !r.contains(t)) r.add(t);
        }
        return r;
    }

    /** Quanto um arquivo do celular parece ser o item do historico: 3 nome e tamanho, 2 so tamanho, 1 so nome, 0 nao e. */
    static int pontos(String arquivo, long bytes, String nome, double mb) {
        // o Android pode por " (1)" no fim e trocar simbolos por _, entao compara so letras e numeros
        String a = arquivo == null ? "" : arquivo.replaceFirst("\\.[^.]*$", "").replaceFirst(" \\(\\d+\\)$", "");
        String x = a.replaceAll("[^\\p{L}\\p{N}]", ""), y = nome.replaceFirst(" \\(\\d+\\)$", "").replaceAll("[^\\p{L}\\p{N}]", "");
        boolean mesmoNome = !y.isEmpty() && x.equals(y);
        boolean mesmoTamanho = bytes > 0 && Math.abs(bytes / 1048576.0 - mb) < 0.006;
        return mesmoNome && mesmoTamanho ? 3 : mesmoTamanho ? 2 : mesmoNome ? 1 : 0;
    }

    /** Compara versoes como "v1.10" e "1.9". */
    static boolean maisNova(String nova, String atual) {
        String[] a = nova.replaceAll("[^0-9.]", "").split("\\."), b = atual.replaceAll("[^0-9.]", "").split("\\.");
        for (int i = 0; i < Math.max(a.length, b.length); i++) {
            double x = i < a.length ? num(a[i]) : 0, y = i < b.length ? num(b[i]) : 0;
            if (x != y) return x > y;
        }
        return false;
    }

    static String nomeMp3(String nome) { return nomeSaida(nome, "", ".mp3"); }

    static String nomeSaida(String nome, String sufixo, String ext) {
        int p = nome.lastIndexOf('.');
        String n = (p > 0 ? nome.substring(0, p) : nome).replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "_").trim();
        if (n.length() > 60) n = n.substring(0, 60).trim();
        return (n.isEmpty() || n.startsWith(".") ? "arquivo" + n : n) + sufixo + ext;
    }

    /** Quanto da para aumentar uma imagem deste tamanho sem estourar a memoria: 4, 2 ou 0. */
    static int vezes(int largura, int altura) {
        long p = (long) largura * altura;
        return p <= 1050000 ? 4 : p <= 4200000 ? 2 : 0;
    }

    static String explicarArquivo(String erro, boolean mp3) {
        String t = erro.toLowerCase();
        if (t.contains("matches no streams")) return mp3 ? "Este vídeo não tem áudio." : "Nenhuma imagem ou som foi encontrado neste arquivo.";
        if (t.contains("imagem grande")) return "Esta imagem já é grande. A função é para imagens de até 4 megapixels.";
        if (tem(t, "failed to allocate", "outofmemory", "bad_alloc", "código 137", "código 9:")) return "O celular ficou sem memória. Feche outros apps e tente de novo.";
        if (t.contains("nao diminuiu")) return "Este vídeo já está bem comprimido e não ficaria menor. Nada foi alterado.";
        if (tem(t, "no space left", "enospc")) return "Não há espaço suficiente no celular.";
        if (tem(t, "invalid data", "moov atom")) return "O arquivo está corrompido ou não é compatível.";
        if (tem(t, "permission", "filenotfound", "no such file", "no item", "não abre"))
            return "Não foi possível abrir o arquivo. Ele pode ter sido apagado ou movido.";
        return "Não foi possível processar este arquivo.";
    }

    /** Devolve {porcentagem ou -1, bytes por segundo ou 0, 1 se for faixa de audio}, ou null se nao for progresso. */
    static double[] progresso(String linha) {
        int i = linha.indexOf(MARCA);
        if (i < 0) return null;
        String[] p = linha.substring(i + MARCA.length()).split("\\|");
        if (p.length < 5) return null;
        double feito = num(p[0]), total = num(p[1]);
        if (total <= 0) total = num(p[2]);
        double pct = total > 0 ? Math.min(100, 100 * feito / total) : -1;
        return new double[] {pct, num(p[3]), "none".equals(p[4].trim()) ? 1 : 0};
    }

    private static double num(String s) {
        try {
            return Double.parseDouble(s.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static final Pattern SOM = Pattern.compile("(?i)^https?://(?:www\\.|m\\.)?tiktok\\.com/(?:embed/)?music/(?:[^/?#]*-)?(\\d{10,})/?(?:[?#].*)?$");
    private static final Pattern VIDEO_TIKTOK = Pattern.compile("video/(\\d{15,20})"), ID_TIKTOK = Pattern.compile("\"id\":\"(\\d{18,20})\"");

    /** Link de som do TikTok, ou link curto, que pode levar a um. */
    static boolean podeSerSom(String link) {
        return idDoSom(link) != null || link.matches("(?i)^https?://(?:(?:vm|vt)\\.tiktok\\.com|(?:www\\.|m\\.)?tiktok\\.com/t)/.*");
    }

    static String idDoSom(String link) {
        Matcher m = SOM.matcher(link);
        return m.matches() ? m.group(1) : null;
    }

    /** Ate tres videos que usam o som. O original vem primeiro: som e video nascem juntos, e a data faz parte do id. */
    static List<String> videosDoSom(String html, String som) {
        html = html.replace("\\\"", "\"").replaceAll("(?i)\\\\u002f", "/").replace("\\/", "/");
        java.util.LinkedHashSet<String> ids = new java.util.LinkedHashSet<String>();
        for (Pattern p : new Pattern[] {VIDEO_TIKTOK, ID_TIKTOK}) {
            if (!ids.isEmpty()) break;
            Matcher m = p.matcher(html);
            while (m.find()) if (!m.group(1).equals(som)) ids.add(m.group(1));
        }
        java.math.BigInteger s = new java.math.BigInteger(som), perto = java.math.BigInteger.valueOf(86400L << 32); // um dia
        String original = null;
        for (String i : ids) {
            java.math.BigInteger d = new java.math.BigInteger(i).subtract(s).abs();
            if (d.compareTo(perto) < 0) { perto = d; original = i; }
        }
        List<String> r = new ArrayList<String>();
        if (original != null) r.add(original);
        for (String i : ids) if (r.size() < 3 && !i.equals(original)) r.add(i);
        for (int i = 0; i < r.size(); i++) r.set(i, "https://www.tiktok.com/@_/video/" + r.get(i));
        return r;
    }

    static String explicar(String erro) {
        String t = erro.toLowerCase();
        if (t.contains("unsupported url")) return "Nenhum vídeo encontrado neste link. Se for uma foto, escolha Imagem.";
        if (t.contains("drm")) return "Este vídeo é protegido (DRM) e não pode ser baixado.";
        if (t.contains("no space left")) return "Não há espaço suficiente no celular.";
        if (tem(t, "resolve host", "no address associated", "name resolution", "timed out", "connection", "unreachable"))
            return "Falha de conexão. Verifique sua internet e tente de novo.";
        if (t.contains("som do tiktok")) return "Este link é de um som, e não foi possível abrir o áudio. Abra um vídeo que use o som e copie o link do vídeo.";
        if (tem(t, "log in", "login", "sign in", "cookies", "private", "authentication"))
            return "Este vídeo exige login. O app baixa apenas vídeos públicos.";
        if (tem(t, "no video")) return "Esta publicação não tem vídeo. Se for uma foto, escolha Imagem.";
        if (t.contains("404")) return "Link não encontrado. Confira se ele foi copiado por completo.";
        if (tem(t, "unavailable", "not available", "removed")) return "O vídeo foi removido ou não está disponível na sua região.";
        return "Não foi possível baixar. Vá em Configurações, Atualizar motor, e tente de novo.";
    }

    private static boolean tem(String t, String... ps) {
        for (String p : ps) if (t.contains(p)) return true;
        return false;
    }
}
