import subprocess
import time
import os
import sys

ADB_PATH = r"C:\Users\Dio\AppData\Local\Android\Sdk\platform-tools\adb.exe"

def run_adb(cmd):
    p = subprocess.run([ADB_PATH] + cmd.split(), stdout=subprocess.PIPE, stderr=subprocess.PIPE, text=True)
    return p.stdout.strip()

print("[*] Starting SSHD Title Screen monitor and auto-advancer...")

for attempt in range(60):
    pid = run_adb("shell pidof com.nintendo.skyward")
    if not pid:
        print("[-] Game is not running!")
        # Check crash log
        crash = run_adb("shell logcat -d -s SkywardAndroid:V | tail -n 25")
        print("Crash logcat:")
        print(crash)
        sys.exit(1)

    # Screencap to sdcard and get file size
    run_adb("shell screencap -p /sdcard/s_check.png")
    out = run_adb("shell stat -c %s /sdcard/s_check.png")
    try:
        size = int(out.strip().split()[-1])
    except Exception:
        size = 0

    print(f"[{attempt:02d}] PID: {pid} | Frame screenshot size: {size:,} bytes")

    # If in prologue / intro (size between 100K and 800K), occasionally tap (+) or (A) to skip prologue
    if 100000 < size < 800000 and attempt % 3 == 0:
        print("[*] Tapping (+) and (A) to skip prologue...")
        run_adb("shell input tap 1488 108")
        run_adb("shell input tap 2280 594")

    # The high-res Title Screen with Triforce, clouds and (A) Start is >1,000,000 bytes
    if size > 800000:
        print(f"[+] TITLE SCREEN DETECTED! Frame size: {size:,} bytes")
        time.sleep(1.5) # Let (A) Start become interactive

        # Pull title screen image
        run_adb("pull /sdcard/s_check.png C:/Projetos/SkywardSword-Android/build/screen_title_detected.png")
        print("[+] Saved screen_title_detected.png")

        # Press (A) via both virtual overlay touch tap (2280, 594) and Keyevent A (96)
        print("[*] Triggering (A) Start input to advance past Title Screen...")
        run_adb("shell input tap 2280 594")
        run_adb("shell input keyevent 96")
        time.sleep(0.5)
        run_adb("shell input tap 2280 594")
        run_adb("shell input keyevent 96")

        print("[*] Waiting 4 seconds for menu transition...")
        time.sleep(4)

        # Verify PID
        new_pid = run_adb("shell pidof com.nintendo.skyward")
        print(f"[*] Post-input PID check: {new_pid}")
        if not new_pid:
            print("[!] CRASH DETECTED after pressing (A)!")
            crash = run_adb("shell logcat -d -s SkywardAndroid:V | tail -n 35")
            print("Crash logcat:")
            print(crash)
            sys.exit(1)

        print("[+] SUCCESS: Game survived (A) input! Now on Menu / File Select!")
        run_adb("shell screencap -p /sdcard/s_menu.png")
        run_adb("pull /sdcard/s_menu.png C:/Projetos/SkywardSword-Android/build/screen_menu_detected.png")
        print("[+] Pulled screen_menu_detected.png")
        break

    time.sleep(2)
