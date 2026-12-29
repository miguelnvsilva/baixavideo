package br.miguel.baixavideo;

import android.graphics.*;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.*;
import java.io.InputStream;

public class MelhorarTela extends MidiaTela {
    private static final String[][] OPCOES = {
            {"foto", "Foto", "Pessoas, lugares, comida e prints."},
            {"desenho", "Desenho ou anime", "Traços mais limpos. Demora mais."}};
    private LinearLayout painel;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        cabecalho("Melhorar imagem");
        col.addView(texto("Aumenta e deixa mais nítida uma imagem com qualidade ruim. Tudo é feito no celular, e a original não muda. Imagens grandes podem levar alguns minutos.", 15, R.color.suave), margem(4));
        botaoEscolher("Escolher imagem", "image/*");
        painel = new LinearLayout(this);
        painel.setOrientation(LinearLayout.VERTICAL);
        col.addView(painel, margem(8));
        pronto(b);
    }

    @Override boolean minha(Tarefa t) { return t.tipo == Tarefa.MELHORAR; }
    @Override void repetir(Tarefa t) { melhorar(t.origem, t.titulo, t.origemId, t.qualidade); }

    @Override void escolheu(final Midia m) {
        painel.removeAllViews();
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        Bitmap previa = null;
        try {
            ler(m.uri, o);
            int s = 1;
            while (Math.max(o.outWidth, o.outHeight) / s > 1200) s *= 2;
            BitmapFactory.Options menor = new BitmapFactory.Options();
            menor.inSampleSize = s;
            if (o.outWidth > 0) previa = ler(m.uri, menor);
        } catch (Exception naoAbre) { }
        if (previa == null) { painel.addView(texto("Não foi possível abrir esta imagem.", 15, R.color.erro), margem(12)); return; }
        ImageView v = new ImageView(this);
        v.setImageBitmap(previa);
        v.setAdjustViewBounds(true);
        v.setMaxHeight(dp(260));
        painel.addView(v, margem(12));
        int vezes = Comando.vezes(o.outWidth, o.outHeight);
        if (vezes == 0) {
            painel.addView(texto("Esta imagem já é grande (" + o.outWidth + "×" + o.outHeight + "). A função é para imagens menores, de até 4 megapixels.", 15, R.color.suave), margem(12));
            return;
        }
        painel.addView(texto("De " + o.outWidth + "×" + o.outHeight + " para " + o.outWidth * vezes + "×" + o.outHeight * vezes + ". O que é esta imagem?", 15, R.color.suave), margem(12));
        for (final String[] op : OPCOES) {
            LinearLayout c = cartao();
            c.setPadding(dp(16), dp(12), dp(16), dp(12));
            c.setBackground(toque(fundo(R.color.cartao, R.color.linha)));
            c.addView(tituloCartao(op[1]));
            c.addView(texto(op[2], 14, R.color.suave));
            c.setFocusable(true);
            c.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View x) { melhorar(m.uri, m.nome, m.id, op[0]); } });
            painel.addView(c, margem(12));
        }
    }

    private Bitmap ler(Uri u, BitmapFactory.Options o) throws Exception {
        InputStream in = getContentResolver().openInputStream(u);
        try { return BitmapFactory.decodeStream(in, null, o); } finally { if (in != null) in.close(); }
    }

    private void melhorar(final Uri u, final String nome, final long id, final String modelo) {
        if (!permissoes(new Runnable() { @Override public void run() { melhorar(u, nome, id, modelo); } })) return;
        painel.removeAllViews();
        Servico.melhorar(this, u, nome, id, modelo);
        desenhar();
    }
}
