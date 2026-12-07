# Casdoor sign-in theme (VHP)

Gives Casdoor's sign-in page the look of the VHP apps (the Voror theme, `D:\VHP\voror\themes\ui`,
2026-12-07) instead of Casdoor's own:

- navy `#04466b` and white in light mode, navy-black in dark mode (Casdoor's light/dark toggle), Lato, the VHP tree
  logo and the network motif;
- a navy band across the top of the page, with the "Sign in" card on it;
- on wide screens (1024 px and up), a navy side panel ("Voror Health Platform") next to the form;
- on phones, the form alone on white (navy-black in dark mode) with the logo above it;
- the footer "Voror Health Platform · Voror Health Technologies Ltd" instead of "Powered by Casdoor";
- Password as the only sign-in method (no Code / WebAuthn / Face ID tabs).

It is all Casdoor configuration: application and organisation fields plus a few static files. Casdoor itself is not
modified, and users, roles, secrets and tokens are not touched. The vhp-demo test system applies the same files on
install (`vhp-demo/templates/casdoor-brand/`, `vhp-demo/tools/casdoor-theme.sh`).

The canonical copy is `D:\VHP\voror\themes\casdoor`: change the files there and run `D:\VHP\voror\themes\sync.sh`, which copies
them into `vhp-datasteward/frontend/casdoor theme/` and `vhp-demo/templates/casdoor-brand/`. Don't edit those copies.

The first version (navy and slate, Inter) was checked on Casdoor **v4.26.0** (the vhp-demo Docker box, 2026-12-02):
desktop light and dark, phone, and the forgot-password page. The Voror restyle (2026-12-07) sets Casdoor's own colour
variables (shadcn `--primary`, `--card`, `--border`..., read from the v4.26 stylesheet) and keeps the same class
names; it has **not yet been checked on a real Casdoor page** (step 3).

## What is in this folder

| File | What it is |
|---|---|
| `brand/` | files to serve over https: `vhp-logo-navy.png` (logo), `vhp-logo-white.png` (side panel, dark mode), `favicon.png`, Lato `lato-latin-{300,400,700}-normal.woff2` (SIL Open Font License, `Lato-OFL.txt`) |
| `form.css` | the stylesheet: Casdoor's **Form CSS** and **Form CSS (mobile)** |
| `side.html` | the side panel: **Form side HTML** |
| `footer.html` | the footer: **Footer HTML** |
| `casdoor-theme.py` | fills in `{{BRAND_URL}}` and writes either SQL (`sql`) or the finished values for the console (`render`). Python 3, no packages; it only prints |
| `nginx-vhp-brand.conf` | nginx location that serves `brand/` |

`{{BRAND_URL}}` in the templates is the https address that serves `brand/`. Casdoor's logo and favicon fields are
200-character URL columns, so the images can't be embedded; they have to be served from somewhere.

## Before you start

1. **Casdoor version.** Open Casdoor's admin console and check the version (or `casdoor --version`, or the release
   you deployed). The CSS targets the class names of Casdoor v4.26 (`login-background`, `login-panel`, `side-image`,
   `login-form`, `login-logo-box`, `login-button`, `#footer`). On an older Casdoor (the 1.x/2.x antd front end) the
   CSS will not match. Nothing breaks, but the page keeps most of Casdoor's look; tell us and the CSS can be
   adapted.
2. **Which organisation and applications.** On live, list them in the console (Organizations, Applications). By
   default the script themes every organisation except `built-in` and every application in them. Use `--org` to name
   the organisation(s), and `--app` if only some applications should change.
3. **Back up the two tables** (the rollback below uses this):
   ```bash
   mysqldump --single-transaction <casdoor db> application organization > casdoor-before-theme-$(date +%F).sql
   ```
   `<casdoor db>` is the database in Casdoor's `conf/app.conf` (`dbName`, default `casdoor`).

## 1. Serve the brand files

The files must be on **https** (the sign-in page is https, and browsers block http images and fonts on it). The
simplest place is the nginx that already fronts Casdoor, so the files share Casdoor's address:

