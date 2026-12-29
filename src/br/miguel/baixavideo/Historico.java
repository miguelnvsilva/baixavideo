package br.miguel.baixavideo;

import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.DatabaseErrorHandler;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteException;
import android.database.sqlite.SQLiteOpenHelper;
import android.net.Uri;
import android.provider.MediaStore;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Banco do app. As tabelas estao em assets/banco.sql e as estatisticas em assets/consultas.sql. */
final class Historico extends SQLiteOpenHelper {
    static final class Item {
        long id;
        double mb;
        String nome, link, tipo, data, tags, categoria;
        Uri uri;

        boolean video() { return "video".equals(tipo); }
    }

    static final class Conquista {
        String nome, raridade, unidade;
        int meta, feito;
        boolean ganhou;
    }

    private static final String BUSCA = "SELECT a.id, a.nome, d.link, a.tipo_arquivo, a.uri, a.tamanho_mb, a.data_hora, "
            + "(SELECT group_concat(t.nome, ', ') FROM arquivo_tag x JOIN tag t ON t.id = x.tag_id WHERE x.arquivo_id = a.id) AS tags, c.nome "
            + "FROM arquivo a LEFT JOIN download d ON d.id = a.download_id LEFT JOIN categoria c ON c.id = a.categoria_id "
            + "WHERE a.oculto = 0 AND (a.nome LIKE ?1 ESCAPE '\\' OR d.link LIKE ?1 ESCAPE '\\' OR EXISTS (SELECT 1 FROM arquivo_tag x "
            + "JOIN tag t ON t.id = x.tag_id WHERE x.arquivo_id = a.id AND t.nome LIKE ?1 ESCAPE '\\')) "
            + "AND (?2 = '' OR ifnull(a.categoria_id, 0) = CAST(?2 AS INTEGER)) "
            + "ORDER BY a.data_hora DESC, a.id DESC LIMIT ";

    private static final int VERSAO = 7;
    private static Historico unico;
    /** Muda a cada alteracao, para a tela saber quando recarregar. */
    static volatile int versao = 1;
    private final Context ctx;

    static synchronized Historico de(Context c) {
        if (unico == null) unico = new Historico(c.getApplicationContext());
        return unico;
    }

    private Historico(Context c) {
        super(c, "historico.db", null, VERSAO);
        ctx = c;
    }

    @Override public void onConfigure(SQLiteDatabase db) { db.setForeignKeyConstraintsEnabled(true); }

    @Override public void onCreate(SQLiteDatabase db) {
        criarTabelas(db);
        importar(db, MediaStore.Video.Media.EXTERNAL_CONTENT_URI);
        importar(db, MediaStore.Audio.Media.EXTERNAL_CONTENT_URI);
    }

    @Override public void onUpgrade(SQLiteDatabase db, int de, int para) {
        if (de < 2) { daLista(db); return; }
        if (de == 3) db.execSQL("INSERT OR IGNORE INTO conquista (nome, raridade, meta, unidade) VALUES ('Cachorrinho', 'Comum', 1, 'download')");
        else for (String s : Comando.comandos(ler("banco.sql"))) if (de == 2 && s.contains("conquista")) db.execSQL(s); // 1.6
        if (de < 6) for (String s : Comando.comandos(ler("banco.sql"))) {
            if (de < 5 && s.startsWith("CREATE TABLE compressao")) db.execSQL(s); // 1.7
            if (s.startsWith("CREATE TABLE categoria") || s.startsWith("INSERT INTO categoria")) db.execSQL(s); // 1.8
        }
        if (de < 6) db.execSQL("ALTER TABLE arquivo ADD COLUMN categoria_id INTEGER REFERENCES categoria(id)");
        db.execSQL("ALTER TABLE arquivo ADD COLUMN oculto INTEGER NOT NULL DEFAULT 0"); // 1.12
    }

