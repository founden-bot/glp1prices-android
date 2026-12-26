"""Walks through the installed app on an emulator the way a person does, checks what each screen says, and keeps pictures of them."""
import re, subprocess, sys, time, xml.etree.ElementTree as ET
from datetime import date, timedelta

OUT = sys.argv[1]
APP = "co.glp1prices.app"


def adb(*args, binary=False):
    out = subprocess.run(["adb", *args], capture_output=True, timeout=60).stdout
    return out if binary else out.decode(errors="replace")


def nodes():
    for _ in range(5):
        adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
        try:
            root = ET.fromstring(adb("exec-out", "cat", "/sdcard/ui.xml"))
        except ET.ParseError:
            time.sleep(1)
            continue
        found = []
        for n in root.iter("node"):
            box = [int(v) for v in re.findall(r"-?\d+", n.get("bounds", ""))]
            for words in {n.get("text"), n.get("content-desc")} - {"", None}:
                found.append((words, box))
        return found
    sys.exit("the screen could not be read")


def find(words, seconds=15, last=False):
    until = time.time() + seconds
    while True:
        seen = nodes()
        hits = [b for w, b in seen if (words.search(w) if isinstance(words, re.Pattern) else w == words) and b[3] > b[1]]
        if hits:
            return hits[-1 if last else 0]
        if time.time() > until:
            shot("missing")
            sys.exit(f"not on the screen: {words}\n" + "\n".join(w for w, _ in seen))
        time.sleep(0.7)


