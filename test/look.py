"""버튼 모양: 모든 질감×모서리에서 저장·잘림·대비 시험"""
exec(open('test/ui.py').read().split('with sync')[0])
def L(c):
    v=[x/255 for x in c]; v=[x/12.92 if x<=.03928 else ((x+.055)/1.055)**2.4 for x in v]; return .2126*v[0]+.7152*v[1]+.0722*v[2]
def cr(a,b): a,b=sorted((L(a),L(b)),reverse=True); return (a+.05)/(b+.05)
from PIL import Image
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--no-sandbox'])
    for w,h in [(800,480),(1280,720),(1920,720),(840,390),(400,480),(640,720),(690,829),(412,840),(344,820)]:
        pg=b.new_page(viewport={'width':w,'height':h},device_scale_factor=1.5); er=[]; pg.on('pageerror',lambda e:er.append(str(e))); pg.add_init_script(mock+";Native._c='kbscool'"); pg.goto('file://'+__import__('os').getcwd()+'/assets/index.html'); pg.evaluate('want()'); pg.wait_for_timeout(80)
        assert pg.evaluate("document.body.classList.contains('b-soft')")
        pg.click('.top .sg' if w/h>1.4 else '.small .sg'); st=pg.evaluate("[...document.querySelectorAll('#settings button')].filter(e=>e.offsetParent&&(e.scrollWidth>e.clientWidth+1||e.getBoundingClientRect().bottom>innerHeight)).map(e=>e.textContent)"); pg.screenshot(path=f'out/lset{w}.png'); pg.click('#lkname'); bad=[]
        for c in ['sharp','round','mid']:
            pg.click(f'#corner [data-k={c}]')
            for k in ['flat','solid','line','soft']:
                pg.click(f'#lgrid [data-k={k}]'); assert pg.evaluate('Native.P.look+Native.P.corner')==k+c
                bad+=pg.evaluate("[...document.querySelectorAll('#looks button,#looks i')].filter(e=>e.scrollWidth>e.clientWidth+1||e.scrollHeight>e.clientHeight+1||e.getBoundingClientRect().bottom>innerHeight).map(e=>e.textContent)")
                if c=='mid' and k=='solid': pg.screenshot(path=f'out/lp{w}.png')
                pg.evaluate("document.getElementById('looks').className='panel'")
                bad+=pg.evaluate("[...document.querySelectorAll('.tile')].filter(e=>e.scrollWidth>e.clientWidth+1||e.scrollHeight>e.clientHeight+1).map(e=>e.textContent)")
                f=f'out/l{w}_{k}_{c}.png'; pg.screenshot(path=f)
                if w==800 and c=='mid':
                    r=pg.query_selector('.tile').bounding_box(); im=Image.open(f).convert('RGB'); q=[im.getpixel((int((r['x']+r['width']-9)*1.5),int((r['y']+r['height']*y)*1.5))) for y in(.12,.5,.9)]
                    print(k,'버튼/배경',[round(cr(x,(14,21,24)),2) for x in q],'방송사 글씨',round(cr(q[0],(169,184,184)),1))
                pg.evaluate("document.getElementById('looks').className='panel show'")
        assert pg.evaluate('closePanel()'); print(w,h,er,st,bad); assert not er and not st and not bad
