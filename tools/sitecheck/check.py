# Verifica dei siti delle catene candidate per il catalogo (eseguito da GitHub Actions).
# Per ogni dominio: indirizzo finale, titolo, theme-color, icone dichiarate, frasi che citano
# tessere/carte fedeltà (homepage e pagine collegate che ne parlano) e colore dell'icona calcolato
# con lo stesso algoritmo dell'app (image.IconColors). Uso: python check.py candidates.txt report.md
# candidates.txt: una riga per catena, "Nome | dominio1 dominio2 ...".
import html, io, re, sys, urllib.parse, urllib.request
from html.parser import HTMLParser

UA = 'CantaCard-catalog-tools (+https://github.com/LoLler111/CantaCard)'
KEYWORDS = re.compile(r'(carta fedelt\w*|fidelity|fedelt\w*|tessera|\bcard\b|raccolta punti|punti fedelt\w*|carta \w+|app)', re.I)
LINK_HINT = re.compile(r'(fedelt|fidelity|card|carta|tessera|vantaggi|punti|club|app)', re.I)


def fetch(url, limit=512 * 1024):
    req = urllib.request.Request(url, headers={'User-Agent': UA, 'Accept-Language': 'it'})
    with urllib.request.urlopen(req, timeout=20) as r:
        return r.geturl(), r.status, r.headers.get('Content-Type', ''), r.read(limit)


class Page(HTMLParser):
    def __init__(self):
        super().__init__(convert_charrefs=True)
        self.title, self.theme, self.icons, self.links, self.text, self._in = '', None, [], [], [], None
        self._href = None

    def handle_starttag(self, tag, attrs):
        a = {k: (v or '') for k, v in attrs}
        if tag == 'title':
            self._in = 'title'
        elif tag in ('script', 'style', 'noscript'):
            self._in = 'skip'
        elif tag == 'meta' and a.get('name', '').lower() == 'theme-color':
            self.theme = a.get('content')
        elif tag == 'meta' and a.get('property', '').lower() == 'og:image':
            self.icons.append(('og:image', a.get('content', '')))
        elif tag == 'link' and a.get('href'):
            rel = a.get('rel', '').lower()
            if 'icon' in rel or rel == 'manifest':
                self.icons.append((rel + (' ' + a['sizes'] if a.get('sizes') else ''), a['href']))
        elif tag == 'a' and a.get('href'):
            self._href = a['href']

    def handle_endtag(self, tag):
        if tag in ('title', 'script', 'style', 'noscript'):
            self._in = None
        if tag == 'a':
            self._href = None

    def handle_data(self, data):
        if self._in == 'title':
            self.title += data
        elif self._in != 'skip':
            t = ' '.join(data.split())
            if t:
                self.text.append(t)
                if self._href:
                    self.links.append((self._href, t))


def snippets(text, n=8):
    out, seen = [], set()
    for m in KEYWORDS.finditer(text):
        s = text[max(0, m.start() - 80): m.end() + 80].strip()
        key = s[:60].lower()
        if key not in seen:
            seen.add(key)
            out.append(s)
        if len(out) >= n:
            break
    return out


# --- colore dell'icona: copia di image.IconColors.dominant ---
HUE_BINS, MIN_ALPHA, MIN_VALUE, MIN_SAT, MIN_COLORED = 24, 128, 48, 0.28, 0.04


def hsv(r, g, b):
    mx, mn = max(r, g, b), min(r, g, b)
    if mx < MIN_VALUE:
        return None
    d = mx - mn
    s = d / mx
    if s < MIN_SAT:
        return None
    if mx == r:
        h = 60 * (((g - b) / d) % 6)
    elif mx == g:
        h = 60 * ((b - r) / d + 2)
    else:
        h = 60 * ((r - g) / d + 4)
    return min(HUE_BINS - 1, max(0, int(h / 360 * HUE_BINS))), s