def tap(words, **how):
    box = find(words, **how)
    adb("shell", "input", "tap", str((box[0] + box[2]) // 2), str((box[1] + box[3]) // 2))
    time.sleep(1.2)
    print("tapped", words if isinstance(words, str) else words.pattern)


def shot(name):
    time.sleep(1)
    open(f"{OUT}/{name}.png", "wb").write(adb("exec-out", "screencap", "-p", binary=True))
    print("picture", name)


def scroll():
    w, h = map(int, re.findall(r"(\d+)x(\d+)", adb("shell", "wm", "size"))[-1])
    adb("shell", "input", "swipe", str(w // 2), str(int(h * 0.72)), str(w // 2), str(int(h * 0.3)), "500")
    time.sleep(1.2)


def scroll_to(words):
    for _ in range(8):
        if any(w == words for w, _ in nodes()):
            return
        scroll()
    find(words, 1)


def back():
    adb("shell", "input", "keyevent", "BACK")
    time.sleep(1.2)


def start(first="GLP-1 tracker"):
    adb("shell", "am", "start", "-W", "-n", f"{APP}/.MainActivity")
    find(first, 40)


PRICE = re.compile(r"^(From )?\$[\d,.]+.*(a month|days|weeks|pens)")

demo = ["shell", "am", "broadcast", "-a", "com.android.systemui.demo", "-e", "command"]
adb("shell", "settings", "put", "global", "sysui_demo_allowed", "1")
adb(*demo, "enter")
adb(*demo, "clock", "-e", "hhmm", "0941")
adb(*demo, "battery", "-e", "level", "100", "-e", "plugged", "false")
adb(*demo, "network", "-e", "wifi", "show", "-e", "level", "4")
adb(*demo, "notifications", "-e", "visible", "false")

adb("logcat", "-c")
start()
find("Start tracking")
shot("track-start")
tap("Foundayo pill")
tap("5.5 mg")
shot("track-setup")
scroll_to("Start tracking")
tap("Start tracking")
find("Today's pill")
# Two weeks of earlier days, one of them missed, logged by tapping the calendar.
today = date.fromisoformat(adb("shell", "date", "+%Y-%m-%d").strip())
monday = today - timedelta(days=today.weekday())
seen = {w: b for w, b in nodes()}
for back_days in range(1, 18):
    day = today - timedelta(days=back_days)
    if day < monday - timedelta(weeks=3) or back_days == 9:
        continue
    box = seen[f"{day:%b} {day.day}, {day.year}, not logged"]
    adb("shell", "input", "tap", str((box[0] + box[2]) // 2), str((box[1] + box[3]) // 2))
    time.sleep(0.3)
tap("I took it")
find(re.compile("^Taken today at "))
tap("Undo")
tap("I took it")
find(re.compile(r", taken$"))
shot("track-pill")
scroll_to("A full 30")
tap("A full 30")
find("30 pills left")
tap("One fewer")
find("29 pills left")
scroll_to("Foundayo pill 5.5 mg, prescribed online")
shot("track-refill")
tap(PRICE)
find("See this price")
find("At 5.5 mg pill")
shot("track-offer")
back()
scroll_to("Log weight")
tap("Log weight")
tap("Pounds")
adb("shell", "input", "text", "201.4")
time.sleep(1)
tap("Save weight")
find("201.4 lb")
shot("track-weight")
tap("Track")
for _ in range(4):
    w, h = map(int, re.findall(r"(\d+)x(\d+)", adb("shell", "wm", "size"))[-1])
    adb("shell", "input", "swipe", str(w // 2), str(int(h * 0.35)), str(w // 2), str(int(h * 0.8)), "300")
time.sleep(1.5)
tap("Reminder")
tap(re.compile("^Allow$"))
find("Reminder around 8:00 AM")
jobs = adb("shell", "dumpsys", "jobscheduler", APP)
assert "SystemJobService" in jobs, "no daily reminder was scheduled"
tap("Reminder around 8:00 AM")
find("Reminder time")
shot("track-time")
tap("Cancel")
shot("track-reminder")
# The same phone after the app is closed: the log is still there.
adb("shell", "am", "force-stop", APP)
start()
find(re.compile("^Taken today at "))
tap("Change")
find("What you take")
tap("Zepbound")
scroll_to("Your shot day")
scroll_to("Save")
tap("Save")
find("I took my shot")
shot("track-shot")
tap("I took my shot")
find(re.compile("^Taken today at "))
tap("Prices")
find("GLP-1 prices")
find(re.compile(r"^\d+ providers$"))
shot("compare")
tap("Lowest price")
find("$299 every 28 days")
shot("lowest")
tap("Best options")
tap("Wegovy")
find(re.compile("^Semaglutide from Novo Nordisk"))
shot("wegovy")
tap(PRICE)
find("See this price")
shot("offer")
tap("Save")
find("Saved")
scroll()
scroll_to("Good to know")
shot("offer-more")
back()
tap("Zepbound")
tap(PRICE)
tap("Save")
adb("logcat", "-c")
tap("See this price")
time.sleep(3)
opened = re.findall(r"START u0 .*?dat=(\S+)", adb("logcat", "-d", "ActivityTaskManager:I", "*:S"))
print("opened", opened)
assert any("glp1prices.co" in o for o in opened), "the price opened nothing"
adb("shell", "am", "force-stop", "com.android.chrome")
# The app comes back where the reader left it.
start("See this price")
back()
tap("Filter")
tap("Your state")
tap("Arizona")
tap("Online clinic", last=True)
find("Arizona")
shot("filter")
tap("Done")
find("Arizona, online clinic")
shot("filtered")
tap("Clear")
tap("By dose")
find(re.compile("^Zepbound 2.5 mg, lowest first$"))
tap("5 mg")
find(re.compile("^Zepbound 5 mg, lowest first$"))
shot("doses")
tap(PRICE)
find("At 5 mg")
back()
tap("Wegovy")
find(re.compile("^Wegovy .* lowest first$"))
shot("doses-wegovy")
tap("Saved", last=True)
find("Add a refill reminder")
tap("Add a refill reminder")
shot("refill")
tap("Save", last=True)
find(re.compile("^Refill due"))
shot("saved")
jobs = adb("shell", "dumpsys", "jobscheduler", APP)
assert "SystemJobService" in jobs, "no reminder was scheduled"
tap("About")
find("Before you order")
shot("about")
scroll_to("Who we are")
scroll_to("Privacy policy")
shot("about-end")

adb("shell", "cmd", "uimode", "night", "yes")
time.sleep(2)
tap("Prices")
shot("dark-compare")
tap(PRICE)
shot("dark-offer")
adb("shell", "cmd", "uimode", "night", "no")
back()
tap("Track")
adb("shell", "cmd", "uimode", "night", "yes")
time.sleep(2)
shot("dark-track")
adb("shell", "cmd", "uimode", "night", "no")
time.sleep(2)

for name, size, density in (("tablet7", "1200x1920", "320"), ("tablet10", "1600x2560", "320")):
    adb("shell", "wm", "size", size)
    adb("shell", "wm", "density", density)
    time.sleep(3)
    adb("shell", "am", "force-stop", APP)
    start()
    shot(name + "-track")
    tap("Prices")
    shot(name + "-compare")
    tap("By dose")
    shot(name + "-doses")
adb("shell", "wm", "size", "reset")
adb("shell", "wm", "density", "reset")

crashes = [l for l in adb("logcat", "-d", "-b", "crash").splitlines() if APP in l]
assert not crashes, "\n".join(crashes[:20])
print("walked every screen")
