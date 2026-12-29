"""Baixa as imagens de um link. Usa o gallery-dl e, se ele nao conhecer o site, a imagem de capa da pagina.
uso: imagens.py <pasta> <limite> <link>. Vira o __main__ do pacote assets/imagens (veja motor.py)."""
import html, io, os, re, sys
from urllib.parse import parse_qs, unquote, urljoin, urlsplit

if os.environ.get("SSL_CERT_FILE"):
    os.environ["REQUESTS_CA_BUNDLE"] = os.environ["SSL_CERT_FILE"]
NAVEGADOR = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/140.0.0.0 Safari/537.36"
TIPOS = {"image/jpeg": "jpg", "image/png": "png", "image/webp": "webp", "image/gif": "gif", "image/heic": "heic", "image/avif": "avif"}


def baixados(pasta):
    return [f for f in os.listdir(pasta) if f.rsplit(".", 1)[-1].lower() in ("jpg", "jpeg", "png", "webp", "gif", "heic", "avif")]


def pelo_gallery_dl(pasta, limite, link):
    import gallery_dl
    sys.argv = ["gallery-dl", "--config-ignore", "--no-input", "--no-mtime", "--no-part", "-D", pasta, "--range", "1-" + limite,
                "--filter", "extension in ('jpg','jpeg','png','webp','gif','heic','avif')", "-R", "2", "--http-timeout", "30",
                "-o", "cache.file=" + os.path.join(os.environ.get("TMPDIR", pasta), "gallery-dl.sqlite3"), "-o", "videos=false", "--", link]
    try:
        gallery_dl.main()
    except SystemExit:
        pass


def maiores(u):
    """O Pinterest mostra uma copia menor: tenta antes a original."""
    p = re.sub(r"(//i\.pinimg\.com)/\d+x\d*(?:_RS)?/", r"\1/originals/", u)
    return [p, u] if p != u else [u]


def capa(pagina, endereco):
    achadas = {}
    for tag in re.findall(r"<meta\b[^>]*>", pagina, re.I):
        a = {k.lower(): html.unescape(v) for k, _, v in re.findall(r"""([\w:-]+)\s*=\s*(["'])(.*?)\2""", tag, re.S)}
        achadas.setdefault((a.get("property") or a.get("name") or "").lower(), a.get("content"))
    for nome in ("og:image:secure_url", "og:image", "og:image:url", "twitter:image", "twitter:image:src"):
        if achadas.get(nome):
            return urljoin(endereco, achadas[nome].strip()), achadas.get("og:title") or ""
    return None, ""


def do_instagram(pagina):
    """Fotos da pagina de incorporacao, que e publica: todas do carrossel, se ela listar; senao, a que aparece."""
    t = re.sub(r"\\+u0026", "&", re.sub(r"\\+([/\"])", r"\1", pagina))
    achadas = re.findall(r'"display_url"\s*:\s*"(https://[^"\\]+)"', t)
    if not achadas:
        for tag in re.findall(r"<img\b[^>]*>", pagina, re.I):
            if "EmbeddedMediaImage" not in tag:
                continue
            opcoes = [(int(w), u) for u, w in re.findall(r"(https://\S+)\s+(\d+)w", html.unescape(tag))]
            src = re.search(r"\bsrc=[\"']([^\"']+)", tag)
            achadas.append(max(opcoes)[1] if opcoes else html.unescape(src.group(1)) if src else "")
    unicas = {}
    for u in achadas:
        if u:
            unicas.setdefault(urlsplit(u).path.rsplit("/", 1)[-1], u)
    return list(unicas.values())


def pelo_instagram(pasta, limite, link):
    m = re.search(r"instagram\.com/(?:[\w.]+/)?(?:p|reel|tv)/([\w-]+)", link)
    if not m:
        return
    import requests
    s = requests.Session()
    s.headers["User-Agent"] = NAVEGADOR
    r = s.get("https://www.instagram.com/p/%s/embed/captioned/" % m.group(1), timeout=30)
    fotos = do_instagram(r.text)
    print("instagram:", r.status_code, len(r.text), "letras,", len(fotos), "fotos", flush=True)
    for i, u in enumerate(fotos[:limite], 1):
        gravar(s.get(u, timeout=30, stream=True), pasta, "instagram_%s_%02d" % (m.group(1), i))


def gravar(r, pasta, nome):
    tipo = r.headers.get("content-type", "").split(";")[0].strip().lower()
    if r.status_code != 200 or tipo not in TIPOS:
        return False
    nome = re.sub(r'[\\/:*?"<>|\x00-\x1f]', "_", nome).strip(" .")[:80] or "imagem"
    with open(os.path.join(pasta, nome + "." + TIPOS[tipo]), "wb") as f:
        for b in r.iter_content(65536):
            f.write(b)
    return True


def pela_pagina(pasta, link):
    import requests
    s = requests.Session()
    s.headers["User-Agent"] = NAVEGADOR
    p = urlsplit(link)
    if re.search(r"(^|\.)google\.[a-z.]+$", p.hostname or "") and parse_qs(p.query).get("imgurl"):
        link = parse_qs(p.query)["imgurl"][0]  # resultado do Google Imagens
    r = s.get(link, timeout=30, stream=True)
    nome = unquote(urlsplit(r.url).path.rsplit("/", 1)[-1]).rsplit(".", 1)[0]
    if gravar(r, pasta, nome):
        return
    if r.status_code == 404:
        raise Exception("404: link nao encontrado")
    if re.search(r"/(accounts/)?(login|signin)\b", urlsplit(r.url).path):
        raise Exception("login: o site pede uma conta")
    if r.status_code != 200:
        raise Exception("o site respondeu %d" % r.status_code)
    bruto = r.raw.read(3000000, decode_content=True)
    imagem, titulo = capa(bruto.decode(r.encoding or "utf-8", "replace") if r.encoding and r.encoding.lower() != "iso-8859-1" else bruto.decode("utf-8", "replace"), r.url)
    if not imagem:
        raise Exception("nenhuma imagem na pagina")
    for u in maiores(imagem):
        if gravar(s.get(u, timeout=30, stream=True, headers={"Referer": r.url}), pasta, titulo or nome):
            return
    raise Exception("nenhuma imagem na pagina")


def main():
    from gallery_dl.version import __version__
    print("VERSAO", __version__, flush=True)
    pasta, limite, link = sys.argv[1:4]
    try:
        pelo_instagram(pasta, int(limite), link)
    except Exception as e:
        print("instagram:", type(e).__name__, e, flush=True)
    if baixados(pasta):
        return 0
    try:
        pelo_gallery_dl(pasta, limite, link)
    except Exception as e:
        print("gallery-dl:", type(e).__name__, e, flush=True)
    if baixados(pasta):
        return 0
    try:
        pela_pagina(pasta, link)
    except Exception as e:
        print("ERROR:", type(e).__name__ if not str(e) else e, flush=True)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
