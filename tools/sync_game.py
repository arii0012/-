#!/usr/bin/env python3
"""Синхронизация игрового билда в assets Android-проекта.

Берёт однофайловый HTML-билд игры «The Architect’s Future», скачивает и встраивает
шрифты Manrope/Unbounded (латиница + кириллица) в base64, убирает внешние
ссылки на Google Fonts и кладёт результат в app/src/main/assets/index.html.

Запуск:
    python tools/sync_game.py путь/к/arhitektor-sudby.html
"""
import base64
import os
import re
import sys
import urllib.request

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "app", "src", "main", "assets", "index.html")

UA = (
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
    "(KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
)
CSS_URL = (
    "https://fonts.googleapis.com/css2?"
    "family=Manrope:wght@400;500;600;700;800&"
    "family=Unbounded:wght@500;600;700&display=swap"
)


def fetch(url: str) -> bytes:
    req = urllib.request.Request(url, headers={"User-Agent": UA})
    with urllib.request.urlopen(req, timeout=60) as resp:
        return resp.read()


def embedded_fonts_css() -> str:
    css = fetch(CSS_URL).decode("utf-8")
    parts = re.split(r"/\*\s*([a-z\-]+)\s*\*/", css)
    out = []
    used = 0
    total = 0
    i = 1
    while i + 1 < len(parts):
        subset = parts[i].strip()
        body = parts[i + 1]
        m = re.search(r"@font-face\s*\{.*?\}", body, re.S)
        if m and subset in ("cyrillic", "latin"):
            block = m.group(0)
            url_m = re.search(
                r"url\((https://[^)]+\.woff2)\)\s*format\(['\"]woff2['\"]\)",
                block,
            )
            if url_m:
                data = fetch(url_m.group(1))
                total += len(data)
                used += 1
                b64 = base64.b64encode(data).decode("ascii")
                nb = block.replace(
                    url_m.group(0),
                    f"url(data:font/woff2;base64,{b64}) format('woff2')",
                )
                out.append(f"/* {subset} */\n{nb}")
        i += 2
    print(f"fonts embedded: {used}, source bytes: {total}")
    return '<style id="fonts-inline">\n' + "\n".join(out) + "\n</style>\n"


def main() -> int:
    if len(sys.argv) != 2:
        print("usage: python tools/sync_game.py <source.html>")
        return 2
    src = sys.argv[1]
    with open(src, encoding="utf-8") as f:
        html = f.read()

    inline = embedded_fonts_css()
    html = re.sub(
        r'<link rel="preconnect" href="https://fonts\.googleapis\.com">\s*', "", html
    )
    html = re.sub(
        r'<link rel="preconnect" href="https://fonts\.gstatic\.com" crossorigin>\s*',
        "",
        html,
    )
    html = re.sub(
        r'<link href="https://fonts\.googleapis\.com/css2[^"]*" rel="stylesheet">\s*',
        "",
        html,
    )
    if "fonts.googleapis.com" in html or "fonts.gstatic.com" in html:
        print("ERROR: external font references remain", file=sys.stderr)
        return 1
    if "<style>" not in html:
        print("ERROR: <style> block not found", file=sys.stderr)
        return 1
    html = html.replace("<style>", inline + "<style>", 1)
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    with open(OUT, "w", encoding="utf-8", newline="\n") as f:
        f.write(html)
    print(f"written: {OUT} ({os.path.getsize(OUT)} bytes)")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
