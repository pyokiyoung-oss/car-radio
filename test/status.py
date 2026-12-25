"""안내 문구, 편성표 재시도, 같은 주파수 선국 시험"""
exec(open('test/ui.py').read().split('with sync')[0])
U='file://'+__import__('os').getcwd()+'/assets/index.html'
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--no-sandbox'])
    def new(w=800,h=480,extra=''):
        pg=b.new_page(viewport={'width':w,'height':h}); pg.add_init_script(mock+extra); pg.goto(U); return pg
    pg=new(extra=";Native.guide=function(i){if(i=='kbscool')this._k=(this._k||0)+1;setTimeout(()=>onGuide(i,kst().d,null),5)}")
    pg.evaluate("Native._c='kbscool';onState()"); pg.wait_for_timeout(60); n=lambda:pg.evaluate('Native._k')
    def later(ms): pg.evaluate(f"G.kbscool.at-={ms};want()"); pg.wait_for_timeout(40); return n()
    assert n()==1 and later(50000)==1 and later(11000)==2 and later(61000)==2 and later(60000)==3
    pg.click('#pg'); assert n()==4; pg.wait_for_timeout(40); assert '받지 못했어요' in pg.inner_text('#glist'); pg.evaluate('closePanel()')
    pg.evaluate("Native._n='영상 안내';Native._s='offline';onState()"); assert pg.inner_text('#st')=='연결 안 됨 · 재시도 중'
    pg.evaluate("Native._s='playing';onState()"); assert pg.inner_text('#st')=='영상 안내'
    for r in ['창원','목포','춘천','강릉']:
        pg=new(); pg.click('.top .rg'); pg.click(f'#rgrid button:has-text("{r}")')
        a,c=pg.evaluate("(()=>{for(const a of list)for(const c of list)if(a!==c&&a.freq===c.freq)return[a.id,c.id]})()")
        pg.evaluate(f"Native._c='{a}';onState()"); pg.wait_for_timeout(750); d=pg.query_selector('#dial').bounding_box()
        tap=lambda:(pg.mouse.click(d['x']+d['width']/2,d['y']+d['height']/2),pg.evaluate('Native._c'))[1]
        assert [tap(),tap()]==[c,a],r
    for w,h in [(400,480),(344,820),(412,840),(640,720),(690,829)]:
        pg=new(w,h); pg.click('.small .sg'); r=pg.evaluate("(()=>{let p=document.getElementById('settings'),f=document.querySelector('.foot').getBoundingClientRect();return [f.height>0,f.bottom<=innerHeight,p.scrollHeight-p.clientHeight]})()"); print(w,h,r); pg.screenshot(path=f'out/set{w}.png')
print('ok')
