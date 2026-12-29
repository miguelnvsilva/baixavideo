// Melhora uma imagem com o modelo realesr-general-x4v3, em pedacos, para caber na memoria do celular.
// uso: ampliador <param> <bin> <entrada RGBA> <largura> <altura> <2 ou 4> <saida RGBA>
// Os pixels vem do Bitmap do Android, com a cor ja multiplicada pela transparencia.
#include <algorithm>
#include <cstdio>
#include <cstdlib>
#include <vector>
#include "cpu.h"
#include "net.h"

typedef unsigned char byte;

static int falha(const char* m) { printf("erro: %s\n", m); return 1; }

int main(int n, char** a) {
    if (n != 8) return falha("argumentos");
    const int w = atoi(a[4]), h = atoi(a[5]), s = atoi(a[6]);
    if (w < 1 || h < 1 || (s != 2 && s != 4) || (long long) w * h * s * s > 17000000) return falha("tamanho");
    std::vector<byte> de((size_t) w * h * 4), para((size_t) w * h * 4 * s * s);
    FILE* f = fopen(a[3], "rb");
    if (!f || fread(de.data(), 1, de.size(), f) != de.size()) return falha("leitura");
    fclose(f);

    ncnn::set_cpu_powersave(2);
    ncnn::Net rede;
    rede.opt.num_threads = std::max(2, std::min(4, ncnn::get_physical_big_cpu_count()));
    rede.opt.lightmode = true;
    if (rede.load_param(a[1]) || rede.load_model(a[2])) return falha("modelo");

    const int lado = 160, borda = 16, colunas = (w + lado - 1) / lado, linhas = (h + lado - 1) / lado;
    int feitos = 0;
    for (int y = 0; y < h; y += lado) for (int x = 0; x < w; x += lado) {
        const int lw = std::min(lado, w - x), lh = std::min(lado, h - y);
        ncnn::Mat in(lw + 2 * borda, lh + 2 * borda, 3);
        for (int c = 0; c < 3; c++) {
            float* p = in.channel(c);
            for (int j = 0; j < lh + 2 * borda; j++) for (int i = 0; i < lw + 2 * borda; i++) {
                const int px = std::min(w - 1, std::max(0, x + i - borda)), py = std::min(h - 1, std::max(0, y + j - borda));
                *p++ = de[((size_t) py * w + px) * 4 + c] / 255.f;
            }
        }
        ncnn::Extractor e = rede.create_extractor();
        ncnn::Mat out;
        if (e.input("data", in) || e.extract("output", out) || out.w != in.w * 4 || out.h != in.h * 4) return falha("conta");
        const int m = 4 / s; // em 2x, cada ponto e a media de 4
        for (int c = 0; c < 3; c++) {
            const ncnn::Mat canal = out.channel(c);
            for (int j = 0; j < lh * s; j++) {
                byte* d = &para[((size_t) (y * s + j) * w * s + x * s) * 4 + c];
                for (int i = 0; i < lw * s; i++, d += 4) {
                    float v = 0;
                    for (int k = 0; k < m; k++) { const float* q = canal.row(borda * 4 + j * m + k) + borda * 4 + i * m; for (int l = 0; l < m; l++) v += q[l]; }
                    *d = (byte) (std::min(1.f, std::max(0.f, v / (m * m))) * 255.f + .5f);
                }
            }
        }
        printf("P %d\n", 100 * ++feitos / (colunas * linhas));
        fflush(stdout);
    }

    // transparencia: aumenta suave, e a cor nunca passa dela
    for (int y = 0; y < h * s; y++) {
        const float fy = std::min(h - 1.f, std::max(0.f, (y + .5f) / s - .5f));
        const int y0 = (int) fy, y1 = std::min(h - 1, y0 + 1);
        for (int x = 0; x < w * s; x++) {
            const float fx = std::min(w - 1.f, std::max(0.f, (x + .5f) / s - .5f));
            const int x0 = (int) fx, x1 = std::min(w - 1, x0 + 1);
            const float tx = fx - x0, ty = fy - y0;
            const float t = (de[((size_t) y0 * w + x0) * 4 + 3] * (1 - tx) + de[((size_t) y0 * w + x1) * 4 + 3] * tx) * (1 - ty)
                          + (de[((size_t) y1 * w + x0) * 4 + 3] * (1 - tx) + de[((size_t) y1 * w + x1) * 4 + 3] * tx) * ty;
            byte* d = &para[((size_t) y * w * s + x) * 4];
            d[3] = (byte) (t + .5f);
            for (int c = 0; c < 3; c++) d[c] = std::min(d[c], d[3]);
        }
    }
    f = fopen(a[7], "wb");
    if (!f || fwrite(para.data(), 1, para.size(), f) != para.size() || fclose(f)) return falha("no space left");
    return 0;
}
