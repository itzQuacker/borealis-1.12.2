"""Assemble an Eaglercraft offline .html (en_US) from template + classes.js + assets.epk.
Mirrors what MakeOfflineDownload.jar does for the single-file en_US output."""
import base64, sys, datetime
template, classes, epk, out = sys.argv[1:5]
date = sys.argv[5] if len(sys.argv) > 5 else datetime.date.today().strftime("%m/%d/%Y")
t = open(template, encoding="utf-8").read()
js = open(classes, encoding="utf-8").read()
if js.startswith('"use strict";'):
    js = js[len('"use strict";'):]
uri = '"data:application/octet-stream;base64,' + base64.b64encode(open(epk, "rb").read()).decode() + '"'
import os
variant = os.environ.get("VARIANT")
if variant:
    t = t.replace('worldsDB: "worlds"', 'worldsDB: "worlds",\n            borealisVariant: "%s"' % variant)
    if os.environ.get("PAGE_TITLE"):
        import re
        t = re.sub(r"<title>.*?</title>", "<title>%s</title>" % os.environ["PAGE_TITLE"], t, count=1)
html = t.replace("${date}", date).replace("${assets_epk}", uri).replace("${classes_js}", js)
open(out, "w", encoding="utf-8").write(html)
print("wrote", out, len(html), "chars")
