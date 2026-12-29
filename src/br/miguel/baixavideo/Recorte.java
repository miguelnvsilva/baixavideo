package br.miguel.baixavideo;

import java.util.Arrays;

/** Contas para tirar o fundo de uma figurinha. Sem nada do Android, para dar para testar no computador. Cores em ARGB. */
final class Recorte {
    private static final int IGUAL = 34, LONGE = 110;

    private Recorte() {}

    /** Ja vem sem fundo? Vale quando boa parte da beirada e transparente. */
    static boolean semFundo(int[] p, int w, int h) {
        int claros = 0, total = 0;
        for (int i = 0; i < p.length; i++) if (beirada(i, w, h)) { total++; if (p[i] >>> 24 < 32) claros++; }
        return claros * 10 >= total * 2;
    }

    private static boolean beirada(int i, int w, int h) { int x = i % w, y = i / w; return x == 0 || y == 0 || x == w - 1 || y == h - 1; }

    private static int distancia(int a, int b) {
        return Math.max(Math.abs((a >> 16 & 255) - (b >> 16 & 255)), Math.max(Math.abs((a >> 8 & 255) - (b >> 8 & 255)), Math.abs((a & 255) - (b & 255))));
    }

    /** Fundo de uma cor so: apaga o que e dessa cor e encosta na beirada. Devolve false, sem mexer, se o fundo nao for liso. */
    static boolean tirarLiso(int[] p, int w, int h) {
        if (w < 8 || h < 8) return false;
        int[][] cor = new int[3][2 * (w + h)];
        int n = 0;
        for (int i = 0; i < p.length; i++) if (beirada(i, w, h)) {
            for (int c = 0; c < 3; c++) cor[c][n] = p[i] >> 16 - 8 * c & 255;
            n++;
        }
        int fundo = 0xFF;
        for (int c = 0; c < 3; c++) { Arrays.sort(cor[c], 0, n); fundo = fundo << 8 | cor[c][n / 2]; }
        int iguais = 0;
        for (int i = 0; i < p.length; i++) if (beirada(i, w, h) && distancia(p[i], fundo) <= IGUAL) iguais++;
        if (iguais * 100 < n * 72) return false;

        // distancia de cada ponto ate a figura: o fundo so passa por vaos largos, para nao vazar
        // por uma falha no contorno e apagar, por exemplo, uma cara branca num fundo branco
        int[] longe = new int[p.length];
        int vao = Math.max(2, Math.min(w, h) / 90), fim = 0;
        for (int i = 0; i < p.length; i++) {
            int x = i % w, v = distancia(p[i], fundo) <= IGUAL ? vao + 1 : 0;
            if (x > 0) v = Math.min(v, longe[i - 1] + 1);
            if (i >= w) { v = Math.min(v, longe[i - w] + 1); if (x > 0) v = Math.min(v, longe[i - w - 1] + 1); if (x < w - 1) v = Math.min(v, longe[i - w + 1] + 1); }
            longe[i] = v;
        }
        for (int i = p.length - 1; i >= 0; i--) {
            int x = i % w, v = longe[i];
            if (x < w - 1) v = Math.min(v, longe[i + 1] + 1);
            if (i < p.length - w) { v = Math.min(v, longe[i + w] + 1); if (x > 0) v = Math.min(v, longe[i + w - 1] + 1); if (x < w - 1) v = Math.min(v, longe[i + w + 1] + 1); }
            longe[i] = v;
        }
        boolean[] fora = new boolean[p.length];
        int[] fila = new int[p.length], sobra = new int[p.length]; // sobra: quanto ainda pode entrar num vao estreito
        for (int i = 0; i < p.length; i++) if (beirada(i, w, h) && longe[i] > vao) { fora[i] = true; sobra[i] = vao + 2; fila[fim++] = i; }
        for (int volta = 0; volta < 2; volta++) for (int k = 0; k < fim; k++) { // primeiro os vaos largos, depois os cantinhos
            int i = fila[k], x = i % w;
            int[] lados = {x > 0 ? i - 1 : -1, x < w - 1 ? i + 1 : -1, i - w, i + w};
            for (int j : lados) if (j >= 0 && j < p.length && !fora[j] && longe[j] > 0 && (volta == 0 ? longe[j] > vao : sobra[i] > 0)) {
                fora[j] = true;
                sobra[j] = volta == 0 ? vao + 2 : sobra[i] - 1;
                fila[fim++] = j;
            }
        }
        if (fim > p.length * 0.98 || fim < p.length * 0.03) return false;
        // o contorno mistura figura e fundo: vira meio transparente, sem a cor do fundo
        for (int k = 0; k < fim; k++) p[fila[k]] = 0;
        for (int i = 0; i < p.length; i++) if (!fora[i]) {
            int x = i % w, y = i / w;
            boolean perto = x > 0 && fora[i - 1] || x < w - 1 && fora[i + 1] || y > 0 && fora[i - w] || y < h - 1 && fora[i + w];
            int d = distancia(p[i], fundo);
            if (!perto || d >= LONGE) continue;
            int a = 255 * d / LONGE, r = 0;
            for (int s = 16; s >= 0; s -= 8) {
                int f = fundo >> s & 255, v = f + ((p[i] >> s & 255) - f) * 255 / Math.max(1, a);
                r |= Math.max(0, Math.min(255, v)) << s;
            }
            p[i] = a << 24 | r;
        }
        return true;
    }

    /** Aplica o que o modelo achou. Devolve false, sem mexer, se ele nao separou nada. */
    static boolean aplicar(int[] p, byte[] figura) {
        long soma = 0;
        for (byte b : figura) soma += b & 255;
        double parte = soma / 255.0 / p.length;
        if (parte < 0.03 || parte > 0.97) return false;
        for (int i = 0; i < p.length; i++) p[i] = (p[i] >>> 24) * (figura[i] & 255) / 255 << 24 | p[i] & 0xFFFFFF;
        return true;
    }
}
