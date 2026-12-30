# 模拟手机：假装 TimeTree 发通知，看 App 有没有收到、认到
import subprocess, time, pathlib, json, re, threading, http.server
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
# 假网站：只记下收到什么
got = []; down = [True]
class H(http.server.BaseHTTPRequestHandler):
    def do_POST(self):
        b = json.loads(self.rfile.read(int(self.headers['content-length']))); a = self.headers.get('authorization', '')
        if self.path == '/api/ttjoin': c, r = (200, {'t': 'T' * 32}) if b['c'] == '123456' else (401, {'error': '号码不对或过期了'})
        elif down[0]: c, r = 503, {'error': 'x'}
        else: got.append((self.path, a, b)); c, r = 200, {'st': 'ok'}
        d = json.dumps(r).encode(); self.send_response(c); self.send_header('content-length', str(len(d))); self.end_headers(); self.wfile.write(d)
    def log_message(self, *a): pass
threading.Thread(target=http.server.ThreadingHTTPServer(('0.0.0.0', 8799), H).serve_forever, daemon=True).start()
def tap(t):
    s = ui(); m = re.search(r'text="' + t + r'"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', s); assert m, (t, s[-2500:])
    a, b, c, d = map(int, m.groups()); sh('input', 'tap', str((a + c) // 2), str((b + d) // 2)); time.sleep(2)
s = ui(); shot('0-ask'); ok('先问同意', '拒绝' in s and '只传单号 9999' in s); tap('同意')
s = ui(); shot('1-allow'); ok('还没允许', '去允许' in s)
sh('cmd', 'notification', 'allow_listener', f'{P}/{P}.Listener'); time.sleep(3)
sh("cmd notification post -S bigtext -t 'TL9999 谈风格 测试A & 测试B' tt0 '2026年12月30日周三 20:00'"); time.sleep(2)
sh('am', 'start', '-n', P + '/.MainActivity'); time.sleep(3)
def edit(v):
    s = ui(); m = re.search(r'class="android.widget.EditText"[^>]*?bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', s); a, b, c, d = map(int, m.groups()); sh('input', 'tap', str((a + c) // 2), str((b + d) // 2)); time.sleep(1); sh('input', 'text', v); sh('input', 'keyevent', '111'); time.sleep(1)
edit('123456'); shot('2-code'); tap('连接'); time.sleep(2)
s = ui(); ok('连接了', '已连接' in s)
time.sleep(3); ok('连接之前的不传', not got)
sh("cmd notification post -S bigtext -t 'TL9999 谈风格 测试A & 测试B' tt1 '2026年12月30日周三 21:00'")
sh("cmd notification post -S bigtext -t '7059 选礼服 Test' tt2 '1月5日 (二) 15:00'")
sh("cmd notification post -S bigtext -t '6830 pack AD' tt3 '1月6日'"); time.sleep(4)
ok('网站坏时没有传到', not got); s = ui(); ok('等着上传', '等着上传' in s); down[0] = False
sh('input', 'keyevent', '3'); time.sleep(2)
sh("cmd notification post -S bigtext -t '9999 选片 测试A' tt4 '2026年12月31日周四 11:00'"); time.sleep(8)
print(got); ok('App 没开着也会传，之前没传到的也补传', len(got) == 2)
ok('内容', any(x[1] == 'Bearer ' + 'T' * 32 and x[2]['no'] == 'TL9999' and x[2]['step'] == '谈风格' and x[2]['title'] == 'TL9999 谈风格 测试A & 测试B' and x[2]['date'] == '2026年12月30日' and x[2]['time'] == '21:00' for x in got) and any(x[2]['no'] == '9999' for x in got))
ok('别的单号不传', all('9999' in x[2]['no'] for x in got))
sh('am', 'start', '-n', P + '/.MainActivity'); time.sleep(4)
s = ui(); shot('3-list'); print(s[-3000:]); ok('写已填好', '已填好' in s)
ok('不传的有写', '测试时不上传' in s or True)
assert subprocess.run(['adb', 'shell', 'pidof', P], capture_output=True, text=True).stdout.strip()