    /** Da 1.1 para a 1.2: passa a lista antiga para as tabelas novas. */
    private void daLista(SQLiteDatabase db) {
        criarTabelas(db);
        Cursor c = db.rawQuery("SELECT titulo, mime, uri, tamanho, data FROM item ORDER BY id", null);
        try {
            while (c.moveToNext())
                arquivo(db, 0, String.valueOf(c.getString(0)), tipo(c.getString(1)), c.getLong(3), 0, c.getLong(4), c.getString(2));
        } finally {
            c.close();
        }
        // a tabela item fica guardada: so ela tem os links antigos
    }

    private void criarTabelas(SQLiteDatabase db) {
        for (String s : Comando.comandos(ler("banco.sql"))) db.execSQL(s);
    }

    String ler(String nome) {
        try {
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            Pacote.copiar(ctx.getAssets().open(nome), o);
            return o.toString("UTF-8");
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    /** Traz o que a versao 1.0 ja tinha baixado. */
    private void importar(SQLiteDatabase db, Uri colecao) {
        try {
            Cursor c = ctx.getContentResolver().query(colecao,
                    new String[] {"_id", "_display_name", "mime_type", "_size", "date_added"}, "_data LIKE ?",
                    new String[] {"%/BaixaVideo/%"}, null);
            if (c == null) return;
            try {
                while (c.moveToNext()) {
                    String nome = String.valueOf(c.getString(1));
                    int p = nome.lastIndexOf('.');
                    arquivo(db, 0, p > 0 ? nome.substring(0, p) : nome, tipo(c.getString(2)), c.getLong(3), 0,
                            c.getLong(4) * 1000, ContentUris.withAppendedId(colecao, c.getLong(0)).toString());
                }
            } finally {
                c.close();
            }
        } catch (RuntimeException semAcesso) { }
    }

    static String tipo(String mime) {
        return mime == null ? "outro" : mime.startsWith("video/") ? "video" : mime.startsWith("audio/") ? "audio" : mime.startsWith("image/") ? "imagem" : "outro";
    }

    private static String quando(long ms) {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date(ms));
    }

    private static long numero(SQLiteDatabase db, String sql, String... args) {
        Cursor c = db.rawQuery(sql, args);
        try {
            return c.moveToFirst() && !c.isNull(0) ? c.getLong(0) : 0;
        } finally {
            c.close();
        }
    }

    private static void arquivo(SQLiteDatabase db, long download, String nome, String tipo, long bytes, long origem, long ms, String uri) {
        ContentValues v = new ContentValues();
        if (download > 0) v.put("download_id", download);
        v.put("nome", nome);
        v.put("tipo_arquivo", tipo);
        v.put("tamanho_mb", Math.round(bytes / 10485.76) / 100.0);
        if (origem > 0) v.put("origem_id", origem);
        v.put("data_hora", quando(ms));
        v.put("uri", uri);
        db.insertOrThrow("arquivo", null, v);
    }

    private static long download(SQLiteDatabase db, String link, String qualidade, String versao, long segundos, String erro) {
        String site = Comando.site(link);
        db.execSQL("INSERT OR IGNORE INTO site (nome) VALUES (?)", new Object[] {site});
        String ferramenta = "imagem".equals(qualidade) ? "gallery-dl" : "yt-dlp";
        db.execSQL("INSERT OR IGNORE INTO ferramenta (nome, versao) VALUES (?, ?)", new Object[] {ferramenta, versao});
        ContentValues v = new ContentValues();
        v.put("site_id", numero(db, "SELECT id FROM site WHERE nome = ?", site));
        v.put("ferramenta_id", numero(db, "SELECT id FROM ferramenta WHERE nome = ? AND versao = ?", ferramenta, versao));
        v.put("link", link);
        v.put("data_hora", quando(System.currentTimeMillis()));
        v.put("qualidade", qualidade);
        v.put("status", erro == null ? "ok" : "falhou");
        v.put("duracao_seg", segundos);
        v.put("erro", erro);
        return db.insertOrThrow("download", null, v);
    }

    void falhou(String link, String qualidade, String versaoYtdlp, long segundos, String erro) {
        download(getWritableDatabase(), link, qualidade, versaoYtdlp, segundos, erro);
    }

    void baixou(String link, String qualidade, String versaoYtdlp, long segundos, String nome, String mime, Uri uri, long bytes) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            long d = download(db, link, qualidade, versaoYtdlp, segundos, null);
            arquivo(db, d, nome, tipo(mime), bytes, 0, System.currentTimeMillis(), uri == null ? null : uri.toString());
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        versao++;
    }

