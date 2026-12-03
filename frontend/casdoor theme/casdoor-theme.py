#!/usr/bin/env python3
"""VHP look for Casdoor's sign-in page (Casdoor v4.26). See README.md in this folder.

  python3 casdoor-theme.py sql    --brand-url https://login.example.org/vhp-brand [--org voror ...] [--app NAME ...]
  python3 casdoor-theme.py render --brand-url https://login.example.org/vhp-brand --out DIR

sql     writes SQL for Casdoor's own database (MySQL) to stdout: every chosen application gets the stylesheet, side
        panel, footer, logos, favicon, title, theme colour and Password as its only sign-in method; every chosen
        organisation gets the logos, favicon and theme colour. Without --org, every organisation except built-in
        (Casdoor's admin console keeps its own look). --app limits the applications further.
render  writes the same values as files in DIR (form.css, side.html, footer.html, fields.txt), for pasting into the
        Casdoor console instead.

--brand-url is where the files in brand/ are served from (https, no trailing slash needed). Nothing is sent anywhere:
the script only prints.
"""
import argparse
import json
import os
import re
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
TITLE = "Voror Health Platform"
THEME = {"themeType": "default", "colorPrimary": "#04466b", "borderRadius": 6, "isCompact": False, "isEnabled": True}
# Casdoor v4.26 shows a tab for every listed method (WebAuthn and Face ID too, even with rule "None"), and
# "Verification code" needs an email/SMS provider.
SIGNIN_METHODS = [{"name": "Password", "displayName": "Password", "rule": "All"}]
NAME = re.compile(r"^[A-Za-z0-9_.@-]+$")


def template(name, brand):
    return open(os.path.join(HERE, name), encoding="utf-8").read().replace("{{BRAND_URL}}", brand).strip()


def q(value):
    """A MySQL string literal (default sql_mode: backslash escapes on)."""
    return "'" + str(value).replace("\\", "\\\\").replace("'", "''").replace("\n", "\\n") + "'"


def values(brand):
    v = {
        "logo": f"{brand}/vhp-logo-navy.png",
        "logo_dark": f"{brand}/vhp-logo-white.png",
        "favicon": f"{brand}/favicon.png",
        "form_css": template("form.css", brand),
        "form_side_html": template("side.html", brand),
        "footer_html": template("footer.html", brand),
        "theme_data": json.dumps(THEME),
        "signin_methods": json.dumps(SIGNIN_METHODS),
    }
    for k in ("logo", "logo_dark", "favicon"):
        if len(v[k]) > 200:
            sys.exit(f"{v[k]} is longer than Casdoor's 200-character {k} column: use a shorter --brand-url")
    return v


def in_list(column, names):
    return f"{column} IN ({', '.join(q(n) for n in names)})"


def sql(args, v):
    apps_where = [in_list("organization", args.org) if args.org else "organization <> 'built-in'"]
    if args.app:
        apps_where.append(in_list("name", args.app))
    orgs_where = in_list("name", args.org) if args.org else "name <> 'built-in'"
    print("-- VHP Casdoor sign-in theme (casdoor-theme.py). Run against Casdoor's database, then restart Casdoor.")
    print("SET NAMES utf8mb4;")
    print("UPDATE application SET "
          f"title = {q(TITLE)}, logo = {q(v['logo'])}, logo_dark = {q(v['logo_dark'])}, favicon = {q(v['favicon'])}, "
          f"form_css = {q(v['form_css'])}, form_css_mobile = {q(v['form_css'])}, form_offset = 4, "
          f"form_side_html = {q(v['form_side_html'])}, footer_html = {q(v['footer_html'])}, "
          f"theme_data = {q(v['theme_data'])}, signin_methods = {q(v['signin_methods'])} "
          f"WHERE {' AND '.join(apps_where)};")
    if not args.app:
        print("UPDATE organization SET "
              f"logo = {q(v['logo'])}, logo_dark = {q(v['logo_dark'])}, favicon = {q(v['favicon'])}, "
              f"theme_data = {q(v['theme_data'])} WHERE {orgs_where};")
    print(f"SELECT organization, name, form_offset FROM application WHERE {' AND '.join(apps_where)};")


def render(args, v):
    os.makedirs(args.out, exist_ok=True)
    for name, key in (("form.css", "form_css"), ("side.html", "form_side_html"), ("footer.html", "footer_html")):
        with open(os.path.join(args.out, name), "w", encoding="utf-8", newline="\n") as f:
            f.write(v[key] + "\n")
    with open(os.path.join(args.out, "fields.txt"), "w", encoding="utf-8", newline="\n") as f:
        f.write(f"""Casdoor console values (README.md "In the Casdoor console")

Application:
  Title ................ {TITLE}
  Logo ................. {v['logo']}
  Logo (dark) .......... {v['logo_dark']}
  Favicon .............. {v['favicon']}
  Form CSS ............. contents of form.css
  Form CSS (mobile) .... contents of form.css
  Form position ........ Enable side panel (formOffset 4)
  Form side HTML ....... contents of side.html
  Footer HTML .......... contents of footer.html
  Theme ................ custom: primary colour #04466b, border radius 6, not compact
  Signin methods ....... Password only (remove Verification code, WebAuthn, Face ID)

Organisation:
  Logo / Logo (dark) / Favicon as above; Theme as above
""")
    print(f"wrote form.css, side.html, footer.html and fields.txt to {args.out}")


def main():
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("mode", choices=["sql", "render"])
    p.add_argument("--brand-url", required=True, help="https URL that serves the files in brand/")
    p.add_argument("--org", action="append", default=[], help="organisation to theme (repeatable)")
    p.add_argument("--app", action="append", default=[], help="only these applications (repeatable)")
    p.add_argument("--out", help="render: folder for the filled-in files")
    args = p.parse_args()
    if not args.brand_url.startswith("https://"):
        p.error("--brand-url must be https://... (the sign-in page is https, so the files must be too)")
    for n in args.org + args.app:
        if not NAME.match(n):
            p.error(f"unexpected characters in name {n!r}")
    if "built-in" in args.org:
        print("warning: theming built-in changes Casdoor's admin console sign-in too", file=sys.stderr)
    if args.mode == "render" and not args.out:
        p.error("render needs --out DIR")
    v = values(args.brand_url.rstrip("/"))
    (sql if args.mode == "sql" else render)(args, v)


if __name__ == "__main__":
    main()
