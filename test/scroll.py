src=open('test/ui.py').read().split('with sync')[0]; exec(src)
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--no-sandbox']); pg=b.new_page(viewport={'width':800,'height':480})
    pg.add_init_script(mock); pg.goto('file://'+__import__('os').getcwd()+'/assets/index.html')
    pg.evaluate("Native._c='kbs3';onState()"); r=pg.evaluate("(()=>{let r=document.querySelector('.tile.sel').getBoundingClientRect();return [r.top,r.bottom,document.querySelector('.tile.sel').textContent]})()"); print(r); assert r[0]>=0 and r[1]<=480
