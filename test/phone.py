"""在模拟手机上测试提醒：假服务器、假资料"""
import json, os, re, subprocess, threading, time, datetime as dt
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
P = 'com.thelegend.journey'; T = 'A' * 32; items = []; seen = []; code = 200; bad = []; pages = []
MY = dt.timezone(dt.timedelta(hours=8)); os.makedirs('screens', exist_ok=True)
class H(BaseHTTPRequestHandler):
    def log_message(self, *a): pass
    def do_GET(self):
        if self.path.startswith('/api/upcoming'):
            seen.append(dict(self.headers)); b = json.dumps({'items': items}).encode(); c = code; t = 'application/json'
        else: pages.append(self.path); b = b'<meta charset=utf-8><h1>FAKE PAGE</h1><script>document.title=location.hash;if(location.search=="?try")WJApp.demo(8,"DT","DEMOBODY")</script>'; c = 200; t = 'text/html'
        self.send_response(c); self.send_header('content-type', t); self.send_header('content-length', str(len(b))); self.end_headers(); self.wfile.write(b)
threading.Thread(target=ThreadingHTTPServer(('0.0.0.0', 8899), H).serve_forever, daemon=True).start()
def adb(*a): return subprocess.run(['adb', 'shell', *a], capture_output=True, text=True).stdout
def shot(n): open(f'screens/{n}.png', 'wb').write(subprocess.run(['adb', 'exec-out', 'screencap', '-p'], capture_output=True).stdout)
def ok(n, c, x=''): print('PASS' if c else 'FAIL', n, '' if c else x, flush=True); c or bad.append(n)
def notes(): return re.findall(r'android\.text=String \((.*?)\)\n', adb('dumpsys', 'notification', '--noredact').split('Notification List:')[-1].split('mArchive')[0])
def has(s): return sum(s in n for n in notes())
def wait(f, sec):
    e = time.time() + sec
    while time.time() < e:
        if f(): return True
        time.sleep(1)
    return False
def item(k, at, mark, end=9e6, late=None):
    now = time.time() * 1000; e = now + end
    return {'key': f'{k}|2030-01-01|08:30', 'at': now + at, 'end': e, 'day': '2030-01-01' if not late else dt.datetime.now(MY).strftime('%Y-%m-%d'), 'title': 'TITLE', 'body': mark, 'late': late or 'LATE'}
