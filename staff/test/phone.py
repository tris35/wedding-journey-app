# 模拟手机：假装 TimeTree 发通知，看 App 有没有收到、认到
import subprocess, time, pathlib
P = 'com.thelegend.staff'
def sh(*a): return subprocess.run(['adb', 'shell', *a], capture_output=True, text=True).stdout
def ui():
    for _ in range(5):
        sh('uiautomator', 'dump', '/sdcard/u.xml'); s = sh('cat', '/sdcard/u.xml')
        if P in s: return s
        time.sleep(2)
    return s
def shot(n):
    pathlib.Path('screens').mkdir(exist_ok=True)
    open(f'screens/{n}.png', 'wb').write(subprocess.run(['adb', 'exec-out', 'screencap', '-p'], capture_output=True).stdout)
def ok(n, c): print('PASS' if c else 'FAIL', n); assert c, n
subprocess.run(['adb', 'install', '-r', 'staff/app/build/outputs/apk/debug/app-debug.apk'], check=True)
sh('am', 'start', '-n', P + '/.MainActivity'); time.sleep(4)
s = ui(); shot('1-allow'); ok('还没允许', '去允许' in s)
sh('cmd', 'notification', 'allow_listener', f'{P}/{P}.Listener'); time.sleep(3)
sh("cmd notification post -S bigtext -t '7059 选礼服 Test' tt1 '1月5日 (二) 15:00'")
time.sleep(1); sh("cmd notification post -S bigtext -t '6830 pack AD' tt2 '1月6日'"); time.sleep(3)
sh('am', 'start', '-n', P + '/.MainActivity'); time.sleep(4)
s = ui(); shot('2-list'); print(s[-3000:])
for w in ('TL7059', '选礼服', '1月5日', '15:00', '认到了', '内部的事'): ok(w, w in s)
