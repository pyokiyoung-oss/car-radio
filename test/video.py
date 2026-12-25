exec(open('test/ui.py').read().split('with sync')[0])
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--no-sandbox'])
    for w,h in [(800,480),(1280,720),(1920,720),(400,480),(640,720),(412,840),(360,700),(840,390)]:
        pg=b.new_page(viewport={'width':w,'height':h}); er=[]; pg.on('pageerror',lambda e:er.append(str(e))); pg.add_init_script(mock); pg.goto('file://'+__import__('os').getcwd()+'/assets/index.html'); pg.evaluate('want()'); pg.wait_for_timeout(80)
        assert pg.inner_text('#vb')=='유튜브'; pg.click('#vb'); assert pg.evaluate('Native._y').endswith('@radiombc/streams') and not pg.evaluate('Native._v')
        pg.click('[data-id=kbscool]'); assert pg.inner_text('#vb')=='영상'
        pg.screenshot(path=f'out/m{w}x{h}.png')
        pg.click('#vb'); bx=pg.evaluate('Native._b'); assert bx[2]>0 and bx[0]+bx[2]<=w and bx[1]+bx[3]<=h
        ov=pg.evaluate("[...document.querySelectorAll('.vr button,.vt')].filter(e=>e.offsetParent&&(e.scrollWidth>e.clientWidth+1||e.getBoundingClientRect().bottom>innerHeight)).map(e=>e.textContent)")
        lap=pg.evaluate("(()=>{let v=document.querySelector('.vp').getBoundingClientRect(),g=document.querySelector('.grid').getBoundingClientRect();return innerWidth/innerHeight<1.4?[v.bottom,g.top,innerHeight]:0})()")
        pg.screenshot(path=f'out/v{w}x{h}.png')
        pg.click('#vy'); assert 'KBS_CoolFM' in pg.evaluate('Native._y')
        assert pg.evaluate('closePanel()') and not pg.evaluate('Native._v') and pg.evaluate('Native._b')[2]==0
        pg.evaluate("Native._n='지금은 영상이 없는 시간이에요';onState()"); assert '없는' in pg.inner_text('#st')
        pg.evaluate("Native._n='';Native.play('kbs3');onState()"); assert not pg.is_visible('#vb')
        print(w,h,er,[round(x) for x in bx],ov,lap)
