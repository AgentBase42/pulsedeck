#!/usr/bin/env python3
"""Builds the web copies of the legal documents from the files the app ships.

Run from the repo root after editing app/src/main/assets/legal, then upload docs/web to your site:
    python3 scripts/build_legal_pages.py
"""
import html
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
SOURCE = ROOT / "app/src/main/assets/legal"
OUT = ROOT / "docs/web"
PAGES = {"privacy-policy": "Privacy policy", "terms": "Terms of use"}

# No scripts, web fonts or cookies, so the pages themselves need no cookie banner.
TEMPLATE = """<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>{title} | PulseDeck</title>
<style>
body {{ font: 1.0625rem/1.6 system-ui, sans-serif; color: #16191d; background: #fff; margin: 0; }}
main, footer {{ max-width: 42rem; margin: 0 auto; padding: 2rem 1.25rem; }}
h1 {{ line-height: 1.2; }}
h2 {{ margin-top: 2rem; line-height: 1.3; }}
a {{ color: #0b57d0; }}
a:focus-visible {{ outline: 3px solid #0b57d0; outline-offset: 2px; }}
</style>
</head>
<body>
<main>
{body}
</main>
<footer><nav aria-label="Legal pages">{links}</nav></footer>
</body>
</html>
"""


def render(source: str) -> str:
    out, in_list = [], False
    for line in filter(None, map(str.strip, source.splitlines())):
        bullet = line.startswith("- ")
        if bullet != in_list:
            out.append("<ul>" if bullet else "</ul>")
            in_list = bullet
        if bullet:
            out.append(f"<li>{html.escape(line[2:])}</li>")
        elif line.startswith("## "):
            out.append(f"<h2>{html.escape(line[3:])}</h2>")
        elif line.startswith("# "):
            out.append(f"<h1>{html.escape(line[2:])}</h1>")
        else:
            out.append(f"<p>{html.escape(line)}</p>")
    if in_list:
        out.append("</ul>")
    return "\n".join(out)


OUT.mkdir(parents=True, exist_ok=True)
links = " | ".join(f'<a href="{name}.html">{title}</a>' for name, title in PAGES.items())
for name, title in PAGES.items():
    body = render((SOURCE / f"{name}.md").read_text(encoding="utf-8"))
    (OUT / f"{name}.html").write_text(TEMPLATE.format(title=title, body=body, links=links), encoding="utf-8")
    print(f"docs/web/{name}.html")
