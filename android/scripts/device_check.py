#!/usr/bin/env python3
"""Перевірка готового APK на емуляторі: справжні натискання, збереження прогресу, сусідство зі старою апкою.

device_check.py <новий.apk> <стара.apk> <тека для скріншотів>
"""
import json
import pathlib
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

NEW, OLD = "com.oleg.spanishwords.app", "com.oleg.spanishwords"
new_apk, old_apk, out = sys.argv[1], sys.argv[2], pathlib.Path(sys.argv[3])
out.mkdir(parents=True, exist_ok=True)
trace = pathlib.Path(__file__).parent.parent / "app/src/test/resources/v22-trace.json"
ES = dict(json.loads(trace.read_text("utf-8"))["words"])
VERSION = re.search(r"^appVersion=(\S+)", (pathlib.Path(__file__).parent.parent / "gradle.properties").read_text("utf-8"), re.M)[1]


def adb(*args, check=True):
    r = subprocess.run(["adb", *args], capture_output=True, timeout=120)
    if check and r.returncode:
        raise SystemExit(f"adb {args}: {r.stdout.decode()} {r.stderr.decode()}")
    return r.stdout.decode("utf-8", "replace")


def shot(name):
    (out / f"{name}.png").write_bytes(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout)


def nodes():
    """[(текст, опис, x, y)] усього, що видно на екрані."""
    for _ in range(10):
        adb("shell", "uiautomator dump /sdcard/ui.xml", check=False)
        try:
            root = ET.fromstring(adb("shell", "cat /sdcard/ui.xml", check=False))
        except ET.ParseError:
            time.sleep(1)
            continue
        result = []
        for n in root.iter("node"):
            x1, y1, x2, y2 = map(int, re.findall(r"-?\d+", n.get("bounds")))
            result.append((n.get("text"), n.get("content-desc"), (x1 + x2) // 2, (y1 + y2) // 2))
        return result
    raise SystemExit("екран не читається")


def wait_text(text, seconds=60):
    end = time.time() + seconds
    while time.time() < end:
        found = nodes()
        if any(text in n[0] for n in found):
            return found
        time.sleep(1)
    shot("failure")
    raise SystemExit(f"не дочекався «{text}», на екрані: {[n[0] for n in found if n[0]]}")


def tap(node):
    adb("shell", "input", "tap", str(node[2]), str(node[3]))


def launch(package):
    # Не monkey: він на виході змінює системні налаштування повороту.
    adb("shell", "am", "start", "-W", "-n", f"{package}/{OLD}.MainActivity")


def saved():
    xml = adb("shell", f"cat /data/data/{NEW}/shared_prefs/progress.xml")
    return json.loads(ET.fromstring(xml).find("string").text)


def cards(found):
    left = {n[0]: n for n in found if n[0] in ES}
    right = {n[0]: n for n in found if n[0] in ES.values()}
    return left, right


def ok(message):
    print("OK ", message, flush=True)


adb("root", check=False)
time.sleep(3)
adb("wait-for-device")
adb("install", "-r", old_apk)
adb("install", "-r", new_apk)
packages = adb("shell", "pm list packages com.oleg").split()
assert {f"package:{NEW}", f"package:{OLD}"} <= set(packages), packages
ok("нова і стара апки стоять поруч")

adb("logcat", "-c", check=False)
launch(NEW)
found = wait_text("Натисни пару слів")
assert any(n[0] == f"v{VERSION}" for n in found), "немає версії на екрані"
left, right = cards(found)
assert len(left) == 5, left
shot("1-start")
ok(f"запуск, v{VERSION}, 5 пар")

words = list(left)
wrong_es = next(es for es in right if es != ES[words[0]])
tap(left[words[0]])
time.sleep(1)
shot("2-selected")
tap(right[wrong_es])
time.sleep(0.25)
shot("3-wrong")
found = nodes()  # значок збереження ще на екрані
assert [n[3] for n in found if n[0] in ES] == [n[3] for n in left.values()], "картки зсунулись при збереженні"
time.sleep(2)
found = nodes()
assert any(n[0] == "❌ 1" for n in found), [n[0] for n in found]
ok("помилка порахована")

for i, uk in enumerate(words, 1):
    tap(left[uk])
    time.sleep(0.3)
    tap(right[ES[uk]])
    if i == 3:
        time.sleep(1)
        shot("4-three-matched")
    time.sleep(0.3)
time.sleep(3)
found = wait_text("✅ 5")
assert any(n[0] == "83%" for n in found), [n[0] for n in found]
assert set(cards(found)[0]) != set(words), "новий раунд не почався"
ok("5 правильних, 83%, почався новий раунд")

expected = {w: {"correct": 1, "wrong": int(w == words[0])} for w in words}
assert saved() == expected, saved()
ok("прогрес записано")

adb("shell", "settings put system accelerometer_rotation 0")
adb("shell", "settings put system user_rotation 1")
time.sleep(4)
wait_text("✅ 5")
shot("5-landscape")
adb("shell", "settings put system user_rotation 0")
time.sleep(4)
ok("поворот екрана не скидає гру")

for attempt in range(1, 6):
    adb("shell", "am", "force-stop", NEW)
    adb("logcat", "-c", check=False)
    launch(NEW)
    found = wait_text("Натисни пару слів")
    assert saved() == expected
    left, right = cards(found)
    uk = next(w for w in left if ES[w] != "mañana")
    tap(left[uk])
    time.sleep(0.3)
    tap(right[ES[uk]])
    time.sleep(2)
    was = expected.get(uk, {"correct": 0, "wrong": 0})
    expected[uk] = {"correct": was["correct"] + 1, "wrong": was["wrong"]}
    if saved() != expected:
        shot("failure")
        print(adb("logcat", "-d", "-v", "time", check=False)[-15000:])
        raise SystemExit(f"запуск {attempt}: «{uk}» не зараховано. Було: {found}. Стало: {nodes()}")
ok("після повного закриття прогрес на місці й росте далі, 5 разів поспіль")

adb("shell", "am", "force-stop", NEW)
full = {w: {"correct": 10, "wrong": 0, "lastReview": int(time.time() * 1000)} for w in list(ES)[:24]}
xml = "<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map><string name=\"esp_progress\">%s</string></map>" % (
    json.dumps(full, ensure_ascii=False).replace('"', "&quot;"))
(out / "p.xml").write_text(xml, "utf-8")
adb("push", str(out / "p.xml"), "/data/local/tmp/p.xml")
(out / "p.xml").unlink()
adb("shell", f"cat /data/local/tmp/p.xml > /data/data/{NEW}/shared_prefs/progress.xml")
launch(NEW)
found = wait_text("24 слів вивчено")
assert any(n[0] == f"🎓 24/{len(ES)}" for n in found)
assert not set(cards(found)[0]) & set(full), "вивчені слова не мають з'являтись раніше ніж за 7 днів"
shot("6-mastered")
ok("вивчені слова враховано і вони на паузі")

log = adb("logcat", "-d", check=False)
assert "FATAL EXCEPTION" not in log or NEW not in log.split("FATAL EXCEPTION", 1)[1][:400], "падіння застосунку"
print("Голос:", *[line.split("Speaker", 1)[1] for line in log.splitlines() if " Speaker" in line] or ["немає записів"], sep="\n  ")

launch(OLD)
time.sleep(12)
shot("7-old-app")
adb("shell", "input keyevent HOME")
time.sleep(1)
adb("shell", "input swipe 500 1700 500 300 200")
time.sleep(3)
shot("8-launcher")
ok("готово")
