"""Builds the bookmarklet and the install page from borealis-lite.user.js."""
import html, os, re, urllib.parse
here = os.path.dirname(os.path.abspath(__file__))
src = open(os.path.join(here, 'borealis-lite.user.js'), encoding='utf-8').read()
code = re.sub(r'^// ==UserScript==.*?// ==/UserScript==\s*', '', src, flags=re.S)
url = 'javascript:' + urllib.parse.quote(code, safe="()';,/?:@&=+$!*~-_.")
open(os.path.join(here, 'borealis-lite-bookmarklet.txt'), 'w', encoding='utf-8').write(url)
page = open(os.path.join(here, 'install_template.html'), encoding='utf-8').read().replace('%%BOOKMARKLET%%', html.escape(url, quote=True))
open(os.path.join(here, 'Borealis_Lite_Install.html'), 'w', encoding='utf-8').write(page)
print('bookmarklet', len(url), 'chars')