```bash
sudo install -d -m 0755 /var/www/vhp/vhp-brand
sudo install -m 0644 brand/* /var/www/vhp/vhp-brand/
# add nginx-vhp-brand.conf inside Casdoor's server { } block, above "location /", then:
sudo nginx -t && sudo systemctl reload nginx
curl -sI https://<casdoor host>[:port]/vhp-brand/vhp-logo-navy.png | head -1     # expect 200
```

The brand URL is then `https://<casdoor host>[:port]/vhp-brand`. Any other https host works too (another web
server, a bucket), as long as it serves the four files with their normal content types and the font is allowed
cross-origin (`Access-Control-Allow-Origin`) if it is not on Casdoor's own host.

## 2. Apply the theme

Either run the SQL (A) or type it into the console (B). Both set the same fields.

### A. With SQL (quickest, repeatable)

```bash
python3 casdoor-theme.py sql --brand-url https://<casdoor host>[:port]/vhp-brand --org voror > vhp-theme.sql
less vhp-theme.sql                                   # check the WHERE clauses name the right organisation
mysql <casdoor db> < vhp-theme.sql                   # prints the applications it changed
sudo systemctl restart casdoor                       # or restart the Casdoor container
```

Run it again whenever you change a template, or after adding an application in the console. It is safe to repeat.
It writes into Casdoor's database directly because Casdoor's `init_data.json` never updates an application that
already exists.

### B. In the Casdoor console

```bash
python3 casdoor-theme.py render --brand-url https://<casdoor host>[:port]/vhp-brand --out rendered
```

This writes `rendered/form.css`, `side.html`, `footer.html` and `fields.txt`. Then, signed in to the console as an
admin, for **each application** (Applications → Edit) set:

| Field | Value |
|---|---|
| Title | `Voror Health Platform` |
| Logo / Logo (dark) / Favicon | the URLs in `fields.txt` |
| Form CSS, Form CSS (mobile) | paste `rendered/form.css` (including the `<style>` tags) |
| Form position | the side-panel option (stored as `formOffset` 4) |
| Form side HTML | paste `rendered/side.html` |
| Footer HTML | paste `rendered/footer.html` |
| Theme | custom: primary colour `#04466b`, border radius 6, compact off |
| Signin methods | Password only (remove Verification code, WebAuthn, Face ID) |

Save each one. For **the organisation** (Organizations → Edit), set the same Logo, Logo (dark), Favicon and Theme.
Field labels can differ a little between Casdoor versions.

## 3. Check it

Open any app's sign-in (for example DataSteward, which sends you to Casdoor) or
`https://<casdoor host>[:port]/login/<organisation>`, and do a hard refresh:

- side panel with the white logo at 1024 px and wider, form only on a narrow window;
- "Sign in" heading once (Lato Light), only the Password form, navy Sign In button, VHP footer;
- the light/dark toggle at the top right: in dark mode the page and the card turn navy-black, the fields and links
  stay readable and the button turns sky blue;
- *Forgot password?* opens a page with the same look and no "Sign in" heading;
- sign in for real once, and check that a service still gets a token (the OAuth password grant does not depend on
  the sign-in methods, but check anyway).

If the logo is missing, the brand URL is not reachable from the browser: open it directly.

## Rollback

Restore the two tables from the backup and restart Casdoor:

```bash
mysql <casdoor db> < casdoor-before-theme-<date>.sql
sudo systemctl restart casdoor
```

The backup holds whole tables. Don't restore it if applications or organisations were changed in the console after
the backup was taken: clear the fields instead (empty Form CSS, Form CSS (mobile), Form side HTML and Footer HTML,
Form position back to centre, and the old logo, favicon and sign-in methods).

## Changing it

- Colours, sizes and layout: `form.css`. Panel text: `side.html`. Footer text: `footer.html`. Then run step 2 again.
- New logo: replace the PNGs in `brand/` (same names; white and navy versions with a transparent background, about
  192 px square), copy them to the server again, and hard-refresh (nginx tells browsers to cache them for a day).
- After a Casdoor upgrade, repeat step 3. If Casdoor renames its classes, the parts that no longer match fall back to
  Casdoor's look; nothing stops working.
- Casdoor's admin console sign-in (`built-in` / `app-built-in`) is left alone on purpose. Add `--org built-in` only
  if you want that themed too.
