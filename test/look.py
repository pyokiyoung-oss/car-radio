"""테마와 꾸미기: 저장·잘림·글씨 대비 시험"""
exec(open('test/ui.py').read().split('with sync')[0])
OV="(q)=>[...document.querySelectorAll(q)].filter(e=>e.offsetParent&&(e.scrollWidth>e.clientWidth+1||!e.matches('.info,.num')&&e.scrollHeight>e.clientHeight+1||e.closest('.panel')&&e.getBoundingClientRect().bottom>innerHeight+1)).map(e=>e.className+':'+e.textContent.slice(0,20))"
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--no-sandbox']); first=True
    for w,h in [(800,480),(1280,720),(1920,720),(840,390),(400,480),(640,720),(690,829),(412,840),(344,820)]:
        pg=b.new_page(viewport={'width':w,'height':h},device_scale_factor=1.5); er=[]; pg.on('pageerror',lambda e:er.append(str(e))); pg.add_init_script(mock+";Native._c='kbscool'"); pg.goto('file://'+__import__('os').getcwd()+'/assets/index.html'); pg.evaluate('want()'); pg.wait_for_timeout(80); bad=[]
        sg='.top .sg' if w/h>1.4 else '.small .sg'
        if first:   # 모든 테마×색의 대비를 계산으로 확인
            low=pg.evaluate("""()=>{let o=[],n=0;for(const k in THEME)for(const c in TINT){const q=palette(k,c);const surf=[q.sf,q.s1,q.s2,q.fl,q.r1,q.r2];
              const t=[...surf.flatMap(s=>['fg','hi','fq','mu','pg'].map(x=>[x,q[x],s,4.5])),['st',q.st,q.bg,4.5],['fg',q.fg,q.bg,4.5],['mu',q.mu,q.bg,4.5],['hi',q.hi,q.bg,4.5],['dm',q.dm,q.bg,4.5],['onpt',q.onpt,q.pt,4.5],['selfg',q.selfg,q.selbg,4.5],['sm',q.sm,q.selbg,4.5],['sfq',q.sfq,q.selbg,4.5],['ln',q.ln,q.bg,3],['glow',q.dm,q.gl,3]];
              for(const [x,a,s,m] of t){n++;if(con(a,s)<m)o.push([k,c,x,s,con(a,s).toFixed(2)].join(' '))}}return [n,o]}"""); print('대비 검사',low[0],'건, 미달',low[1]); assert not low[1]; first=False
        pg.click(sg); bad+=pg.evaluate(OV,'#settings button'); pg.click('#thname')
        for k in ['black','wood','ocean','forest','neon','light','cream','night']:
            pg.click(f'#tgrid [data-k={k}]'); assert pg.evaluate('Native.P.theme')==k and pg.evaluate("Object.keys(THEME[theme()].d).every(d=>part(d)===THEME[theme()].d[d])")
            bad+=pg.evaluate(OV,'#tgrid button,#tgrid i'); 
            if k=='light': pg.screenshot(path=f'out/th{w}.png')
            pg.evaluate("document.getElementById('themes').className='panel'"); bad+=pg.evaluate(OV,'.tile,.now,.info,.btns button'); pg.screenshot(path=f'out/t{w}_{k}.png'); pg.evaluate("document.getElementById('themes').className='panel show'")
        assert pg.evaluate('closePanel()'); pg.click(sg); pg.click('#dcname')
        for t in pg.evaluate("Object.keys(PART)"):
            pg.click(f'#tabs [data-t={t}]')
            for k in pg.evaluate(f"Object.keys(PART.{t}[1])"):
                pg.click(f'#dgrid [data-k={k}]'); assert pg.evaluate(f'Native.P.{t}')==k; bad+=pg.evaluate(OV,'#deco button,#deco i,#deco .num')
                pg.evaluate("document.getElementById('deco').className='panel'"); bad+=pg.evaluate(OV,'.tile,.now,.info,.btns button'); pg.evaluate("document.getElementById('deco').className='panel show'")
            pg.screenshot(path=f'out/dc{w}_{t}.png')
        assert pg.evaluate('closePanel()'); print(w,h,er,sorted(set(bad))); assert not er and not bad
