package br.miguel.baixavideo;

import android.net.Uri;

final class Tarefa {
    static final int FILA = 0, PREPARANDO = 1, BAIXANDO = 2, FINALIZANDO = 3, PRONTO = 4, ERRO = 5, CANCELADO = 6;
    final int id;
    final String url, qualidade;
    /** Preenchido quando a tarefa e converter um video do celular em MP3. */
    final Uri origem;
    /** Id do arquivo no banco, quando a conversao saiu do historico; senao 0. */
    final long origemId;
    volatile int estado = FILA;
    volatile double pct = -1, vel;
    volatile boolean audio, cancelar;
    volatile String titulo, erro, detalhe, mime;
    volatile Uri uri;
    volatile Process processo;

    Tarefa(int id, String url, String qualidade) {
        this.id = id;
        this.url = url;
        this.qualidade = qualidade;
        origem = null;
        origemId = 0;
        titulo = url;
    }

    Tarefa(int id, Uri origem, String nome, long origemId) {
        this.id = id;
        this.origem = origem;
        this.origemId = origemId;
        url = null;
        qualidade = "mp3";
        titulo = nome;
    }

    boolean acabou() { return estado >= PRONTO; }

    void cancelar() {
        cancelar = true;
        Process p = processo;
        if (p != null) p.destroy();
    }

    String status() {
        switch (estado) {
            case FILA: return "Na fila";
            case PREPARANDO: return "Preparando…";
            case FINALIZANDO: return "Finalizando…";
            case PRONTO: return mime.startsWith("video/") ? "Salvo em Movies/BaixaVideo"
                    : mime.startsWith("audio/") ? "Salvo em Music/BaixaVideo" : "Salvo em Download/BaixaVideo";
            case ERRO: return "Deu erro aí, meça suas ações, parça.\n" + erro;
            case CANCELADO: return "Cancelado";
            default:
                String s = origem != null ? "Convertendo em MP3" : audio ? "Baixando áudio" : "Baixando";
                if (pct >= 0) s += " " + Math.round(pct) + "%";
                if (vel > 0) s += String.format(new java.util.Locale("pt", "BR"), " · %.1f MB/s", vel / 1048576);
                return s;
        }
    }
}
