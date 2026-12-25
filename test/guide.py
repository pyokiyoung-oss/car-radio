exec(open('test/ui.py').read().split('with sync')[0])
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--no-sandbox'])
    for w,h in [(800,480),(1280,720),(1920,720),(400,480),(640,720),(412,840),(360,700),(840,390)]:
        pg=b.new_page(viewport={'width':w,'height':h}); er=[]; pg.on('pageerror',lambda e:er.append(str(e))); pg.add_init_script(mock+";Native.play&&(Native._c='kbscool')"); pg.goto('file://'+__import__('os').getcwd()+'/assets/index.html')
        pg.evaluate('want()'); pg.wait_for_timeout(100); pg.screenshot(path=f'out/g{w}x{h}.png')
        t=pg.inner_text('#pt'); n=pg.evaluate('Native._g'); pg.evaluate('want();want()'); again=pg.evaluate('Native._g')-n
        now=pg.evaluate("[...document.querySelectorAll('.now')].map(e=>[e.scrollHeight,e.clientHeight])"); fit=pg.evaluate("(()=>{let a=[...document.querySelectorAll('.now>*')].filter(e=>e.offsetParent).map(e=>e.getBoundingClientRect());let o=0;for(let i=1;i<a.length;i++)o=Math.max(o,a[i-1].bottom-a[i].top);return Math.round(o)})()")
        pg.click('#pg'); assert pg.query_selector_all('.gi.on').__len__()==1; pg.screenshot(path=f'out/gl{w}x{h}.png')
        ov=pg.evaluate("[...document.querySelectorAll('#guide button,#guide .gi')].filter(e=>e.scrollWidth>e.clientWidth+1||e.getBoundingClientRect().right>innerWidth).map(e=>e.textContent)")
        pg.click('#gw'); assert pg.evaluate('Native._pg')=='kbscool'; assert pg.evaluate('closePanel()')
        pg.evaluate("Native._c='mbcsfm';onState()"); pg.wait_for_timeout(60); assert pg.inner_text('#pt')==''; pg.click('#pg'); pg.wait_for_timeout(60); assert '받지 못했어요' in pg.inner_text('#glist'); pg.evaluate('closePanel()')
        pg.evaluate("document.getElementById('settings').className='panel show'"); q=pg.evaluate("[...document.querySelectorAll('#settings .opt')].every(e=>{let r=e.getBoundingClientRect();return r.bottom<=innerHeight&&e.scrollWidth<=e.clientWidth+1})"); pg.screenshot(path=f'out/set{w}x{h}.png')
        pg.click('#names button:has-text("숨김")'); assert not pg.evaluate("document.body.classList.contains('pn')")
        print(w,h,er,t,again,now,'겹침',fit,ov,q)
    # 긴 안내문이 숫자와 겹치지 않는지
    for w,h in [(800,480),(1280,720),(1920,720),(840,390)]:
        pg=b.new_page(viewport={'width':w,'height':h}); pg.add_init_script(mock); pg.goto('file://'+__import__('os').getcwd()+'/assets/index.html') if 0 else pg.goto('file://'+__import__('os').getcwd()+'/assets/index.html')
        pg.evaluate("Native._c='sbspower';Native._s='offline';onState()"); pg.wait_for_timeout(700)
        o=pg.evaluate("(()=>{const R=document.createRange();R.selectNodeContents(document.querySelector('#freq'));const f=R.getBoundingClientRect(),s=document.querySelector('#st').getBoundingClientRect(),n=document.querySelector('#name').getBoundingClientRect();return [Math.round(s.left-f.right),Math.round(n.top-s.bottom)]})()")
        pg.screenshot(path=f'out/off{w}.png'); print('안내문',w,h,o)
