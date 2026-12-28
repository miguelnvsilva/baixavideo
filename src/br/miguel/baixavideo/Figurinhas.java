package br.miguel.baixavideo;

import android.content.*;
import android.content.res.AssetFileDescriptor;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.List;

/** Entrega o pacote do Play ao WhatsApp, no formato que ele pede. So o WhatsApp tem permissao de ler. */
public class Figurinhas extends ContentProvider {
    static final String AUTORIDADE = "br.miguel.baixavideo.figurinhas", PACOTE = "play", NOME = "Play, o gatinho", BANDEJA = "bandeja.png";
    /** Aumentar quando alguma figurinha mudar. */
    private static final String VERSAO = "1";
    /** Arquivo, emojis e descricao para leitores de tela. */
    static final String[][] LISTA = {
            {"01_feliz.webp", "😸,🎉", "Play feliz, pulando"},
            {"02_correndo.webp", "🏃,🐈", "Play correndo"},
            {"03_dormindo.webp", "😴,💤", "Play dormindo"},
            {"04_triste.webp", "😿,😢", "Play triste"},
            {"05_desconfiado.webp", "🤨,🤔", "Play desconfiado"},
            {"06_rei.webp", "👑,⭐", "Play com coroa e estrela"},
            {"07_meca.webp", "🤨,👀", "Play desconfiado: Meça suas ações, parça"},
            {"08_prontinho.webp", "😸,✅", "Play feliz: Prontinho!"},
            {"09_zzz.webp", "😴,🥱", "Play dormindo: Zzz"},
            {"10_to_indo.webp", "🏃,💨", "Play correndo: Tô indo!"},
            {"11_poxa.webp", "😿,💔", "Play triste: Poxa"},
            {"12_sache.webp", "👑,😋", "Play com coroa: Aceito sachê"}};

    @Override public boolean onCreate() { return true; }

    @Override public Cursor query(Uri u, String[] c, String s, String[] a, String o) {
        List<String> p = u.getPathSegments();
        boolean nosso = p.size() == 2 && PACOTE.equals(p.get(1));
        if (p.size() == 1 && "metadata".equals(p.get(0)) || nosso && "metadata".equals(p.get(0))) {
            MatrixCursor r = new MatrixCursor(new String[] {"sticker_pack_identifier", "sticker_pack_name", "sticker_pack_publisher", "sticker_pack_icon",
                    "android_play_store_link", "ios_app_download_link", "sticker_pack_publisher_email", "sticker_pack_publisher_website",
                    "sticker_pack_privacy_policy_website", "sticker_pack_license_agreement_website", "image_data_version",
                    "whatsapp_will_not_cache_stickers", "animated_sticker_pack"});
            r.addRow(new Object[] {PACOTE, NOME, "BaixaVideo", BANDEJA, "", "", "", "https://github.com/" + Atualizador.REPO, "", "", VERSAO, 0, 0});
            return r;
        }
        if (nosso && "stickers".equals(p.get(0))) {
            MatrixCursor r = new MatrixCursor(new String[] {"sticker_file_name", "sticker_emoji", "sticker_accessibility_text"});
            for (String[] f : LISTA) r.addRow(f);
            return r;
        }
        throw new IllegalArgumentException("Endereço desconhecido: " + u);
    }

    @Override public AssetFileDescriptor openAssetFile(Uri u, String modo) throws FileNotFoundException {
        List<String> p = u.getPathSegments();
        if (p.size() == 3 && "stickers_asset".equals(p.get(0)) && PACOTE.equals(p.get(1))) {
            String nome = p.get(2);
            boolean existe = BANDEJA.equals(nome);
            for (String[] f : LISTA) existe |= f[0].equals(nome);
            if (existe) try { return getContext().getAssets().openFd("figurinhas/" + nome); }
            catch (IOException e) { throw new FileNotFoundException(e.getMessage()); }
        }
        throw new FileNotFoundException(String.valueOf(u));
    }

    @Override public String getType(Uri u) {
        List<String> p = u.getPathSegments();
        String t = p.isEmpty() ? "" : p.get(0);
        if ("metadata".equals(t)) return (p.size() == 1 ? "vnd.android.cursor.dir/vnd." : "vnd.android.cursor.item/vnd.") + AUTORIDADE + ".metadata";
        if ("stickers".equals(t)) return "vnd.android.cursor.dir/vnd." + AUTORIDADE + ".stickers";
        if ("stickers_asset".equals(t)) return u.getLastPathSegment().endsWith(".png") ? "image/png" : "image/webp";
        throw new IllegalArgumentException("Endereço desconhecido: " + u);
    }

    @Override public Uri insert(Uri u, ContentValues v) { throw new UnsupportedOperationException(); }
    @Override public int delete(Uri u, String s, String[] a) { throw new UnsupportedOperationException(); }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { throw new UnsupportedOperationException(); }
}
