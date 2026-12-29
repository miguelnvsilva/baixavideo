"""Prepara o motor: reempacota python/ffmpeg do youtubedl-android (com lista de atalhos) e monta o yt-dlp e o gallery-dl.
uso: motor.py <clone do youtubedl-android> <pasta com yt_dlp, yt_dlp_ejs e gallery_dl> <abi> <pasta de saida do apk>"""
import os, shutil, stat, sys, zipfile
clone, pk, abi, saida = sys.argv[1:]
lib = os.path.join(saida, "lib", abi); os.makedirs(lib, exist_ok=True)
for modulo, nome in (("library", "python"), ("ffmpeg", "ffmpeg")):
    orig = f"{clone}/{modulo}/src/main/jniLibs/{abi}"
    for f in os.listdir(orig):
        if not f.endswith(".zip.so"): shutil.copy(f"{orig}/{f}", lib)
    with zipfile.ZipFile(f"{orig}/lib{nome}.zip.so") as e, zipfile.ZipFile(f"{lib}/lib{nome}.zip.so", "w", zipfile.ZIP_DEFLATED) as s:
        links = []
        for i in e.infolist():
            if i.is_dir(): continue
            d = e.read(i)
            if stat.S_ISLNK(i.external_attr >> 16): links.append(f"{i.filename}\t{d.decode()}")
            else: s.writestr(i.filename, d)
        s.writestr("links.txt", "\n".join(links))
with zipfile.ZipFile("assets/ytdlp", "w", zipfile.ZIP_DEFLATED) as z:
    z.writestr("__main__.py", "import yt_dlp\nyt_dlp.main()\n")
    for p in ("yt_dlp", "yt_dlp_ejs"):
        for r, ds, fs in os.walk(f"{pk}/{p}"):
            ds[:] = [x for x in ds if x != "__pycache__"]
            for f in fs: c = os.path.join(r, f); z.write(c, os.path.relpath(c, pk))
with zipfile.ZipFile("assets/imagens", "w", zipfile.ZIP_DEFLATED) as z:
    z.write("imagens.py", "__main__.py")
    for p in ("gallery_dl", "requests", "urllib3", "idna", "certifi", "charset_normalizer"):
        for r, ds, fs in os.walk(f"{pk}/{p}"):
            ds[:] = [x for x in ds if x != "__pycache__"]
            for f in fs:
                if not f.endswith((".so", ".pyi")): c = os.path.join(r, f); z.write(c, os.path.relpath(c, pk))
with open(f"{pk}/yt_dlp/version.py") as v, open("assets/ytdlp.versao", "w") as s:
    s.write(next(l.split("'")[1] for l in v if l.startswith("__version__")))
