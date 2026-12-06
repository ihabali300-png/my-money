import subprocess, sys, re, time
def dump():
    subprocess.run("adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb pull /sdcard/u.xml /tmp/u.xml >/dev/null 2>&1", shell=True)
    return open('/tmp/u.xml', encoding='utf-8').read()
def tap(text, exact=True):
    x = dump()
    for m in re.finditer(r'text="([^"]*)"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', x):
        t = m.group(1)
        if (t == text) if exact else (text in t):
            a, b, c, d = map(int, m.groups()[1:])
            subprocess.run(f"adb shell input tap {(a+c)//2} {(b+d)//2}", shell=True); time.sleep(0.6); return True
    print("NOT FOUND:", text); return False
for arg in sys.argv[1:]:
    if arg.startswith("~"): tap(arg[1:], exact=False)
    elif arg.startswith("sleep:"): time.sleep(float(arg[6:]))
    else: tap(arg)
