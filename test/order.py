exec(open('test/ui.py').read().split('with sync')[0])
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--no-sandbox'])
    for w,h in [(800,480),(400,480),(1280,720),(640,720),(1920,720)]:
        pg=b.new_page(viewport={'width':w,'height':h}); er=[]; pg.on('pageerror',lambda e:er.append(str(e))); pg.add_init_script(mock); pg.goto('file://'+__import__('os').getcwd()+'/assets/index.html'); pg.evaluate('want()'); pg.wait_for_timeout(80)
        def hold(i):
            pg.evaluate("i=>document.querySelector('[data-id='+i+']').scrollIntoView()",i); t=pg.query_selector(f'[data-id={i}]').bounding_box(); pg.mouse.move(t['x']+20,t['y']+20); pg.mouse.down(); pg.wait_for_timeout(800); pg.mouse.up()
        act=lambda x:pg.click(f'#sacts button:has-text("{x}")')
        F=lambda:pg.evaluate('Native.P.favs')
        cur=pg.evaluate('Native._c')
        hold('ytn'); act('맨 위로'); pg.click('#sdone')
        hold('ebs'); act('맨 위로'); assert F()=='ebs,ytn'; act('한 칸 뒤'); assert F()=='ytn,ebs'; pg.evaluate('closePanel()')
        hold('kbs1'); act('즐겨찾기 끝'); assert F()=='ytn,ebs,kbs1'; act('한 칸 앞'); assert F()=='ytn,kbs1,ebs'
        assert pg.evaluate("document.querySelectorAll('.tile.edit').length")==1
        bad=pg.evaluate("[...document.querySelectorAll('.sheet button,.hint')].filter(e=>e.scrollWidth>e.clientWidth+1).map(e=>e.textContent)")
        r=pg.evaluate("(()=>{let a=document.querySelector('.tile.edit').getBoundingClientRect(),b=document.querySelector('.sheet>div').getBoundingClientRect();return [a.top,a.bottom,b.top]})()")
        pg.screenshot(path=f'out/order{w}x{h}.png')
        act('원래대로'); assert F()=='ytn,ebs'; pg.mouse.click(w/2,3); assert pg.evaluate('editing')is None
        assert pg.evaluate("Native.P.order").startswith('ytn,ebs,mbcfm4u') and pg.evaluate('Native._c')==cur
        pg.evaluate("document.getElementById('settings').className='panel show'"); q=pg.evaluate("[...document.querySelectorAll('#settings .opt,.hint')].every(e=>{let r=e.getBoundingClientRect();return r.bottom<=innerHeight&&r.right<=innerWidth})")
        pg.screenshot(path=f'out/set{w}x{h}.png')
        print(w,h,er,bad,[round(x) for x in r],q)
