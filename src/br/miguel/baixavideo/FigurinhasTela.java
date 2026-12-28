package br.miguel.baixavideo;

import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.view.View;
import android.widget.*;
import java.io.IOException;
import java.io.InputStream;

/** Mostra as figurinhas do Play e manda o pacote para o WhatsApp. */
public class FigurinhasTela extends Base {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        cabecalho("Figurinhas do Play");
        col.addView(texto("O pacote inteiro vai para o WhatsApp de uma vez.", 15, R.color.suave), margem(4));
        Button add = botao("Adicionar ao WhatsApp", true);
        add.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { adicionar(); } });
        LinearLayout.LayoutParams p = margem(16);
        p.height = dp(52);
        col.addView(add, p);
        LinearLayout linha = null;
        for (int i = 0; i < Figurinhas.LISTA.length; i++) {
            if (i % 3 == 0) col.addView(linha = new LinearLayout(this), margem(12));
            ImageView v = new ImageView(this);
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inSampleSize = 2;
            try {
                InputStream in = getAssets().open("figurinhas/" + Figurinhas.LISTA[i][0]);
                try { v.setImageBitmap(BitmapFactory.decodeStream(in, null, o)); } finally { in.close(); }
            } catch (IOException e) { continue; }
            v.setContentDescription(Figurinhas.LISTA[i][2]);
            LinearLayout.LayoutParams q = new LinearLayout.LayoutParams(0, dp(108), 1);
            if (i % 3 > 0) q.leftMargin = dp(8);
            linha.addView(v, q);
        }
    }

    private void adicionar() {
        Intent i = new Intent("com.whatsapp.intent.action.ENABLE_STICKER_PACK").putExtra("sticker_pack_id", Figurinhas.PACOTE)
                .putExtra("sticker_pack_authority", Figurinhas.AUTORIDADE).putExtra("sticker_pack_name", Figurinhas.NOME);
        try { startActivityForResult(i, 1); }
        catch (ActivityNotFoundException e) { aviso("O WhatsApp não está instalado neste celular"); }
    }

    @Override protected void onActivityResult(int cod, int res, Intent d) {
        String erro = d == null ? null : d.getStringExtra("validation_error");
        if (erro != null) new AlertDialog.Builder(this).setTitle("O WhatsApp não aceitou o pacote").setMessage(erro).setPositiveButton("Fechar", null).show();
        else if (res == RESULT_OK) aviso("Pronto! Procure o Play nas suas figurinhas");
    }
}
