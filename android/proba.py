import sys,json,subprocess,time,urllib.request,websocket
O,P=sys.argv[1:3];D='ucilica';N=[2]
sh=lambda c:subprocess.run(['adb','shell',c],capture_output=True,text=True).stdout.strip()
def shot(n):
    N[0]+=1;open(f'{O}/{N[0]:02d}-{n}.png','wb').write(subprocess.run(['adb','exec-out','screencap','-p'],capture_output=True).stdout)
def con():
    pid=sh('pidof '+P);subprocess.run(['adb','forward','tcp:9333','localabstract:webview_devtools_remote_'+pid],check=True)
    t=json.load(urllib.request.urlopen('http://127.0.0.1:9333/json'));return websocket.create_connection([x for x in t if x['type']=='page'][0]['webSocketDebuggerUrl'],suppress_origin=True,timeout=60)
W=con();I=[0]
def ev(s):
    I[0]+=1;W.send(json.dumps({'id':I[0],'method':'Runtime.evaluate','params':{'expression':s,'awaitPromise':True,'returnByValue':True,'userGesture':True}}))
    while True:
        r=json.loads(W.recv())
        if r.get('id')==I[0]:return r['result'].get('result',{}).get('value',r['result'].get('exceptionDetails',{}).get('text'))
def T(n,v):print(n,'=>',v,flush=True)
def step(n,f):
    try:T(n,f())
    except Exception as e:T(n,'GREŠKA '+repr(e))
def back(s=1.5):sh('input keyevent BACK');time.sleep(s)
T('webview',ev('navigator.userAgent'));T('veličina',ev('[innerWidth,innerHeight,devicePixelRatio].join()'))
T('mreža van',ev("fetch('https://example.com/').then(r=>r.status,e=>'blokirano '+e.message)"))
T('font',ev("document.fonts.ready.then(()=>[...document.fonts].map(f=>f.family+' '+f.status).join())"))
T('glas',ev("new Promise(r=>{const u=new SpeechSynthesisUtterance('Bok, Leona!');u.onend=()=>r('kraj');u.onerror=()=>r('nema glasa');speechSynthesis.speak(u);setTimeout(()=>r('istek'),15000)})"))
fps="new Promise(r=>{let n=0,t=performance.now();const f=()=>{n++;const d=performance.now()-t;d>4000?r((n/d*1000).toFixed(1)):requestAnimationFrame(f)};f()})"
scr="JSON.stringify([document.body.dataset.scr,[...document.querySelectorAll('.scr.on,.screen.on')].map(e=>e.id).join()])"
def klik(t):return ev("(()=>{const b=[...document.querySelectorAll('button')].find(b=>b.getClientRects().length&&b.textContent.includes("+json.dumps(t)+"));if(!b)return'nema gumba';b.scrollIntoView({block:'center'});b.click();return document.getElementById('title').textContent})()")
top=lambda:(sh('dumpsys activity activities | grep -m1 topResumedActivity') or '?')[-90:]
def slobodno():
    for q in range(8):
        f=sh('dumpsys window | grep mCurrentFocus')
        if 'razvoj/' in f and 'Not Responding' not in f:return 'aplikacija ima fokus'
        print('smeta:',f,flush=True)
        if 'Not Responding' in f and 'mfdigital' not in f:
            x=sh('uiautomator dump /sdcard/u.xml >/dev/null; cat /sdcard/u.xml');import re
            m=re.search(r'text="(?:Wait|Close app)"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',x)
            if m:a=list(map(int,m.groups()));sh(f'input tap {(a[0]+a[2])//2} {(a[1]+a[3])//2}')
        elif 'mfdigital' in f and 'Not Responding' in f:return 'UČILICA NE ODGOVARA'
        else:sh('am start -n '+P+'/hr.mfdigital.'+D+'.MainActivity')
        time.sleep(5)
    return 'NIJE U FOKUSU'
T('fokus',slobodno())
for _ in range(4):ev("speechSynthesis.speak(new SpeechSynthesisUtterance('bok'))");time.sleep(1)
while 'razvoj/' not in sh('dumpsys window | grep mCurrentFocus') or sh('uiautomator dump /sdcard/u.xml >/dev/null; grep -c Hrvatski /sdcard/u.xml')!='0':
    shot('poruka-glas');sh('input keyevent BACK');time.sleep(2)
    if N[0]>9:break
