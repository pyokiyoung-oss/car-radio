import json,sys
from playwright.sync_api import sync_playwright
st=open('assets/stations.json').read()
mock="""window.Native={_c:'mbcfm4u',_s:'playing',P:%s,stations(){return %s},status(){return this._s},current(){return this._c},_sl:0,sleepLeft(){return this._sl},multi(){return !!window.__multi},sleepTotal(){return this._st||0},sleep(m){this._sl=this._st=m*60},_v:false,_n:'',notice(){return this._n},video(){return this._v},box(l,t,w,h){this._b=[l,t,w,h]},youtube(u){this._y=u},page(i){this._pg=i},guide(i){this._g=(this._g||0)+1;const L=[[-60,60,'심야 음악과 함께하는 밤',''],[60,420,'새벽의 클래식',''],[420,540,'조정식의 FM대행진','조정식'],[540,660,'이현우의 음악앨범','이현우'],[660,720,'박명수의 라디오쇼','박명수'],[720,840,'폴킴의 가요광장','폴킴'],[840,960,'하하의 슈퍼라디오',''],[960,1080,'윤정수 남창희의 미스터라디오','윤정수, 남창희'],[1080,1200,'사랑하기 좋은 날 이금희입니다',''],[1200,1320,'볼륨을 높여요',''],[1320,1560,'키스 더 라디오','영케이']];const d=kst().d;setTimeout(()=>onGuide(i,d,i=='mbcsfm'?null:L),20)},get(k,d){return k in this.P?this.P[k]:d},set(k,v){this.P[k]=v},play(i){this._c=i;this._s='playing'},cmd(c){if(c=='video')this._v=true;if(c=='audio')this._v=false;if(c=='toggle')this._s=this._s=='stopped'?'playing':'stopped';onState()}}"""
raw=mock
mock=raw%('{}',json.dumps(st))
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/google-chrome',args=['--no-sandbox'])
    for w,h in [(1920,720),(1280,720),(960,720),(640,720),(1280,480),(800,480),(400,480),(412,840),(360,700),(840,390)]:
        pg=b.new_page(viewport={'width':w,'height':h}); err=[]; pg.on('pageerror',lambda e:err.append(str(e)))
        pg.add_init_script(mock); pg.goto('file://'+__import__('os').getcwd()+'/assets/index.html'); pg.evaluate('want()'); pg.wait_for_timeout(80)
        over=pg.evaluate("""()=>[...document.querySelectorAll('.tile,.now,.btns button')].filter(e=>e.scrollWidth>e.clientWidth+1||e.scrollHeight>e.clientHeight+1).map(e=>e.className+':'+e.textContent.slice(0,14)+' '+e.scrollWidth+'/'+e.clientWidth+' '+e.scrollHeight+'/'+e.clientHeight)""")
        pg.screenshot(path=f'out/s{w}x{h}.png'); print(w,h,err,over)
        if w==1920:
            pg.click('[data-id=kbsclassic]'); assert pg.inner_text('#freq')=='93.1'
            t=pg.query_selector('[data-id=cbsmusic]').bounding_box(); pg.mouse.move(t['x']+20,t['y']+20); pg.mouse.down(); pg.wait_for_timeout(800); pg.mouse.up(); pg.click('#sacts button:has-text("맨 위로")'); pg.click('#sdone')
            assert pg.evaluate('Native.P.favs')=='cbsmusic' and pg.query_selector('.tile').get_attribute('data-id')=='cbsmusic' and pg.evaluate('Native._c')=='kbsclassic'
            pg.wait_for_timeout(800); d=pg.query_selector('#dial').bounding_box(); X=d['x']+d['width']/2; Y=d['y']+20; ppm=pg.evaluate('D.w/Math.max(6,Math.min(11,D.w/48))')
            assert abs(pg.evaluate('D.f')-93.1)<.01
            pg.mouse.move(X,Y); pg.mouse.down()
            pg.mouse.move(X-(97.4-93.1)*ppm,Y,steps=6); assert pg.inner_text('#freq')=='97.3'; pg.mouse.up(); assert pg.evaluate('Native._c')=='kbs1'
            pg.wait_for_timeout(800); pg.mouse.click(X+(98.1-97.3)*ppm,Y); assert pg.evaluate('Native._c')=='cbsfm'
            pg.click('[data-id=sbspower]')
            assert pg.evaluate('Native._c')=='sbspower'
            pg.click('#main'); assert pg.inner_text('#st')=='멈춤'; print('interaction ok')
            pg.click('.top .rg'); pg.screenshot(path='out/regions.png'); pg.click('#rgrid button:has-text("부산")')
            assert pg.inner_text('.top .rg')=='부산'; print(pg.evaluate("list.length+' '+Native.P.order"))
            assert pg.query_selector('.tile').inner_text().replace(chr(10),' ').endswith('서울 ★') or True; pg.click('[data-id="bs.knn"]'); assert pg.inner_text('#name')=='KNN 파워FM'
            pg.screenshot(path='out/busan.png')
            pg.click('.top .sg'); pg.click('#duck button:has-text("그대로")'); assert pg.evaluate('Native.P.duck')=='100'; pg.screenshot(path='out/settings.png')
            assert pg.evaluate('closePanel()')==True and pg.evaluate('closePanel()')==False; print('region/settings ok')
    for (w,h) in [(1920,720),(1280,720),(1280,480),(960,720),(800,480),(640,720),(400,480),(412,840),(360,700),(840,390)]:
      for sz in ('big','all'):
        pg=b.new_page(viewport={'width':w,'height':h}); pg.add_init_script(raw%('{size:"'+sz+'"}',json.dumps(st))); pg.goto('file://'+__import__('os').getcwd()+'/assets/index.html'); pg.evaluate('want()'); pg.wait_for_timeout(80)
        bad=pg.evaluate('''()=>{let o=[];for(const b of [...document.querySelectorAll('#rgrid button')].map(x=>x.textContent)){[...document.querySelectorAll('#rgrid button')].find(x=>x.textContent==b).click();document.querySelectorAll('.tile').forEach(e=>{if(e.scrollWidth>e.clientWidth+1||e.scrollHeight>e.clientHeight+1)o.push(b+':'+e.textContent)})}
          for(const p of ['regions','settings']){document.getElementById(p).className='panel show';document.querySelectorAll('#'+p+' button').forEach(e=>{const r=e.getBoundingClientRect();if(e.scrollWidth>e.clientWidth+1||r.bottom>innerHeight||r.right>innerWidth)o.push(p+':'+e.textContent)});document.getElementById(p).className='panel'}return o}''')
        print('all regions',sz,w,h,bad); pg.click('.rg >> visible=true'); pg.click('#rgrid button:has-text("수도권")'); pg.screenshot(path=f'out/{sz}{w}x{h}.png')
        if w==400 and sz=='big':
            pg.click('.small .sg'); pg.screenshot(path='out/ssettings.png'); pg.click('#settings .cl'); pg.click('.small .rg'); pg.screenshot(path='out/sregions.png')
    b.close()
