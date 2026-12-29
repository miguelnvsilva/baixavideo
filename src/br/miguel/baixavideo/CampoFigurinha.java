package br.miguel.baixavideo;

import android.content.Context;
import android.os.Build;
import android.os.Bundle;
import android.view.inputmethod.*;
import android.widget.EditText;

/** Campo que aceita figurinhas e GIFs do teclado do celular. Precisa do Android 7.1. */
final class CampoFigurinha extends EditText {
    interface Chegou { void chegou(InputContentInfo i); }
    private static final String[] TIPOS = {"image/png", "image/webp", "image/webp.wasticker", "image/gif", "image/jpeg"};
    private final Chegou chegou;

    CampoFigurinha(Context c, Chegou chegou) { super(c); this.chegou = chegou; }

    static boolean funciona() { return Build.VERSION.SDK_INT >= 25; }

    @Override public InputConnection onCreateInputConnection(EditorInfo e) {
        InputConnection i = super.onCreateInputConnection(e);
        if (i == null || !funciona()) return i;
        try { EditorInfo.class.getField("contentMimeTypes").set(e, TIPOS); } // API 25, por reflexao
        catch (Exception semSuporte) { return i; }
        return new Conexao(i, chegou);
    }

    /** Fica separada porque usa uma classe que o Android 7.0 nao tem. */
    private static final class Conexao extends InputConnectionWrapper {
        private final Chegou chegou;
        Conexao(InputConnection i, Chegou chegou) { super(i, false); this.chegou = chegou; }

        // API 25: o teclado entrega a figurinha por aqui
        public boolean commitContent(InputContentInfo i, int flags, Bundle b) {
            try {
                if ((flags & 1) != 0) i.requestPermission(); // INPUT_CONTENT_GRANT_READ_URI_PERMISSION
            } catch (RuntimeException negou) { return false; }
            chegou.chegou(i);
            return true;
        }
    }
}
