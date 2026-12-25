exec(open('test/ui.py').read().split('with sync')[0])
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--no-sandbox'])
    for w,h,m in [(690,780,0),(690,829,0),(829,640,0),(600,700,0),(344,820,0),(640,720,1)]:
      for vals in ("'1','big'","'1','all'"):
        n,z=vals.replace("'","").split(',')
        pg=b.new_page(viewport={'width':w,'height':h}); er=[]; pg.on('pageerror',lambda e:er.append(str(e))); pg.add_init_script(('window.__multi=1;' if m else '')+mock+f";Native.P.size='{z}';Native._c='kbsclassic'"); pg.goto('file://'+__import__('os').getcwd()+'/assets/index.html')
        pg.evaluate('want()'); pg.wait_for_timeout(900)
        r=pg.evaluate("""()=>{let T=[...document.querySelectorAll('.tile')],P=T.filter(t=>t.querySelector('.p').offsetParent&&t.querySelector('.p').textContent);
          let clip=T.filter(t=>[...t.children].some(c=>c.offsetParent&&(c.getBoundingClientRect().bottom>t.getBoundingClientRect().bottom+1||(!c.classList.contains('p')&&c.getBoundingClientRect().right>t.getBoundingClientRect().right)))).length;
          let a=[...document.querySelectorAll('.now>*')].filter(e=>e.offsetParent).map(e=>e.getBoundingClientRect()),o=0;for(let i=1;i<a.length;i++)o=Math.max(o,a[i-1].bottom-a[i].top);
          let N=document.querySelector('.now');return {roomy:document.body.classList.contains('roomy'),names:P.length,tiles:T.length,clip,over:Math.round(o),now:N.scrollHeight-N.clientHeight}}""")
        pg.evaluate("Native._st=Native._sl=5400;onState()"); pg.wait_for_timeout(1200); pg.screenshot(path=f'out/f{w}x{h}{z}.png')
        extra=''
        if z=='big':
            for pn in ('guide','settings','regions','sleep','shapes'):
                pg.evaluate("n=>{closePanel();if(n=='guide'){openG=Native._c;guide()}if(n=='sleep')sleeps();document.getElementById(n).className='panel show';if(n=='shapes')shapes()}",pn)
                x=pg.evaluate("n=>[...document.querySelectorAll('#'+n+' button')].filter(e=>{let r=e.getBoundingClientRect();return r.bottom>innerHeight||r.right>innerWidth||e.scrollWidth>e.clientWidth+1}).map(e=>e.textContent)",pn)
                if x: extra+=pn+str(x)
                pg.screenshot(path=f'out/f{w}{pn}.png')
            pg.evaluate("closePanel();Native._c='kbscool';Native._v=true;onState()"); pg.screenshot(path=f'out/f{w}video.png')
        print(w,h,z,er,r,extra)