def dominant(img):
    from PIL import Image
    img = img.convert('RGBA')
    img.thumbnail((64, 64))
    px = list(img.getdata())
    weight = [0.0] * HUE_BINS
    opaque = colored = 0
    for r, g, b, a in px:
        if a < MIN_ALPHA:
            continue
        opaque += 1
        hv = hsv(r, g, b)
        if hv:
            colored += 1
            weight[hv[0]] += hv[1]
    if not opaque or colored < opaque * MIN_COLORED:
        return None
    around = lambda i: weight[i] + 0.5 * (weight[(i + 1) % HUE_BINS] + weight[(i - 1) % HUE_BINS])
    best = max(range(HUE_BINS), key=around)
    R = G = B = T = 0.0
    for r, g, b, a in px:
        if a < MIN_ALPHA:
            continue
        hv = hsv(r, g, b)
        if not hv or min((hv[0] - best) % HUE_BINS, (best - hv[0]) % HUE_BINS) > 1:
            continue
        w = hv[1] ** 2
        R, G, B, T = R + r * w, G + g * w, B + b * w, T + w
    return '#%02X%02X%02X' % (round(R / T), round(G / T), round(B / T)) if T else None


def icon_color(base, href):
    from PIL import Image
    url = urllib.parse.urljoin(base, href)
    if url.lower().split('?')[0].endswith('.svg'):
        return url, 'SVG (scartata)'
    try:
        _, _, ctype, data = fetch(url, 2 * 1024 * 1024)
        if 'svg' in ctype:
            return url, 'SVG (scartata)'
        img = Image.open(io.BytesIO(data))
        return url, f'{img.size[0]}×{img.size[1]} colore {dominant(img)}'
    except Exception as e:
        return url, f'errore: {e}'


def check(name, domains, out):
    out.append(f'## {name}\n')
    for d in domains:
        for url in (f'https://{d}/', f'https://www.{d}/'):
            try:
                final, status, _, body = fetch(url)
            except Exception as e:
                out.append(f'- `{url}`: **errore** {e}')
                continue
            p = Page()
            p.feed(body.decode('utf-8', 'replace'))
            text = ' '.join(p.text)
            out.append(f'- `{url}` → `{final}` ({status}), titolo: "{" ".join(p.title.split())}", theme-color: {p.theme}')
            for rel, href in p.icons[:8]:
                if rel == 'manifest':
                    out.append(f'  - manifest: {urllib.parse.urljoin(final, href)}')
                else:
                    u, info = icon_color(final, href)
                    out.append(f'  - icona {rel}: {u} — {info}')
            u, info = icon_color(final, '/favicon.ico')
            out.append(f'  - /favicon.ico — {info}')
            out.append('  - frasi nella homepage:')
            for s in snippets(text):
                out.append(f'    - «{s}»')
            followed = 0
            host = urllib.parse.urlparse(final).netloc
            for href, label in p.links:
                if followed >= 4 or not LINK_HINT.search(href + ' ' + label):
                    continue
                link = urllib.parse.urljoin(final, href)
                if urllib.parse.urlparse(link).netloc != host:
                    continue
                followed += 1
                try:
                    f2, st2, _, b2 = fetch(link)
                    p2 = Page()
                    p2.feed(b2.decode('utf-8', 'replace'))
                    out.append(f'  - pagina collegata "{label[:60]}" `{f2}` ({st2}):')
                    for s in snippets(' '.join(p2.text), 5):
                        out.append(f'    - «{s}»')
                except Exception as e:
                    out.append(f'  - pagina collegata `{link}`: errore {e}')
            break  # un indirizzo funzionante per dominio basta
    out.append('')


def main():
    src, dst = sys.argv[1], sys.argv[2]
    out = ['# Verifica dei siti delle catene candidate\n']
    for line in open(src, encoding='utf-8'):
        line = line.strip()
        if not line or line.startswith('#'):
            continue
        name, doms = [x.strip() for x in line.split('|', 1)]
        check(name, doms.split(), out)
    open(dst, 'w', encoding='utf-8').write('\n'.join(out) + '\n')


if __name__ == '__main__':
    main()
