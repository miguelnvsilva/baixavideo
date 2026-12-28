package br.miguel.baixavideo;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Monta os argumentos do yt-dlp e interpreta a saida. Java puro, sem Android, para poder testar no PC. */
final class Comando {
    static final String[] QUALIDADES = {"max", "1080", "720", "480", "mp3"};
    static final String[] NOMES = {"Máxima", "Até 1080p", "Até 720p", "Até 480p", "Só áudio (MP3)"};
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

    static String nomeMp3(String nome) {
        int p = nome.lastIndexOf('.');
        String n = (p > 0 ? nome.substring(0, p) : nome).replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "_").trim();
        if (n.length() > 60) n = n.substring(0, 60).trim();
        return (n.isEmpty() || n.startsWith(".") ? "audio" + n : n) + ".mp3";
    }

    static String explicarMp3(String erro) {
        String t = erro.toLowerCase();
        if (t.contains("matches no streams")) return "Esse vídeo não tem áudio.";
        if (tem(t, "no space left", "enospc")) return "O celular está sem espaço.";
        if (tem(t, "invalid data", "moov atom")) return "Esse arquivo está corrompido ou não é um vídeo.";
        if (tem(t, "permission", "filenotfound", "no such file", "no item", "não abre"))
            return "Não consegui abrir o vídeo. Ele pode ter sido apagado ou movido.";
        return "Não consegui converter esse vídeo.";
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

    static String explicar(String erro) {
        String t = erro.toLowerCase();
        if (t.contains("unsupported url")) return "Não achei vídeo nesse link. Veja se é o link do vídeo, e não do perfil.";
        if (t.contains("drm")) return "Esse vídeo tem proteção DRM e não dá pra baixar.";
        if (t.contains("no space left")) return "O celular está sem espaço.";
        if (tem(t, "resolve host", "no address associated", "name resolution", "timed out", "connection", "unreachable"))
            return "Falha de conexão. Veja a internet e tente de novo.";
        if (tem(t, "log in", "login", "sign in", "cookies", "private", "authentication"))
            return "O site pediu login. Este app só baixa vídeo público.";
        if (tem(t, "no video")) return "Essa publicação não tem vídeo.";
        if (t.contains("404")) return "Não existe nada nesse link. Veja se ele foi copiado inteiro.";
        if (tem(t, "unavailable", "not available", "removed")) return "Vídeo apagado ou bloqueado na sua região.";
        return "Não deu certo. Toque em Atualizar motor e tente de novo.";
    }

    private static boolean tem(String t, String... ps) {
        for (String p : ps) if (t.contains(p)) return true;
        return false;
    }
}
