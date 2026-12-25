exec(open('test/ui.py').read().split('with sync')[0])
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--no-sandbox'])
    for w,h in [(800,480),(1280,720),(1920,720),(400,480),(640,720),(412,840),(360,700),(840,390)]:
        pg=b.new_page(viewport={'width':w,'height':h},device_scale_factor=1.5); er=[]; pg.on('pageerror',lambda e:er.append(str(e))); pg.add_init_script(mock); pg.goto('file://'+__import__('os').getcwd()+'/assets/index.html')
        pg.evaluate('want()'); pg.wait_for_timeout(100); btn='.top .sg' if w/h>1.4 else '.small .sg'
        for k in ['wave','line','classic','tuner']:
            pg.click(btn); pg.click('#dcname'); pg.click('[data-t=dial]'); pg.click(f'#dgrid [data-k={k}]'); assert pg.evaluate('Native.P.dial')==k
            if k=='wave': fit=pg.evaluate("[...document.querySelectorAll('.sh')].every(e=>e.getBoundingClientRect().bottom<=innerHeight&&e.scrollHeight<=e.clientHeight+1)"); pg.screenshot(path=f'out/shapes{w}x{h}.png')
            assert pg.evaluate('closePanel()')
            pg.evaluate("Native._c='kbs1';onState()"); pg.wait_for_timeout(750); assert abs(pg.evaluate('D.f')-97.3)<.01
            pg.query_selector('#dial').screenshot(path=f'out/d_{k}_{w}.png')
            pg.screenshot(path=f'out/{k}{w}x{h}.png')
            # 끌어서·눌러서 선국
            d=pg.query_selector('#dial').bounding_box(); Y=d['y']+d['height']/2; ab=pg.evaluate('shape().abs||0'); W=d['width']
            X=lambda f:d['x']+(W*ab+(f-87)/21.5*W*(1-2*ab) if ab else W/2+(f-97.3)*W/max(6,min(11,W/48)))
            pg.mouse.click(X(98.1),Y); assert pg.evaluate('Native._c')=='cbsfm',(k,w,pg.evaluate('Native._c')); pg.wait_for_timeout(700)
            if ab: pg.mouse.move(X(98.1),Y); pg.mouse.down(); pg.mouse.move(X(103.6),Y,steps=5); pg.mouse.up(); assert pg.evaluate('Native._c')=='sbslove',(k,w)
        print(w,h,er,fit)
