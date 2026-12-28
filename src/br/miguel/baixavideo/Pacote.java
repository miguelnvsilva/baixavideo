package br.miguel.baixavideo;

import java.io.*;
import java.util.Enumeration;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Extrai os pacotes do motor. Os atalhos (symlinks) ficam listados em links.txt, criado pelo compilar.sh. */
final class Pacote {
    interface Ligador { void ligar(String alvo, String caminho) throws Exception; }

    private Pacote() {}

    static void extrair(File zip, File destino, Ligador ligador) throws Exception {
        String raiz = destino.getCanonicalPath() + File.separator;
        ZipFile z = new ZipFile(zip);
        try {
            Enumeration<? extends ZipEntry> es = z.entries();
            while (es.hasMoreElements()) {
                ZipEntry e = es.nextElement();
                File f = new File(destino, e.getName());
                if (!f.getCanonicalPath().startsWith(raiz)) throw new IOException("caminho invalido: " + e.getName());
                if (e.isDirectory()) { f.mkdirs(); continue; }
                f.getParentFile().mkdirs();
                copiar(z.getInputStream(e), new FileOutputStream(f));
            }
        } finally {
            z.close();
        }
        BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(new File(destino, "links.txt")), "UTF-8"));
        try {
            String l;
            while ((l = r.readLine()) != null) {
                String[] p = l.split("\t");
                if (p.length == 2) ligador.ligar(p[1], new File(destino, p[0]).getPath());
            }
        } finally {
            r.close();
        }
    }

    static void copiar(InputStream in, OutputStream out) throws IOException {
        try {
            byte[] b = new byte[65536];
            int n;
            while ((n = in.read(b)) > 0) out.write(b, 0, n);
        } finally {
            in.close();
            out.close();
        }
    }

    static void apagar(File f) {
        // nao segue atalhos: so entra em pasta de verdade
        try {
            boolean atalho = !f.getCanonicalPath().equals(new File(f.getParentFile().getCanonicalFile(), f.getName()).getPath());
            if (!atalho && f.isDirectory()) {
                File[] fs = f.listFiles();
                if (fs != null) for (File x : fs) apagar(x);
            }
        } catch (IOException ignorado) { }
        f.delete();
    }
}