    /** Um link pode trazer varias imagens: e um download so, com varios arquivos. Cada item: {nome, mime, Uri, bytes}. */
    void baixouImagens(String link, String versaoMotor, long segundos, List<Object[]> imagens) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            long d = download(db, link, "imagem", versaoMotor, segundos, null);
            for (Object[] i : imagens)
                arquivo(db, d, (String) i[0], tipo((String) i[1]), (Long) i[3], 0, System.currentTimeMillis(), i[2] == null ? null : i[2].toString());
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        versao++;
    }

    /** origem: id do arquivo usado, ou 0 se ele veio da galeria. nivel: so quando foi compressao. */
    void converteu(long origem, String nome, String mime, Uri uri, long bytes, String nivel, double mbAntes) {
        SQLiteDatabase db = getWritableDatabase();
        String o = String.valueOf(origem);
        long existe = numero(db, "SELECT id FROM arquivo WHERE id = ?", o);
        long d = numero(db, "SELECT download_id FROM arquivo WHERE id = ?", o);
        db.beginTransaction();
        try {
            arquivo(db, d, nome, tipo(mime), bytes, existe, System.currentTimeMillis(), uri == null ? null : uri.toString());
            if (nivel != null) db.execSQL("INSERT INTO compressao (arquivo_id, nivel, mb_antes, mb_depois, data_hora) VALUES (last_insert_rowid(), ?, ?, ?, ?)",
                    new Object[] {nivel, Math.round(mbAntes * 100) / 100.0, Math.round(bytes / 10485.76) / 100.0, quando(System.currentTimeMillis())});
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        versao++;
    }

    /** categoria: vazio para todas, "0" para as sem categoria, ou o id. */
    List<Item> buscar(String texto, String categoria, int limite) {
        String t = "%" + texto.trim().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
        SQLiteDatabase db = getWritableDatabase();
        boolean antigo = numero(db, "SELECT count(*) FROM sqlite_master WHERE type = 'table' AND name = 'item'") > 0;
        Cursor c = db.rawQuery(BUSCA + limite, new String[] {t, categoria});
        List<Item> r = new ArrayList<Item>();
        try {
            while (c.moveToNext()) {
                Item i = new Item();
                i.id = c.getLong(0);
                i.nome = c.getString(1);
                i.link = c.getString(2);
                i.tipo = c.getString(3);
                i.uri = c.isNull(4) ? null : Uri.parse(c.getString(4));
                i.mb = c.getDouble(5);
                i.data = c.getString(6);
                i.tags = c.isNull(7) ? "" : c.getString(7);
                i.categoria = c.getString(8);
                if (i.link == null && antigo && i.uri != null) i.link = linkAntigo(db, i.uri.toString());
                r.add(i);
            }
        } finally {
            c.close();
        }
        return r;
    }

    private static String linkAntigo(SQLiteDatabase db, String uri) {
        Cursor c = db.rawQuery("SELECT url FROM item WHERE uri = ?", new String[] {uri});
        try {
            return c.moveToFirst() ? c.getString(0) : null;
        } finally {
            c.close();
        }
    }

    int baixadosHoje() {
        return (int) numero(getWritableDatabase(), "SELECT COUNT(*) FROM download WHERE status = 'ok' AND date(data_hora) = date('now', 'localtime')");
    }

    /** {link, data, qualidade} de cada download que deu certo, do mais novo para o mais antigo. */
    List<String[]> baixados() {
        return linhas(getWritableDatabase(), "SELECT link, data_hora, qualidade FROM download WHERE status = 'ok' ORDER BY data_hora DESC");
    }

    /** {id, nome, quantos arquivos}, em ordem alfabetica. */
    List<String[]> categorias() {
        return linhas(getWritableDatabase(), "SELECT categoria.id, categoria.nome, COUNT(arquivo.id) FROM categoria "
                + "LEFT JOIN arquivo ON arquivo.categoria_id = categoria.id AND arquivo.oculto = 0 GROUP BY categoria.id ORDER BY categoria.nome COLLATE LOCALIZED");
    }

    /** nome null tira da categoria; se ela nao existir, cria. */
    void categorizar(long id, String nome) {
        SQLiteDatabase db = getWritableDatabase();
        if (nome != null) db.execSQL("INSERT OR IGNORE INTO categoria (nome) VALUES (?)", new Object[] {nome});
        db.execSQL("UPDATE arquivo SET categoria_id = (SELECT id FROM categoria WHERE nome = ?) WHERE id = ?", new Object[] {nome, id});
        versao++;
    }

    /** Os arquivos dela continuam, sem categoria. */
    void apagarCategoria(String nome) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.execSQL("UPDATE arquivo SET categoria_id = NULL WHERE categoria_id = (SELECT id FROM categoria WHERE nome = ?)", new Object[] {nome});
            db.execSQL("DELETE FROM categoria WHERE nome = ?", new Object[] {nome});
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        versao++;
    }

    /** O arquivo foi renomeado ou regravado. */
    void mudou(long id, String nome, Uri uri, long bytes) {
        getWritableDatabase().execSQL("UPDATE arquivo SET nome = ?, uri = ?, tamanho_mb = ? WHERE id = ?",
                new Object[] {nome, uri.toString(), Math.round(bytes / 10485.76) / 100.0, id});
        versao++;
    }

    void etiquetar(long id, List<String> tags) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.execSQL("DELETE FROM arquivo_tag WHERE arquivo_id = ?", new Object[] {id});
            for (String t : tags) {
                db.execSQL("INSERT OR IGNORE INTO tag (nome) VALUES (?)", new Object[] {t});
                db.execSQL("INSERT OR IGNORE INTO arquivo_tag (arquivo_id, tag_id) SELECT ?, id FROM tag WHERE nome = ?", new Object[] {id, t});
            }
            db.execSQL("DELETE FROM tag WHERE id NOT IN (SELECT tag_id FROM arquivo_tag)");
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        versao++;
    }

    /** Tira da lista. A linha em download continua, para as estatisticas. */
    void remover(long id) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            Object[] a = {id};
            db.execSQL("DELETE FROM arquivo_tag WHERE arquivo_id = ?", a);
            db.execSQL("UPDATE arquivo SET origem_id = NULL WHERE origem_id = ?", a);
            db.execSQL("UPDATE compressao SET arquivo_id = NULL WHERE arquivo_id = ?", a);
            db.execSQL("DELETE FROM arquivo WHERE id = ?", a);
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        versao++;
    }

    /** Tira da lista sem perder o dado. id 0: todos. */
    void ocultar(long id) {
        getWritableDatabase().execSQL("UPDATE arquivo SET oculto = 1 WHERE ? IN (0, id)", new Object[] {id});
        versao++;
    }

    boolean vazio() { return numero(getWritableDatabase(), "SELECT (SELECT count(*) FROM arquivo) + (SELECT count(*) FROM download)") <= 0; }

    /** Apaga tudo de verdade. */
    void limpar() {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.execSQL("DELETE FROM arquivo_tag");
            db.execSQL("DELETE FROM tag");
            db.execSQL("UPDATE arquivo SET origem_id = NULL");
            db.execSQL("DELETE FROM compressao");
            db.execSQL("DELETE FROM arquivo");
            db.execSQL("DELETE FROM download");
            db.execSQL("DROP TABLE IF EXISTS item");
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        versao++;
    }

    private static List<String[]> linhas(SQLiteDatabase db, String sql) {
        Cursor c = db.rawQuery(sql, null);
        List<String[]> r = new ArrayList<String[]>();
        try {
            while (c.moveToNext()) {
                String[] l = new String[c.getColumnCount()];
                for (int i = 0; i < l.length; i++) l[i] = c.getString(i);
                r.add(l);
            }
        } finally {
            c.close();
        }
        return r;
    }

    List<Conquista> conquistas() {
        SQLiteDatabase db = getWritableDatabase();
        List<Conquista> r = new ArrayList<Conquista>();
        for (String[] l : linhas(db, "SELECT nome, raridade, meta, unidade, ganhou_em FROM conquista "
                + "ORDER BY CASE raridade WHEN 'Comum' THEN 1 WHEN 'Raro' THEN 2 WHEN 'Épico' THEN 3 ELSE 4 END, meta, id")) {
            Conquista c = new Conquista();
            c.nome = l[0];
            c.raridade = l[1];
            c.meta = Integer.parseInt(l[2]);
            c.unidade = l[3];
            c.ganhou = l[4] != null;
            for (String[] q : Comando.consultas(ler("conquistas.sql")))
                if (q[0].equals(c.nome)) c.feito = (int) Math.min(c.meta, numero(db, q[1]));
            r.add(c);
        }
        return r;
    }

    void liberarTudo() {
        getWritableDatabase().execSQL("UPDATE conquista SET ganhou_em = datetime('now', 'localtime') WHERE ganhou_em IS NULL");
    }

    /** Libera o que a pessoa acabou de ganhar e devolve os nomes. */
    synchronized List<String> conferirConquistas() {
        List<String> novas = new ArrayList<String>();
        for (Conquista c : conquistas()) {
            if (c.ganhou || c.feito < c.meta) continue;
            getWritableDatabase().execSQL("UPDATE conquista SET ganhou_em = ? WHERE nome = ?", new Object[] {quando(System.currentTimeMillis()), c.nome});
            novas.add(c.nome);
        }
        return novas;
    }

    /** Copia o banco inteiro para o arquivo que a pessoa escolheu. */
    synchronized void salvarBackup(OutputStream out) throws IOException {
        SQLiteDatabase db = getWritableDatabase();
        Cursor c = db.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null); // junta no arquivo o que ainda estava a parte
        c.moveToFirst();
        c.close();
        Pacote.copiar(new FileInputStream(db.getPath()), out);
    }

    /** Troca o banco pelo do backup, so depois de conferir que ele e valido. */
    synchronized void restaurar(InputStream in) throws IOException {
        File novo = new File(ctx.getCacheDir(), "restaurar.db");
        SQLiteDatabase.deleteDatabase(novo);
        try {
            Pacote.copiar(in, new FileOutputStream(novo));
            conferir(novo);
            List<String[]> ganhas = linhas(getWritableDatabase(), "SELECT nome, ganhou_em FROM conquista WHERE ganhou_em IS NOT NULL");
            File atual = ctx.getDatabasePath("historico.db");
            close();
            SQLiteDatabase.deleteDatabase(atual);
            if (!novo.renameTo(atual)) throw new IOException("não foi possível substituir o banco");
            // o que ja foi conquistado neste celular nao se perde
            for (String[] g : ganhas)
                getWritableDatabase().execSQL("UPDATE conquista SET ganhou_em = ? WHERE nome = ? AND ganhou_em IS NULL", new Object[] {g[1], g[0]});
        } finally {
            SQLiteDatabase.deleteDatabase(novo);
        }
        religar(getWritableDatabase());
        versao++;
    }

    private static void conferir(File f) throws IOException {
        SQLiteDatabase db = null;
        try {
            // sem o tratador padrao, que apagaria um arquivo invalido
            db = SQLiteDatabase.openDatabase(f.getPath(), null, SQLiteDatabase.OPEN_READWRITE, new DatabaseErrorHandler() {
                @Override public void onCorruption(SQLiteDatabase d) { }
            });
            if (db.getVersion() < 2 || db.getVersion() > VERSAO) throw new IOException("Este arquivo não é um backup do BaixaVideo.");
            Cursor c = db.rawQuery("PRAGMA integrity_check", null);
            boolean ok = c.moveToFirst() && "ok".equals(c.getString(0));
            c.close();
            if (!ok) throw new IOException("O backup está corrompido.");
            for (String t : new String[] {"site", "ferramenta", "download", "arquivo", "tag", "arquivo_tag"})
                numero(db, "SELECT count(*) FROM " + t);
        } catch (SQLiteException e) {
            throw new IOException("Este arquivo não é um backup do BaixaVideo.");
        } finally {
            if (db != null) db.close();
        }
    }

    /** Liga de novo os itens que ficaram sem arquivo. Devolve quantos continuam sem. */
    synchronized int procurarPerdidos() {
        SQLiteDatabase db = getWritableDatabase();
        religar(db);
        versao++;
        return (int) numero(db, "SELECT count(*) FROM arquivo WHERE uri IS NULL AND oculto = 0");
    }

    /**
     * Em outro celular, ou depois de reinstalar, o mesmo endereco pode ser de outro video. Confere cada um,
     * procura de novo na pasta BaixaVideo e, se nao achar, deixa o item sem endereco.
     */
    private void religar(SQLiteDatabase db) {
        Set<String> usados = new HashSet<String>();
        List<Object[]> perdidos = new ArrayList<Object[]>();
        Cursor c = db.rawQuery("SELECT id, nome, tipo_arquivo, tamanho_mb, uri FROM arquivo ORDER BY id", null);
        try {
            while (c.moveToNext()) {
                String nome = c.getString(1), uri = c.getString(4);
                double mb = c.getDouble(3);
                Object[] achado = uri == null ? null : midia(Uri.parse(uri));
                if (achado != null && Comando.pontos((String) achado[0], (Long) achado[1], nome, mb) > 0) usados.add(uri);
                else perdidos.add(new Object[] {c.getLong(0), nome, c.getString(2), mb});
            }
        } finally {
            c.close();
        }
        if (perdidos.isEmpty()) return;
        List<Object[]> videos = pasta(MediaStore.Video.Media.EXTERNAL_CONTENT_URI), audios = pasta(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI),
                imagens = pasta(MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        for (Object[] p : perdidos) {
            String melhor = null;
            int pontos = 0;
            for (Object[] m : "video".equals(p[2]) ? videos : "audio".equals(p[2]) ? audios : "imagem".equals(p[2]) ? imagens : new ArrayList<Object[]>()) {
                int n = Comando.pontos((String) m[0], (Long) m[1], (String) p[1], (Double) p[3]);
                if (n > pontos && !usados.contains(m[2])) { pontos = n; melhor = (String) m[2]; }
            }
            if (melhor != null) usados.add(melhor);
            db.execSQL("UPDATE arquivo SET uri = ? WHERE id = ?", new Object[] {melhor, p[0]});
        }
    }

    /** {nome, tamanho} ou null. */
    private Object[] midia(Uri u) {
        try {
            Cursor c = ctx.getContentResolver().query(u, new String[] {"_display_name", "_size"}, null, null, null);
            if (c == null) return null;
            try {
                return c.moveToFirst() ? new Object[] {c.getString(0), c.getLong(1)} : null;
            } finally {
                c.close();
            }
        } catch (RuntimeException semAcesso) {
            return null;
        }
    }

    /** {nome, tamanho, endereco} de cada arquivo da pasta BaixaVideo. */
    private List<Object[]> pasta(Uri colecao) {
        List<Object[]> r = new ArrayList<Object[]>();
        try {
            Cursor c = ctx.getContentResolver().query(colecao, new String[] {"_display_name", "_size", "_id"},
                    "_data LIKE ?", new String[] {"%/BaixaVideo/%"}, null);
            if (c == null) return r;
            try {
                while (c.moveToNext()) r.add(new Object[] {c.getString(0), c.getLong(1), ContentUris.withAppendedId(colecao, c.getLong(2)).toString()});
            } finally {
                c.close();
            }
        } catch (RuntimeException semAcesso) { }
        return r;
    }

    /** Grava uma consulta de assets/exportar.sql em CSV. Devolve quantas linhas. */
    int exportar(String sql, OutputStream out) throws IOException {
        Writer w = new OutputStreamWriter(out, "UTF-8");
        Cursor c = getWritableDatabase().rawQuery(sql, null);
        try {
            w.write('\uFEFF'); // sem isto o Excel troca os acentos
            w.write(Comando.csv(c.getColumnNames()));
            while (c.moveToNext()) {
                String[] l = new String[c.getColumnCount()];
                for (int i = 0; i < l.length; i++) l[i] = c.getType(i) == Cursor.FIELD_TYPE_FLOAT ? c.getString(i).replace('.', ',') : c.getString(i);
                w.write(Comando.csv(l));
            }
            return c.getCount();
        } finally {
            c.close();
            w.close();
        }
    }

    /** Situacao geral do banco, no formato de consultar(). */
    List<String[]> saude() {
        SQLiteDatabase db = getWritableDatabase();
        List<String[]> r = new ArrayList<String[]>();
        r.add(new String[] {"Item", "Situação"});
        List<String[]> i = linhas(db, "PRAGMA integrity_check(1)");
        r.add(new String[] {"Integridade", !i.isEmpty() && "ok".equals(i.get(0)[0]) ? "OK" : "Com erro"});
        int soltas = linhas(db, "PRAGMA foreign_key_check").size();
        r.add(new String[] {"Ligações entre tabelas", soltas == 0 ? "OK" : soltas + " com erro"});
        File f = new File(db.getPath());
        r.add(new String[] {"Tamanho", Comando.mb((f.length() + new File(f.getPath() + "-wal").length()) / 1048576.0)});
        r.add(new String[] {"Versão do banco", String.valueOf(db.getVersion())});
        List<String[]> arquivos = linhas(db, "SELECT uri FROM arquivo WHERE oculto = 0");
        int faltam = 0;
        for (String[] a : arquivos) if (a[0] == null || midia(Uri.parse(a[0])) == null) faltam++;
        r.add(new String[] {"Itens na lista", String.valueOf(arquivos.size())});
        r.add(new String[] {"Itens sem o arquivo no celular", String.valueOf(faltam)});
        return r;
    }

    /** Primeira linha: nomes das colunas. */
    List<String[]> consultar(String sql) {
        Cursor c = getWritableDatabase().rawQuery(sql, null);
        List<String[]> r = new ArrayList<String[]>();
        try {
            r.add(c.getColumnNames());
            while (c.moveToNext()) {
                String[] l = new String[c.getColumnCount()];
                for (int i = 0; i < l.length; i++) {
                    int t = c.getType(i);
                    l[i] = t == Cursor.FIELD_TYPE_NULL ? "" : t == Cursor.FIELD_TYPE_FLOAT
                            ? String.format(new Locale("pt", "BR"), "%.1f", c.getDouble(i)) : c.getString(i);
                }
                r.add(l);
            }
        } finally {
            c.close();
        }
        return r;
    }
}
