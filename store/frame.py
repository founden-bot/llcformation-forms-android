"""Google Play's pictures: frame.py <shots dir> <out dir>. Each screen gets its headline above it on a 1080 x 1920 page, drawn by Chrome."""
import base64, html, json, os, re, subprocess, sys, tempfile
SHOTS, OUT = sys.argv[1:3]
HERE = os.path.dirname(os.path.abspath(__file__))
FONT = '"Public Sans","Noto Sans","Noto Sans CJK JP","Noto Sans Arabic","Noto Sans Devanagari","Noto Sans Bengali",sans-serif'
def draw(page, out, w, h):
    with tempfile.NamedTemporaryFile("w", suffix=".html", delete=False) as f: f.write(page)
    subprocess.run(["google-chrome", "--headless=new", "--no-sandbox", "--hide-scrollbars", "--force-device-scale-factor=1", f"--window-size={w},{h}", f"--screenshot={out}", "file://" + f.name], check=True, capture_output=True, timeout=90)
    subprocess.run(["convert", out, "-crop", f"{w}x{h}+0+0", "+repage", "-background", "white", "-alpha", "remove", "-alpha", "off", out], check=True)
def quiet_bar(src):
    # The test phone's own clock and icons are left out of the picture.
    out = tempfile.mktemp(suffix=".png"); tint = subprocess.run(["convert", src, "-format", "%[pixel:p{540,6}]", "info:"], check=True, capture_output=True, text=True).stdout
    subprocess.run(["convert", src, "-fill", tint, "-draw", "rectangle 0,0 1080,112", out], check=True); return out
data = lambda p: "data:image/png;base64," + base64.b64encode(open(p, "rb").read()).decode()
# A form's name never breaks over two lines, also straight after an Arabic, Japanese or Korean letter.
whole = lambda words: re.sub(r"(?<![A-Za-z0-9])[A-Z0-9]+-[A-Z0-9]+(?![A-Za-z0-9])", r'<span style="white-space:nowrap">\g<0></span>', html.escape(words))
os.makedirs(OUT, exist_ok=True)
SETS = {
    # The US and US Spanish listings lead with the W-9, every other one with the W-8BEN.
    "us": (("1-signed", "A signed W-9 in two minutes"), ("2-forms", "The IRS's own forms, in plain words"), ("3-w9", "Say who is paid. It picks the right box."), ("4-sign", "Sign with your finger"), ("5-nec", "A 1099-NEC for every freelancer"), ("6-saved", "Send it again any time"), ("7-ss4", "Apply for an EIN from abroad")),
    "abroad": (("9-w8ben", "Paid by a US client? Your W-8BEN as a PDF"), ("9-w8ben-questions", "Plain questions, the right line"), ("2-forms", "The IRS's own forms, in plain words"), ("7-ss4", "Apply for an EIN from abroad"), ("4-sign", "A W-9 is signed with your finger"), ("6-saved", "Send it again any time")),
}
# In the US the Spanish listing leads with the W-9 too, whose questions are in Spanish.
SETS["es-US"] = (("es-signed", "Un W-9 firmado en dos minutos"), ("es-forms", "Los formularios del IRS, en palabras sencillas"), ("es-w9", "Di a quién le pagan. La casilla correcta sale sola."), ("es-sign", "Firma con el dedo"), ("es-nec", "Un 1099-NEC para cada trabajador independiente"), ("es-w8ben", "¿Fuera de EE.\u00a0UU.? Tu W-8BEN en PDF"))
# Every language the app speaks leads with the W-8BEN in it; the pictures that follow show forms that ask in English.
WORDS = json.load(open(HERE + "/picture-words.json"))
for lang, (paid, questions, forms, *_) in WORDS.items(): SETS[lang] = ((f"{lang}-w8ben", paid), (f"{lang}-w8ben-questions", questions), (f"{lang}-forms", forms))
LANG = {"us": "en", "abroad": "en", "es-US": "es"}
# Japanese breaks only where picture-words.json marks the end of a phrase, Korean only between words.
def head(lang): return f'<!doctype html><html lang="{lang}" dir="{"rtl" if lang in ("ar", "ur") else "ltr"}"><meta charset="utf-8"><style>html:lang(ja),html:lang(ko){{word-break:keep-all}}</style>'
for folder, name, words, place in ((f, n, w, i) for f, all in SETS.items() for i, (n, w) in enumerate(all, 1)):
    os.makedirs(f"{OUT}/{folder}", exist_ok=True)
    src = f"{SHOTS}/{name}.png"
    if not os.path.exists(src): continue
    draw(head(LANG.get(folder, folder)) + f'''<style>*{{margin:0;box-sizing:border-box}}html,body{{width:1080px;height:1920px;overflow:hidden;background:#E4E4E7;font-family:{FONT}}}
h1{{height:300px;padding:30px 80px 0;display:flex;align-items:center;justify-content:center;text-align:center;font-size:76px;line-height:1.14;font-weight:700;letter-spacing:-0.02em;color:#18181B;text-wrap:balance}}html:not([lang=en]) h1{{font-size:64px;letter-spacing:0}}
.p{{width:860px;margin:0 auto;border-radius:56px;border:12px solid #18181B;overflow:hidden;background:#18181B}}.p img{{display:block;width:100%}}</style><h1><div>{whole(words)}</div></h1><div class="p"><img src="{data(quiet_bar(src))}"></div></html>''', f"{OUT}/{folder}/{place}-{name.removeprefix(folder + '-') if folder in WORDS else name.split('-', 1)[1]}.png", 1080, 1920)
SMALL = "A few plain questions, and the PDF is ready to send. Free, and nothing you type leaves the phone."
for folder, line, small in (("us", "W-9 and 1099 forms, filled in on your phone", SMALL), ("abroad", "W-8BEN and W-9 forms, filled in on your phone", SMALL), ("es-US", "Formularios W-9 y 1099, llenados en tu teléfono", WORDS["es"][4]), *((lang, w[3], w[4]) for lang, w in WORDS.items())): draw(head(LANG.get(folder, folder)) + f'''<style>*{{margin:0;box-sizing:border-box}}html,body{{width:1024px;height:500px;overflow:hidden;background:#F4F4F5;font-family:{FONT}}}
body{{display:flex;align-items:center;gap:56px;padding:0 72px}}img{{width:220px;height:220px;border-radius:50px;flex:none}}h1{{font-size:56px;line-height:1.14;font-weight:700;color:#18181B;text-wrap:balance}}p{{margin-top:18px;font-size:27px;line-height:1.4;color:#52525B;text-wrap:pretty}}</style>
<img src="{data(HERE + "/icon-512.png")}"><div><h1>{whole(line)}</h1><p>{html.escape(small)}</p></div></html>''', f"{OUT}/{folder}/feature.png", 1024, 500)
print({f: sorted(os.listdir(f"{OUT}/{f}")) for f in SETS})
