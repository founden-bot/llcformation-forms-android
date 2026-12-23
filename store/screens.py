"""Fills in forms in the built app on an emulator the way a person does, then photographs its screens: screens.py <out dir>
Every tap is found by the words on the screen, so a screen that does not open stops the run."""
import glob, json, os, re, subprocess, sys, time
import xml.etree.ElementTree as ET
OUT, APP = sys.argv[1], "cc.llcformation.forms"
def adb(*a, raw=False):
    r = subprocess.run(["adb", *a], capture_output=True, timeout=90)
    return r.stdout if raw else r.stdout.decode(errors="replace")
def sh(cmd): return adb("shell", cmd)
def nodes():
    for _ in range(5):
        sh("uiautomator dump /sdcard/ui.xml")
        raw = adb("exec-out", "cat", "/sdcard/ui.xml", raw=True).decode(errors="replace").replace("\u200e", "").replace("&#8206;", "")  # the mark that keeps a form's number in order is not a word
        try: return list(ET.fromstring(raw).iter("node"))
        except ET.ParseError: time.sleep(1)
    raise SystemExit("the screen could not be read")
def box(n): return list(map(int, re.findall(r"\d+", n.get("bounds"))))
def find(words, last=False, field=False):
    all = nodes()
    if field: return next((n for n in all if (n.get("class") or "").endswith("EditText") and any(words in (c.get("text"), c.get("content-desc")) for c in n.iter("node"))), None)
    hits = [n for n in all if words in (n.get("text"), n.get("content-desc"))] or [n for n in all if words in (n.get("text") or "") or words in (n.get("content-desc") or "")]
    return hits[-1 if last else 0] if hits else None
def shot(name):
    os.makedirs(OUT, exist_ok=True); open(f"{OUT}/{name}.png", "wb").write(adb("exec-out", "screencap", "-p", raw=True))
def stop(why):
    shot("missing"); print(adb("logcat", "-d", "-b", "crash")[-4000:]); print(adb("logcat", "-d", "-s", "chromium:*", "AndroidRuntime:*")[-3000:])
    raise SystemExit(why + ": " + " | ".join(filter(None, ((n.get("text") or n.get("content-desc") or "") + " [" + (n.get("class") or "").split(".")[-1] + "]" for n in nodes() if n.get("text") or n.get("content-desc"))))[:1500])
def wait(words, last=False, seconds=30):
    end = time.time() + seconds
    while time.time() < end:
        n = find(words, last)
        if n is not None: return n
        time.sleep(0.5)
    stop(f"'{words}' is not on the screen")
def press(n): x0, y0, x1, y1 = box(n); sh(f"input tap {(x0+x1)//2} {(y0+y1)//2}"); time.sleep(1)
def reach(words, last=False, field=False):
    """Scrolls down until the words stand clear of the edges, or the page has no more to scroll."""
    before = None
    for _ in range(16):
        n = find(words, last, field)
        if n is not None and before == box(n) and box(n)[3] <= H * 0.97: return n
        before = box(n) if n is not None else None
        if n is not None and box(n)[3] < H * 0.88 and box(n)[1] > H * 0.1: return n
        up = n is not None and box(n)[1] <= H * 0.1
        a, b = (.42, .66) if up else (.70, .44)
        sh(f"input swipe {W//2} {int(H*a)} {W//2} {int(H*b)} 450"); time.sleep(0.6)
    stop(f"could not scroll to '{words}'")
def tap(words, last=False): press(reach(words, last))
def close_keyboard():
    if "mInputShown=true" in sh("dumpsys input_method"): sh("input keyevent BACK"); time.sleep(0.8)
def write(label, text):
    # A choice can carry the same words as the field under it, so the field is found by being one.
    press(reach(label, field=True)); sh("input text '" + text.replace(" ", "%s") + "'"); time.sleep(0.8)
    if not any(text in (n.get("text") or "") for n in nodes()): stop(f"'{text}' did not arrive in '{label}'")
    close_keyboard()
def start(pose=None, lang=None):
    sh(f"am force-stop {APP}")
    if pose: sh(f"pm clear {APP}")
    sh(f"am start -W -n {APP}/.MainActivity" + (f" --es pose {pose}" if pose else "") + (f" --es lang {lang}" if lang else "")); time.sleep(2)

W, H = map(int, re.findall(r"(\d+)x(\d+)", sh("wm size"))[-1])
sh("settings put global hide_error_dialogs 1"); sh("settings put secure show_ime_with_hard_keyboard 0"); sh("cmd autofill set default-augmented-service-enabled 0 false")
sh("input keyevent HOME"); time.sleep(3)
sh("settings put global sysui_demo_allowed 1")
for c in ("exit", "enter", "clock -e hhmm 0900", "battery -e level 100 -e plugged false", "network -e wifi show -e level 4 -e mobile hide", "notifications -e visible false"):
    sh("am broadcast -a com.android.systemui.demo -e command " + c)