T('fokus 2',slobodno());shot('ime');T('upis imena',ev("(()=>{const i=document.querySelector('.kidinp');i.scrollIntoView({block:'center'});const r=i.getBoundingClientRect();return Math.round((r.left+r.width/2)*devicePixelRatio)+' '+Math.round((r.top+r.height/2)*devicePixelRatio)})()"))
time.sleep(1);xy=ev("(()=>{const r=document.querySelector('.kidinp').getBoundingClientRect();return Math.round((r.left+r.width/2)*devicePixelRatio)+' '+Math.round((r.top+r.height/2)*devicePixelRatio)})()");sh('input tap '+xy);time.sleep(3);shot('tipkovnica')
T('polje vidljivo uz tipkovnicu',ev("(()=>{const r=document.querySelector('.kidinp').getBoundingClientRect();return [Math.round(r.bottom),innerHeight,r.bottom<=innerHeight].join()})()"))
sh('input text Leona');time.sleep(2);T('upisano',ev("document.querySelector('.kidinp').value"));back();T('Gotovo',klik('Gotovo'));time.sleep(2);shot('pocetna')
T('Snimi glas',ev("[...document.querySelectorAll('.tile')].some(t=>t.textContent.includes('Snimi'))"))
T('Škola',klik('Škola'));time.sleep(2);shot('skola');back();T('natrag na',ev("document.getElementById('title').textContent"))
T('verzija',ev("document.querySelector('.ver').textContent"))
def vis():return ev("[document.documentElement.scrollWidth<=innerWidth,Math.round([...document.querySelectorAll('.mm-c')].pop().getBoundingClientRect().bottom)<=innerHeight].join()")
T('Memori',klik('Memori'));time.sleep(2);shot('memori');T('12 parova',klik('12'));T('životinje',klik('Životinje'));time.sleep(2.5);T('kartice stanu',vis());xy=ev("(()=>{const r=document.querySelector('.mm-c').getBoundingClientRect();return Math.round((r.left+r.width/2)*devicePixelRatio)+' '+Math.round((r.top+r.height/2)*devicePixelRatio)})()");sh('input tap '+xy);time.sleep(1.5);T('okrenuta dodirom',ev("document.querySelector('.mm-c').classList.contains('up')"));shot('kartice')
T('cijela partija',ev("(async()=>{const c=[...document.querySelectorAll('.mm-c')],s=ms=>new Promise(r=>setTimeout(r,ms));const k=c.map(x=>x.querySelector('.mm-f').innerHTML);for(let g=0;g<60&&document.querySelector('.mm-g');g++){const a=c.findIndex(x=>!x.classList.contains('par'));if(a<0){await s(500);continue}const o=c.findIndex(x=>x.classList.contains('up')&&!x.classList.contains('par'));const i=o<0?a:o;const j=k.findIndex((x,q)=>q!==i&&x===k[i]);if(o<0)c[i].click();c[j].click();await s(700)}return (document.querySelector('.card')||{innerText:'NEDOVRŠENO'}).innerText.replace(/\\n+/g,' | ')})()"))
shot('memori-kraj');back();back();T('natrag na',ev("document.getElementById('title').textContent"))
T('Boje',klik('Boje'));T('Miješanje',klik('Miješanje boja'));time.sleep(1);T('Slikaj',klik('Slikaj i miješaj'));time.sleep(1.5)
def potez(y):
    b=json.loads(ev("(()=>{const r=document.querySelector('.sl-box').getBoundingClientRect();return JSON.stringify([r.left,r.top,r.width,r.height].map(v=>v*devicePixelRatio))})()"));sh('input swipe %d %d %d %d 900'%(b[0]+b[2]*.15,b[1]+b[3]*y,b[0]+b[2]*.85,b[1]+b[3]*y));time.sleep(1.2)
