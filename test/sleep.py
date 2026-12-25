exec(open('test/ui.py').read().split('with sync')[0])
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--no-sandbox'])
    for w,h in [(412,840),(360,700),(840,390),(800,480),(1280,720),(1920,720),(400,480),(640,720)]:
        pg=b.new_page(viewport={'width':w,'height':h}); er=[]; pg.on('pageerror',lambda e:er.append(str(e))); pg.add_init_script(mock); pg.goto('file://'+__import__('os').getcwd()+'/assets/index.html')
        pg.evaluate('want()'); pg.wait_for_timeout(100); btn='.top .sg' if w/h>1.4 else '.small .sg'
        assert '취침' not in pg.inner_text('#st')
        def fit(q): return pg.evaluate("q=>[...document.querySelectorAll(q)].filter(e=>{let r=e.getBoundingClientRect();return e.offsetParent&&(r.bottom>innerHeight||r.right>innerWidth||e.scrollWidth>e.clientWidth+1)}).map(e=>e.textContent)",q)
        pg.click(btn); a=fit('#settings button'); pg.click('#slbtn'); f=fit('#sleep button,#sleep .ph span'); 
        pg.click('#slgrid button:has-text("1시간 30분")'); pg.wait_for_timeout(120); assert pg.evaluate('Native._sl')==5400; vis=pg.evaluate("[...document.querySelectorAll('.slm')].filter(e=>e.offsetParent).map(e=>e.textContent)"); assert vis==['90분'],vis; bad=pg.evaluate("(()=>{let e=[...document.querySelectorAll('.slm')].find(e=>e.offsetParent).getBoundingClientRect();return [...document.querySelectorAll('.btns,.name,#pg')].filter(x=>x.offsetParent).filter(x=>{let r=x.getBoundingClientRect();return r.left<e.right-1&&r.right>e.left+1&&r.top<e.bottom-1&&r.bottom>e.top+1}).map(x=>x.className||x.id)})()"); pg.evaluate('Native._sl=1800;onState()'); pg.wait_for_timeout(1200)
        ov=pg.evaluate("(()=>{const R=document.createRange();R.selectNodeContents(document.querySelector('#freq'));const f=R.getBoundingClientRect(),s=document.querySelector('#st').getBoundingClientRect(),n=document.querySelector('#name').getBoundingClientRect();return innerWidth/innerHeight>1.4?[Math.round(s.left-f.right),Math.round(n.top-s.bottom)]:0})()")
        pg.screenshot(path=f'out/zm{w}.png'); pg.click(btn); c=fit('#settings button'); pg.screenshot(path=f'out/zs{w}.png'); pg.click('#slbtn'); f+=fit('#sleep button,#sleep .ph span'); pg.screenshot(path=f'out/zp{w}.png')
        pg.click('#slgrid button:has-text("예약 취소")'); pg.wait_for_timeout(120); assert pg.evaluate('Native._sl')==0 and not pg.evaluate("document.querySelector('.slm.on')")
        clip=pg.evaluate("[...document.querySelectorAll('.tile .p')].filter(e=>e.offsetParent&&e.getBoundingClientRect().bottom>e.closest('.tile').getBoundingClientRect().bottom).length")
        pg.evaluate("G[Native._c].p=[[kst().m-10,kst().m+50,'시험 방송','']];sleeps();document.getElementById('sleep').className='panel show'"); f+=fit('#sleep button'); pg.click('#slgrid button:has-text("이 방송 끝까지")'); assert 49<=pg.evaluate('Native._sl')/60<=50
        print(w,h,er,a,f,c,ov,'잘림',clip,'아이콘 겹침',bad)