# 1. A W-9 typed in, made, signed with a finger, kept after the app is closed, and handed to the share sheet.
def typed():
    sh(f"pm clear {APP}"); start(); wait("Form W-9"); shot("walk-10-home")
    tap("Form W-9"); wait("Who is being paid?"); shot("walk-11-empty")
    tap("LLC with one owner")
    for label, text in (("The owner's own name", "Jordan Avery"), ("The LLC's name", "Avery Design LLC"), ("SSN or ITIN", "000123456"), ("Street and number", "100 Main Street"), ("City", "Austin")): write(label, text)
    shot("walk-12-typing")
    write("State", "TX"); write("ZIP code", "78701"); reach("Make my W-9"); shot("walk-13-filled")
    tap("Make my W-9"); wait("Your W-9"); wait("The filled-in form"); shot("walk-14-made")
    tap("Sign it here"); pad = box(wait("Signature")); x = lambda f: int(pad[0] + (pad[2]-pad[0]) * f); y = lambda f: int(pad[1] + (pad[3]-pad[1]) * f)
    for a, b, c, d in ((.2, .65, .35, .3), (.35, .3, .45, .7), (.45, .7, .8, .35)): sh(f"input swipe {x(a)} {y(b)} {x(c)} {y(d)} 300")
    time.sleep(1); shot("walk-15-signing"); press(wait("Sign the form")); wait("The filled-in form"); time.sleep(2); shot("walk-16-signed")
    if find("Sign it here") is not None: stop("a signed form still asks for a signature")
    start(); press(wait("Saved")); wait("Avery Design LLC"); wait("Signed"); shot("walk-17-saved")
    press(wait("Avery Design LLC")); wait("The filled-in form"); time.sleep(1); press(wait("The filled-in form")); wait("Page 1"); time.sleep(2); shot("walk-18-read"); sh("input keyevent BACK")
    tap("Send the PDF"); time.sleep(4); shot("walk-19-share"); sh("input keyevent BACK"); time.sleep(1)
    tap("Save it to this phone"); time.sleep(4); shot("walk-20-save"); sh("input keyevent BACK"); time.sleep(1)
    tap("Print it"); time.sleep(6); shot("walk-21-print"); sh("input keyevent BACK"); time.sleep(1)

# 2. An LLC owned from abroad is sent to the W-8BEN, and a small 1099-NEC asks for the state.
def sent_on():
    start(); tap("Form W-9"); wait("Who is being paid?"); tap("LLC with one owner"); tap("Someone abroad"); shot("walk-30-abroad"); tap("Fill in Form W-8BEN"); wait("Your full name"); write("Your full name", "Ana Costa"); shot("walk-31-w8ben")
    start(); tap("Form 1099-NEC"); write("Total for the year, $", "900"); tap("State they live in"); press(wait("Search")); sh("input text Colo"); time.sleep(1); shot("walk-32-states"); press(wait("Colorado")); wait("Colorado"); shot("walk-33-state-answer")

# 3. Every form makes its PDF, on made-up answers, and the store's pictures are taken.
def pictures():
    for name, pose, words in (("1-signed", "signed", "The filled-in form"), ("2-forms", "forms", "Form W-9"), ("3-w9", "w9-open", "Who is being paid?"), ("4-sign", "signing", "Sign the form"), ("5-nec", "nec", "The filled-in form"), ("6-saved", "saved", "Signed"), ("7-ss4", "ss4", "The filled-in form"), ("8-f2553", "f2553", "The filled-in form"), ("9-w8ben", "w8ben", "The filled-in form"), ("9-w8ben-questions", "w8ben-open", "Who is being paid?"), ("10-about", "about", "Your privacy")):
        start(pose); wait(words); time.sleep(3); shot(name)
    sh(f"cmd uimode night yes"); start("signed"); wait("The filled-in form"); time.sleep(3); shot("dark-1-signed"); start("w9-open"); wait("Who is being paid?"); time.sleep(1); shot("dark-3-w9"); sh("cmd uimode night no")

# 4. The app in every language it has words for: the first screen, the W-8BEN's questions and the finished form, each found by its own words. In
# Spanish the W-9 and the 1099-NEC too.
def languages():
    for file in sorted(glob.glob(os.path.join(os.path.dirname(os.path.abspath(__file__)), "../app/src/main/assets/words/*.json"))):
        lang = os.path.basename(file)[:-5]; said = json.load(open(file))["words"]
        for name, pose, words in (("forms", "forms", said["You get paid"]), ("w8ben-questions", "w8ben-open", said["Who is being paid?"]), ("w8ben", "w8ben", said["Your {form}"].replace("{form}", "W-8BEN"))):
            start(pose, lang); wait(words); time.sleep(3 if name == "w8ben" else 1.5); shot(f"{lang}-{name}")
        if lang == "es":
            for name, pose, words in (("signed", "signed", said["Your {form}"].replace("{form}", "W-9")), ("w9", "w9-open", said["Who is being paid?"]), ("sign", "signing", said["Sign the form"]), ("nec", "nec", said["Your {form}"].replace("{form}", "1099-NEC")), ("nec-questions", "nec-open", said["Who did you pay?"])):
                start(pose, lang); wait(words); time.sleep(3); shot(f"{lang}-{name}")

failed, part = [], os.environ.get("PART", "all")
for walk in {"all": (typed, sent_on, pictures, languages), "walk": (typed, sent_on, pictures), "languages": (languages,)}[part]:
    try: walk()
    except (SystemExit, Exception) as why: failed.append(f"{walk.__name__}: {why}"); shot("stopped-" + walk.__name__)
crash = adb("logcat", "-d", "-b", "crash")
if APP in crash: failed.append("it crashed:\n" + crash[-3000:])
print("photographed", sorted(os.listdir(OUT)))
open(OUT + "/failed.txt", "w").write("\n\n".join(failed)); print("\n\n".join(failed) or "every step done")
