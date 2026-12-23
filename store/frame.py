"""Google Play's pictures: frame.py <shots dir> <out dir>. Each screen gets its headline above it on a 1080 x 1920 page, drawn by Chrome."""
import base64, html, os, subprocess, sys, tempfile
SHOTS, OUT = sys.argv[1:3]
HERE = os.path.dirname(os.path.abspath(__file__))
FONT = '"Public Sans","Noto Sans",sans-serif'
def draw(page, out, w, h):
    with tempfile.NamedTemporaryFile("w", suffix=".html", delete=False) as f: f.write(page)
    subprocess.run(["google-chrome", "--headless=new", "--no-sandbox", "--hide-scrollbars", "--force-device-scale-factor=1", f"--window-size={w},{h}", f"--screenshot={out}", "file://" + f.name], check=True, capture_output=True, timeout=90)
    subprocess.run(["convert", out, "-crop", f"{w}x{h}+0+0", "+repage", "-background", "white", "-alpha", "remove", "-alpha", "off", out], check=True)
def quiet_bar(src):
    # The test phone's own clock and icons are left out of the picture.
    out = tempfile.mktemp(suffix=".png"); tint = subprocess.run(["convert", src, "-format", "%[pixel:p{540,6}]", "info:"], check=True, capture_output=True, text=True).stdout
    subprocess.run(["convert", src, "-fill", tint, "-draw", "rectangle 0,0 1080,112", out], check=True); return out
data = lambda p: "data:image/png;base64," + base64.b64encode(open(p, "rb").read()).decode()
os.makedirs(OUT, exist_ok=True)
for name, words in (("1-signed", "A signed W-9 in two minutes"), ("2-forms", "The IRS's own forms, in plain words"), ("3-w9", "Say who is paid. It picks the right box."), ("4-sign", "Sign with your finger"), ("5-nec", "A 1099-NEC for every freelancer"), ("6-saved", "Send it again any time"), ("7-ss4", "Apply for an EIN from abroad")):
    src = f"{SHOTS}/{name}.png"
    if not os.path.exists(src): continue
    draw(f'''<!doctype html><html lang="en"><meta charset="utf-8"><style>*{{margin:0;box-sizing:border-box}}html,body{{width:1080px;height:1920px;overflow:hidden;background:#E4E4E7;font-family:{FONT}}}
h1{{height:300px;padding:30px 80px 0;display:flex;align-items:center;justify-content:center;text-align:center;font-size:76px;line-height:1.14;font-weight:700;letter-spacing:-0.02em;color:#18181B;text-wrap:balance}}
.p{{width:860px;margin:0 auto;border-radius:56px;border:12px solid #18181B;overflow:hidden;background:#18181B}}.p img{{display:block;width:100%}}</style><h1>{html.escape(words)}</h1><div class="p"><img src="{data(quiet_bar(src))}"></div></html>''', f"{OUT}/{name}.png", 1080, 1920)
draw(f'''<!doctype html><html lang="en"><meta charset="utf-8"><style>*{{margin:0;box-sizing:border-box}}html,body{{width:1024px;height:500px;overflow:hidden;background:#F4F4F5;font-family:{FONT}}}
body{{display:flex;align-items:center;gap:56px;padding:0 72px}}img{{width:220px;height:220px;border-radius:50px;flex:none}}h1{{font-size:56px;line-height:1.14;font-weight:700;color:#18181B;text-wrap:balance}}p{{margin-top:18px;font-size:27px;line-height:1.4;color:#52525B;text-wrap:pretty}}</style>
<img src="{data(HERE + "/icon-512.png")}"><div><h1>W-9 and 1099 forms, filled in on your phone</h1><p>Sign with your finger and send the PDF. Free, and nothing you type leaves the phone.</p></div></html>''', f"{OUT}/feature.png", 1024, 500)
print(sorted(os.listdir(OUT)))
