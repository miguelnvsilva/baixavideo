package br.miguel.baixavideo;

import android.net.Uri;

final class Tarefa {
    static final int FILA = 0, PREPARANDO = 1, BAIXANDO = 2, FINALIZANDO = 3, PRONTO = 4, ERRO = 5, CANCELADO = 6;
    static final int BAIXAR = 0, MP3 = 1, CORTAR = 2, COMPRIMIR = 3, MELHORAR = 4;
    final int id, tipo;
    /** Trecho do corte, em segundos. */
    final double ini, fim;
    final String url;
    /** Um link de som vira sempre "mp3", mesmo com Video escolhido. */
    volatile String qualidade;
    /** Preenchido quando a tarefa usa um arquivo do celular. */
    final Uri origem;
    /** Id do arquivo no banco, quando o pedido saiu do historico; senao 0. */
    final long origemId;
    volatile int estado = FILA;
    /** Segundos que faltam e que levou, so ao melhorar imagem. */
    volatile double falta = -1, levou;
    volatile double pct = -1, vel, mbAntes, mbDepois;
    volatile boolean audio, cancelar;
    volatile String titulo, erro, detalhe, mime, motor;
    volatile Uri uri;
    /** Pedaco da imagem, para mostrar a diferenca. */
    volatile android.graphics.Bitmap antes, depois;
    volatile Process processo;

    Tarefa(int id, String url, String qualidade) {
        this.id = id;
        this.url = url;
        this.qualidade = qualidade;
        tipo = BAIXAR;
        ini = fim = 0;
        origem = null;
        origemId = 0;
        titulo = url;
    }

    Tarefa(int id, int tipo, Uri origem, String nome, long origemId, String qualidade, double ini, double fim) {
        this.id = id;
        this.tipo = tipo;
        this.qualidade = qualidade;
        this.ini = ini;
        this.fim = fim;
        this.origem = origem;
        this.origemId = origemId;
        url = null;
        titulo = nome;
    }

    String fazendo() { return new String[] {"Baixando vídeo", "Convertendo em MP3", "Cortando", "Comprimindo", "Melhorando imagem"}[tipo]; }
    String pronto() { return new String[] {"Download pronto", "MP3 pronto", "Corte pronto", "Vídeo comprimido", "Imagem melhorada"}[tipo]; }
    String falhou() { return new String[] {"Não foi possível baixar", "Não foi possível converter", "Não foi possível cortar", "Não foi possível comprimir", "Não foi possível melhorar"}[tipo]; }

    private String economia() {
        if (tipo != COMPRIMIR) return "";
        return "Ficou " + Comando.mb(mbAntes - mbDepois) + " menor (" + Math.round(100 * (1 - mbDepois / mbAntes)) + "%). O original continua no celular.\n";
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
            case PRONTO: return economia() + (mime.startsWith("video/") ? "Salvo em Movies/BaixaVideo"
                    : mime.startsWith("image/") ? "Salvo em Pictures/BaixaVideo" + (levou > 0 ? " · levou " + Comando.demora(levou) : "") : mime.startsWith("audio/") ? "Salvo em Music/BaixaVideo" : "Salvo em Download/BaixaVideo");
            case ERRO: return erro;
            case CANCELADO: return "Cancelado";
            default:
                String s = tipo != BAIXAR ? fazendo() : audio ? "Baixando áudio" : "Baixando";
                if (pct >= 0) s += " " + Math.round(pct) + "%";
                if (vel > 0) s += String.format(new java.util.Locale("pt", "BR"), " · %.1f MB/s", vel / 1048576);
                if (falta >= 0) s += " · faltam cerca de " + Comando.demora(Math.max(5, Math.ceil(falta / 5) * 5));
                return s;
        }
    }
}