def link(): adb('am', 'start', '-W', '-n', P + '/.MainActivity', '-a', 'android.intent.action.VIEW', '-d', 'weddingjourney://open/' + T); time.sleep(4)
def tap(text, any='[^"]*'):
    adb('uiautomator', 'dump', '/sdcard/u.xml'); m = re.search(r'text="' + any + text + any + r'"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', adb('cat', '/sdcard/u.xml'))
    if m: a, b, c, d = map(int, m.groups()); adb('input', 'tap', str((a + c) // 2), str((b + d) // 2))
    return bool(m)

def result(): adb('uiautomator', 'dump', '/sdcard/u.xml'); return '测试结果' in adb('cat', '/sdcard/u.xml')
subprocess.run(['adb', 'install', '-r', 'app/build/outputs/apk/debug/app-debug.apk'], check=True)
adb('pm', 'grant', P, 'android.permission.POST_NOTIFICATIONS'); adb('dumpsys', 'deviceidle', 'whitelist', '+' + P)
adb('am', 'start', '-W', '-n', P + '/.MainActivity'); time.sleep(3); shot('1-start')
ok('有空白试用', tap('空白试用')); ok('空白试用不用链接', wait(lambda: any('?try' in p for p in pages), 10), pages); time.sleep(2); adb('pm', 'clear', P); adb('pm', 'grant', P, 'android.permission.POST_NOTIFICATIONS'); time.sleep(1); adb('am', 'start', '-W', '-n', P + '/.MainActivity'); time.sleep(3); ok('测试按钮', tap('1 分钟后')); adb('input', 'keyevent', '26'); time.sleep(3); off = 'mWakefulness=Awake' not in adb('dumpsys', 'power'); ok('锁屏 1 分钟后响', wait(lambda: has('测试成功'), 80), notes()); ok('响的时候屏幕亮起来', off and wait(lambda: 'mWakefulness=Awake' in adb('dumpsys', 'power'), 4), off)
adb('input', 'keyevent', '224'); time.sleep(1); shot('2-lock'); adb('wm', 'dismiss-keyguard'); ok('测试结果写准时、锁屏时', wait(lambda: result(), 12) and '准时响了（锁屏时）' in adb('cat', '/sdcard/u.xml'), adb('cat', '/sdcard/u.xml')[-900:]); print(re.findall(r'闹钟：[^"]*', adb('cat', '/sdcard/u.xml'))); tap('知道了', '')
items[:] = [item('shoot', 45000, 'ONE'), item('pick', 60000, 'CANCELME'), item('style', 9e8, 'FAR')]
link(); shot('3-page'); ok('用链接进去就同步', wait(lambda: seen, 30)); ok('带了自己的钥匙', seen and seen[0].get('Authorization') == 'Bearer ' + T and seen[0].get('X-Ok') == '1')
items[:] = [items[0], items[2]]; adb('am', 'start', '-n', P + '/.MainActivity'); time.sleep(1); adb('input', 'keyevent', '3'); time.sleep(1); n = len(seen); adb('am', 'start', '-n', P + '/.MainActivity'); ok('再打开会再同步', wait(lambda: len(seen) > n, 20)); time.sleep(2)
adb('svc', 'wifi', 'disable'); adb('svc', 'data', 'disable'); adb('input', 'keyevent', '26'); ok('锁屏、没网络也响', wait(lambda: has('ONE'), 60), notes()); time.sleep(20)
ok('员工取消的不响', not has('CANCELME')); ok('还没到的不响', not has('FAR'))
adb('input', 'keyevent', '224'); time.sleep(1); shot('4-ring'); adb('wm', 'dismiss-keyguard'); adb('svc', 'wifi', 'enable'); adb('svc', 'data', 'enable')
ok('有网络后回报已通知', wait(lambda: any('shoot|' in s.get('X-Done', '') for s in seen), 90), [s.get('X-Done') for s in seen])
adb('service', 'call', 'notification', '1'); items[:] = [item('style', 9e8, 'FAR'), item('shoot', -1000, 'ONE'), item('dress', -1000, 'TOMORROW', late='TODAY')]
adb('input', 'keyevent', '3'); time.sleep(1); adb('am', 'start', '-n', P + '/.MainActivity'); ok('迟填的马上补发，当天写今天', wait(lambda: has('TODAY'), 30), notes()); ok('只响一次', has('ONE') <= 1 and not has('TOMORROW'), notes())
adb('am', 'force-stop', P); items.append(item('adp', 70000, 'BOOT')); adb('am', 'start', '-W', '-n', P + '/.MainActivity'); time.sleep(6); ok('记住自己的单', len([s for s in seen if s.get('Authorization') == 'Bearer ' + T]) > 3)
ok('闹钟在手机里', len(re.findall(r'com\.thelegend\.journey\.RING', adb('dumpsys', 'alarm'))) >= 2)
code = 401; adb('input', 'keyevent', '3'); time.sleep(1); adb('am', 'start', '-n', P + '/.MainActivity'); time.sleep(8); adb('input', 'keyevent', '3'); time.sleep(70); ok('换了链接就不再响', not has('BOOT'), notes())
code = 200; link(); adb('am', 'start', '-n', P + '/.MainActivity', '-a', 'android.intent.action.VIEW', '-d', 'http://10.0.2.2:8899/?try'); time.sleep(3); adb('input', 'keyevent', '26'); ok('测试版的真文字，锁屏也响', wait(lambda: has('DEMOBODY'), 40), notes())
adb('input', 'keyevent', '224'); adb('wm', 'dismiss-keyguard'); wait(lambda: result(), 12); tap('知道了', ''); time.sleep(1); n = len(pages); adb('input', 'keyevent', '4'); ok('测试版按返回，回到自己的单', wait(lambda: any('app=' in p for p in pages[n:]), 10), pages[-3:]); ok('长按图标有测试版', bool(re.search(r'id=try\b', adb('dumpsys', 'shortcut'))))
adb('dumpsys', 'deviceidle', 'whitelist', '-' + P); n = has('DEMOBODY'); adb('am', 'start', '-n', P + '/.MainActivity', '-a', 'android.intent.action.VIEW', '-d', 'http://10.0.2.2:8899/?try')
ok('没允许后台会再问', wait(lambda: 'RequestIgnoreBatteryOptimizations' in adb('dumpsys', 'activity', 'activities').split('ResumedActivity')[-1][:300], 15), adb('dumpsys', 'activity', 'activities').split('ResumedActivity')[-1][:300]); shot('5-battery')
ok('按允许', tap('(?:Allow|ALLOW)', '')); time.sleep(2); ok('记住已允许后台', P in adb('dumpsys', 'deviceidle', 'whitelist')); adb('input', 'keyevent', '26'); ok('允许后接着响，锁屏也响', wait(lambda: has('DEMOBODY') > n, 40), notes())
print('失败：', bad); raise SystemExit(bool(bad))
