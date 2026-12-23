#!/usr/bin/env python3
"""Slaže sadržaj Android aplikacije iz web Učilice.
Razlike prema webu: nema donacije, nema snimanja glasa (mikrofona), kopija se sprema kroz Android, politika privatnosti je ugrađena."""
import os,re,shutil
D=os.path.dirname(os.path.abspath(__file__));W=D+'/app/src/main/assets/www'
shutil.rmtree(W,ignore_errors=True);os.makedirs(W)
s=open(D+'/../index.html',encoding='utf-8').read()
def van(a,b,novo='',uklj=True):
    """zamijeni sve od a do b"""
    global s
    assert s.count(a)==1,(s.count(a),a);i=s.index(a);j=s.index(b,i+len(a))+(len(b) if uklj else 0);s=s[:i]+novo+s[j:]
def zam(a,b):
    global s
    assert s.count(a)==1,(s.count(a),a);s=s.replace(a,b)
s,n=re.subn(r'<link rel="(manifest|icon|apple-touch-icon)"[^>]*>\n','',s);assert n>=3
s,n=re.subn(r"<script>if\('serviceWorker' in navigator\).*?</script>\n",'',s,flags=re.S);assert n==1
# donacija
zam('const SHOW_DONATE=true;\n','')
van("  if(SHOW_DONATE){","<b>#markof355</b>'));w.appendChild(d);}\n")
# snimanje glasa
van("  {n:'Snimi glas',","go:()=>modSnimi()},\n")
van(",['Snimi glas','🎤'","]]") if "['Snimi glas','🎤',['Snimi glas'],[1,5,15]]" not in s else zam("['Snimi glas','🎤',['Snimi glas'],[1,5,15]],",'')
van("const RECW=[[","say('Snimi svoj glas! Dodirni mikrofon i reci: '+wd[0],{prompt:true});}\n","function micBlocked(){return'';}\nfunction modSnimi(){home();}\n")
# bez unaprijed upisanog rođendana
s,n=re.subn(r'const BDAY=\{[^}]*\};','const BDAY={m:0,d:1,y:new Date().getFullYear()-5};',s);assert n==1
zam('`🎂 Rođendan (${BDAY.d}.${BDAY.m+1}.)`',"'🎂 Rođendan'")
# sigurnosna kopija
zam("const txt=JSON.stringify(backupMake());\n","const txt=JSON.stringify(backupMake());if(window.Android){window.__spremljeno=ok=>{if(ok)done();};Android.saveFile(name(),txt);return;}\n")
# politika privatnosti
p=open(D+'/privatnost.html',encoding='utf-8').read();p=re.search(r'<main>(.*?)</main>',p,re.S).group(1).strip()
import json
zam("{const _x=parentExtras;parentExtras=function(){_x();backupCard();};}","function privScreen(){const w=screen('Privatnost',()=>{const g=parentGate;parentGate=f=>f();parentCorner();parentGate=g;},'var(--ink)');const c=el('div','card priv');c.innerHTML="+json.dumps(p,ensure_ascii=False).replace('</','<\\/')+";w.appendChild(c);}\n{const _x=parentExtras;parentExtras=function(){_x();backupCard();const w=view.querySelector('.wrap');if(w){const r=el('div','row');r.appendChild(button('btn soft','🔒 Privatnost',privScreen));w.appendChild(r);}};}")
i=s.index('<title>');s=s[:i]+'<script>\n'+open(D+'/omot.js',encoding='utf-8').read()+'</script>\n<style>.priv{align-items:stretch!important;text-align:left!important;font-size:17px;line-height:1.5}.priv h1{font-size:26px;margin:0 0 6px}.priv h2{font-size:20px;margin:18px 0 4px}.priv p,.priv ul{margin:6px 0}.priv li{margin:4px 0}</style>\n'+s[i:]
for z in ['kekspay','KEKS','markof355','getUserMedia','serviceWorker','ynology']:assert z not in s,z
open(W+'/index.html','w',encoding='utf-8').write(s)
shutil.copytree(D+'/../fonts',W+'/fonts')
print('spremno',len(s))