step('potez žutom',lambda:potez(.4));T('plava',ev("document.querySelector('.pot[data-n=plava]').click()"));step('potez plavom',lambda:potez(.45));T('zbirka nakon slikanja',ev("localStorage.getItem('leona-uci-zbirka')"));T('dno slikanja',ev("[Math.round(document.querySelector('.wrap').getBoundingClientRect().bottom),innerHeight].join()"));shot('slikaj');back()
for n in ('Slastičarnica boja','Pogodi nijansu','Krug boja','Moja zbirka boja'):T(n,klik(n));time.sleep(1.2);shot('boje');back(1)
back();back();T('natrag na',ev("document.getElementById('title').textContent"))
T('Dinosauri',klik('Dinosauri'));time.sleep(2);shot('dinosauri');back()
ev("window.__app.parentCorner?__app.parentCorner():0");T('roditelji',ev("document.getElementById('title').textContent"))
if 0:T('vrata',ev("(()=>{const b=[...document.querySelectorAll('.parentBtn')].pop();b.scrollIntoView();b.dispatchEvent(new PointerEvent('pointerdown',{bubbles:true}));return 1})()"));time.sleep(2.6);T('račun',ev("(()=>{const m=document.body.innerText.match(/(\\d+) × (\\d+)/);if(!m)return'nema';const b=[...document.querySelectorAll('button')].find(b=>b.textContent==String(m[1]*m[2]));b.click();return m[0]})()"));time.sleep(1.5)
T('račun',ev("(()=>{const m=document.body.innerText.match(/(\\d+) × (\\d+)/);if(!m)return'nema';const b=[...document.querySelectorAll('button')].find(b=>b.textContent==String(m[1]*m[2]));b.click();return m[0]})()"));time.sleep(1.5)
shot('roditelji');T('Privatnost',klik('Privatnost'));time.sleep(1);shot('privatnost');back();T('natrag na',ev("document.getElementById('title').textContent"))
T('Spremi kopiju',klik('Spremi kopiju'));time.sleep(4);shot('spremanje');T('prozor',top())
def spremi():
    sh('uiautomator dump /sdcard/u.xml');x=sh('cat /sdcard/u.xml');import re
    m=re.search(r'text="(?:SAVE|Save|SPREMI|Spremi)"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',x)
    if not m:return 'nema gumba'
    a=list(map(int,m.groups()));sh(f'input tap {(a[0]+a[2])//2} {(a[1]+a[3])//2}');time.sleep(3);return sh('find /sdcard -name "ucilica-kopija*" | head -3')
step('datoteka',spremi);T('poruka',ev("document.querySelector('.bkc').innerText.slice(0,160)"));shot('spremljeno')
T('Vrati',klik('Vrati iz datoteke'));time.sleep(4);T('prozor',top());shot('odabir');back(2);T('nakon odustajanja',top())
# izlaz s naslova i glas kad uređaj ima mrežu (aplikacija je i dalje nema)
sh('svc wifi enable; svc data enable; am force-stop '+P);time.sleep(12);sh('am start -W -n '+P+'/hr.mfdigital.'+D+'.MainActivity');time.sleep(25);W=con()
for i in range(4):
    T('glas uz mrežu',ev("new Promise(r=>{const t=performance.now(),u=new SpeechSynthesisUtterance('Bok, Leona! Idemo učiti.');u.onend=()=>r('kraj '+Math.round(performance.now()-t)+' ms');u.onerror=()=>r('nema glasa');speechSynthesis.speak(u);setTimeout(()=>r('istek'),15000)})"));time.sleep(8)
shot('glas');T('poruka o glasu',sh('dumpsys window | grep mCurrentFocus'))
T('na internet iz igre',ev("fetch('https://github.com/',{mode:'no-cors'}).then(r=>'PROŠLO '+r.type,e=>'ne može')"))
sh('am force-stop '+P);sh('am start -W -n '+P+'/hr.mfdigital.'+D+'.MainActivity');time.sleep(15)
sh('input keyevent BACK');time.sleep(.8);shot('izlaz-poruka');sh('input keyevent BACK');time.sleep(2);T('izlaz s naslova',(sh('dumpsys activity activities | grep -m1 topResumedActivity') or '?')[-80:])
