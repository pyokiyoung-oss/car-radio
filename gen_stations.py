import json,re
base=[json.loads(l.rstrip(',\n')) for l in open('stations_seoul.txt') if l.startswith('{')]
for s in base: s['r']='수도권'
for s in base:
    if s['id'] in('kbscool','cbsmusic','ytn','ebs'): s['all']=1
V={'kbs1':'kbs:21','kbshappy':'kbs:22','kbsclassic':'kbs:24','kbscool':'kbs:25','sbspower':'sbs:visualpower/visualpower4','sbslove':'sbs:visuallove/visuallove4'}
Y={'kbs1':'@KBS_1Radio/live','kbshappy':'@KBS_HappyFM/streams','kbscool':'@KBS_CoolFM/streams','mbcfm4u':'@radiombc/streams','mbcsfm':'@radiombc/streams','sbspower':'@SBS_Radio/streams','sbslove':'@SBS_Radio/streams','cbsfm':'user/cbsnewsshow/streams','tbs':'@seoultbs/streams','tbn':'@tbntong/streams','ytn':'@ytnradio/live','ebs':'@ebsradio/streams'}
for s in base:
    if s['id'] in V: s['v']=V[s['id']]
    if s['id']=='ebs': s['v']='url:'+s['src']
    if s['id'] in Y: s['y']='https://www.youtube.com/'+Y[s['id']]
out=base[:]
B='https://m-aac.cbs.co.kr/%s/_definst_/%s.stream/playlist.m3u8'
T='https://www.tbn.it.kr/%s/myStream/playlist.m3u8'
M=lambda h:h
mbc={
'부산':('bsmbc:AM','bsmbc:FM'),
'울산':('https://5ddfd163bd00d.streamlock.net/STDFM/STDFM/playlist.m3u8','https://5ddfd163bd00d.streamlock.net/FM4U/FM4U/playlist.m3u8'),
'경남':('https://wowza.mbcgn.kr/MBCFM/TV2.stream/playlist.m3u8','https://wowza.mbcgn.kr/MBCFM4U/TV3.stream/playlist.m3u8'),
'대구':('https://5ee1ec6f32118.streamlock.net/amradio/am/playlist.m3u8','https://5ee1ec6f32118.streamlock.net/fmradio/fm/playlist.m3u8'),
'안동':('https://live.andongmbc.co.kr/live/amlive/playlist.m3u8','https://live.andongmbc.co.kr/live/fmlive/playlist.m3u8'),
'포항':('http://stream.yubinet.com:1935/live/_definst_/Radio_Am/playlist.m3u8','http://stream.yubinet.com:1935/live/_definst_/Radio_Fm/playlist.m3u8'),
'광주':('https://media.kjmbc.co.kr/hls/amlive/GWANGJU-MBC-AM/playlist.m3u8','https://media.kjmbc.co.kr/hls/fmlive/GWANGJU-MBC-FM/playlist.m3u8'),
'목포':('https://vod.mpmbc.co.kr/live/encoder-am/playlist.m3u8','https://vod.mpmbc.co.kr/live/encoder-fm/playlist.m3u8'),
'여수':('https://5c3639aa99149.streamlock.net/%ED%91%9C%EC%A4%80FM/%ED%91%9C%EC%A4%80FM/playlist.m3u8','https://5c3639aa99149.streamlock.net/FM4U/FM4U/playlist.m3u8'),
'전주':('https://live.jmbc.co.kr/live/am_live.m3u8','https://live.jmbc.co.kr/live/fm_live.m3u8'),
'대전':('https://ns1.tjmbc.co.kr/live_am/live_am.stream/playlist.m3u8','https://ns1.tjmbc.co.kr/live_fm/live_fm.stream/playlist.m3u8'),
'충북':('https://mbccbp.coreit.co.kr/radio_stfm/myStream.sdp/playlist.m3u8','https://mbccbp.coreit.co.kr/radio_fm/myStream.sdp/playlist.m3u8'),
'춘천':('https://stream.chmbc.co.kr/radio1/fm1_aac/playlist.m3u8','https://stream.chmbc.co.kr/live_radio2/fm1/playlist.m3u8'),
'원주':('http://live.wjmbc.co.kr:1935/fm2/fm2/playlist.m3u8','http://live.wjmbc.co.kr:1935/fm989/fm989/playlist.m3u8'),
'강릉':('http://123.254.72.24:1935/amlive/livestream/playlist.m3u8','http://123.254.72.24:1935/fmlive/livestream/playlist.m3u8'),
'제주':('https://onairfm.jejumbc.com/hls/onairfmjejumbc/index.m3u8','https://onairsfm.jejumbc.com/hls/onairsfmjejumbc/1_2/index.m3u8')}
P={'KNN':('KNN','파워FM','https://stream1.knn.co.kr/hls/lb9ezl87d37uu0vy65bb_pfm/index.m3u8'),
'KNL':('KNN','러브FM','https://stream1.knn.co.kr/hls/b3y26uu6471k8tes9w7h_lfm/index.m3u8'),
'UBC':('UBC','그린FM','https://stream.ubc.co.kr/hls/ubcfmstream/index.m3u8'),
'TBC':('TBC','드림FM','http://203.251.91.122:1935/on-air-Backup/fm/playlist.m3u8'),
'KBC':('KBC','마이FM','https://vod.ikbc.co.kr/KBCFM/kbcra_aac/playlist.m3u8'),
'JTV':('JTV','매직FM','http://61.85.197.53:1935/jtv_radio/myStream/playlist.m3u8'),
'TJB':('TJB','파워FM','https://vod.tjb.co.kr/radiolive/_definst_/radio_64k/playlist.m3u8'),
'CJB':('CJB','조이FM','https://wowza1.cjb.co.kr/live/cjbradio/playlist.m3u8'),
'G1':('G1','프레쉬FM','http://61.82.49.4:1935/fm/_definst_/myStream/playlist.m3u8'),
'JIBS':('JIBS','뉴파워FM','http://123.140.197.22/stream/2/play.m3u8')}
# 지역: (kbs코드, 1라디오, 해피, 클래식, mbc키, 표준, FM4U, [(민방,주파수)], [(cbs이름,주소,주파수)], [(tbn,주소,주파수)])
R=[
('부산','bs',10,103.7,97.1,92.7,'부산',95.9,88.9,[('KNN',99.9),('KNL',105.7)],[('표준FM','busan939',102.9),('음악FM','busan981',102.1)],[('부산교통','busan',94.9)]),
('울산','us',11,90.7,0,0,'울산',97.5,98.7,[('UBC',92.3)],[('표준FM','ulsan',100.3)],[('울산교통','ulsan',104.1)]),
('창원','cw',20,91.7,106.1,93.9,'경남',98.9,100.5,[('KNN',102.5),('KNL',90.9)],[('표준FM','gyeongnam',106.9)],[('경남교통','gyeongnam',95.5)]),
('진주','jj',21,90.3,0,0,'경남',91.1,97.7,[('KNN',105.5),('KNL',98.7)],[('표준FM','gyeongnam',94.1)],[('경남교통','gyeongnam',100.1)]),
('대구','dg',30,101.3,102.3,89.7,'대구',96.5,95.3,[('TBC',99.3)],[('표준FM','daegu',103.1),('음악FM','daegu939',97.1)],[('대구교통','daegu',103.9)]),
('안동','ad',31,90.5,0,0,'안동',100.1,91.3,[('TBC',106.5)],[('표준FM','daegu',92.3)],[]),
('포항','ph',32,95.9,0,0,'포항',100.7,97.9,[('TBC',99.7)],[('표준FM','pohang',91.5)],[('경북교통','kyungbuk',103.5)]),
('광주','gj',40,90.5,95.5,92.3,'광주',93.9,91.5,[('KBC',101.1)],[('표준FM','gwangju',103.1),('음악FM','gwangju939',98.1)],[('광주교통','gwangju',97.3)]),
('목포','mp',41,105.9,0,98.3,'목포',89.1,102.3,[('KBC',101.1)],[],[('광주교통','gwangju',97.3)]),
('여수·순천','ys',43,95.7,0,0,'여수',100.3,98.3,[('KBC',96.7)],[('표준FM','jeonnam',102.1)],[('광주교통','gwangju',103.5)]),
('전주','jn',50,96.9,92.9,100.7,'전주',94.3,99.1,[('JTV',90.1)],[('표준FM','jeonbuk',103.7)],[('전북교통','jeonbuk',102.5)]),
('대전·세종','dj',60,94.7,100.9,98.5,'대전',92.5,97.5,[('TJB',95.7)],[('표준FM','daejeon',91.7)],[('대전교통','daejeon',102.9),('충남교통','chungnam',103.9)]),
('청주','cj',70,89.3,90.9,102.1,'충북',107.1,99.7,[('CJB',101.5)],[('표준FM','cheongju',91.5)],[('충북교통','chungbuk',103.3)]),
('충주','cu',71,92.1,0,100.3,'충북',96.1,88.7,[('CJB',97.9)],[('표준FM','cheongju',99.3)],[('충북교통','chungbuk',93.5)]),
('춘천','cc',80,99.5,98.7,91.1,'춘천',92.3,94.5,[('G1',105.1)],[('표준FM','chuncheon',93.7)],[('강원교통','gangwon',103.7)]),
('원주','wj',82,97.1,0,89.5,'원주',92.7,98.9,[('G1',103.1)],[('표준FM','chuncheon',94.9)],[('강원교통','gangwon',105.9)]),
('강릉','gn',81,98.9,0,89.1,'강릉',96.3,94.3,[('G1',106.1)],[('표준FM','youngdong',91.5)],[('강원교통','gangwon',105.5)]),
('제주','je',90,99.1,91.9,96.3,'제주',97.9,90.1,[('JIBS',101.5)],[('표준FM','jeju',93.3)],[('제주교통','jeju',105.5)]),
]
def add(r,c,i,org,name,f,kind,src): out.append(dict(id=c+'.'+i,org=org,name=name,freq=f,kind=kind,src=src,r=r))
def m(u): return ('bsmbc',u[6:]) if u.startswith('bsmbc:') else ('url',u)
for r,c,k,k1,k2,kc,mk,ms,mf,pv,cb,tb in R:
    add(r,c,'fm4u','MBC','FM4U',mf,*m(mbc[mk][1]))
    for q,f in pv: add(r,c,q.lower(),P[q][0],P[q][1],f,'url',P[q][2])
    add(r,c,'sfm','MBC','표준FM',ms,*m(mbc[mk][0]))
    add(r,c,'kbs1','KBS','1라디오',k1,'kbs','%d_21'%k)
    if k2: add(r,c,'kbs2','KBS','해피FM',k2,'kbs','%d_22'%k)
    if kc: add(r,c,'kbsc','KBS','클래식FM',kc,'kbs','%d_24'%k)
    for n,u,f in cb: add(r,c,'cbs'+('m' if n=='음악FM' else ''),'CBS',n,f,'url',B%(u,u))
    for n,u,f in tb: add(r,c,'tbn'+('2' if u=='chungnam' else ''),'TBN',n,f,'url',T%u)
# 편성표: s=앱이 읽는 자료, g=방송사 편성표 페이지
G0={'kbs1':('kbs:00:21',),'kbshappy':('kbs:00:22',),'kbs3':('kbs:00:23',),'kbsclassic':('kbs:00:24',),'kbscool':('kbs:00:25',),
'mbcsfm':('mbc:STFM','https://schedule.imbc.com/schedule.html?chcode=FM'),'mbcfm4u':('mbc:FM4U','https://schedule.imbc.com/schedule.html?chcode=FM4U'),
'sbspower':('sbs:Power','https://www.sbs.co.kr/schedule/index.html?type=ra&channel=Power'),'sbslove':('sbs:Love','https://www.sbs.co.kr/schedule/index.html?type=ra&channel=Love'),
'cbsfm':('cbs:fm','https://www.cbs.co.kr/schedule?type=fm'),'cbsmusic':('cbs:musicfm','https://www.cbs.co.kr/schedule?type=musicFm'),
'tbn':('tbn:6',),'tbs':('tbs:','http://tbs.seoul.kr/fm/schedule.do'),'ytn':('ytn:','https://radio.ytn.co.kr/schedule/daily.php'),'ebs':('ebs:','https://www.ebs.co.kr/schedule?channelCd=RADIO&onor=RADIO')}
CB={'daegu':'1:1','daegu939':'1:0','busan939':'2:1','busan981':'2:0','gwangju':'3:1','gwangju939':'3:0','jeonbuk':'4:1','cheongju':'5:1','chuncheon':'6:1','daejeon':'7:1','pohang':'8:1','gyeongnam':'9:1','jeju':'10:1','youngdong':'11:1','jeonnam':'12:1','ulsan':'13:1'}
TB={'busan':2,'gwangju':3,'daegu':4,'daejeon':5,'gyeongin':6,'gangwon':7,'jeonbuk':8,'ulsan':9,'gyeongnam':10,'kyungbuk':11,'jeju':12,'chungbuk':13,'chungnam':14}
PV={'knn':('knn:00002','https://www.knn.co.kr'),'knl':('knn:00004','https://www.knn.co.kr'),'ubc':('ubc:','https://www.ubc.co.kr/schedule/radio/'),'tbc':('tbc:','https://www.tbc.co.kr/schedule/?mid=7_181'),
'kbc':('kbc:','https://www.ikbc.co.kr/schedule/fm'),'tjb':('tjb:','https://www.tjb.co.kr/sub0502'),'cjb':('cjb:','https://www.cjb.co.kr/home/sub.php?menukey=390'),'jibs':('jibs:','https://www.jibs.co.kr/timetable/timetableMain?lch_id=2'),
'jtv':('','https://www.jtv.co.kr/page/00027.php?t=radio'),'g1':('','https://www.g1tv.co.kr/schedule/?mid=165_167')}
GM={'bs':('https://busanmbc.co.kr/06_oar/oar05.asp','https://busanmbc.co.kr/06_oar/oar06.asp'),'us':('https://www.usmbc.co.kr/StandardFMProgramming','https://www.usmbc.co.kr/FM4UProgramming'),
'cw':('https://mbcgn.kr/03_rad/rad05.asp','https://mbcgn.kr/03_rad/rad06.asp'),'jj':('https://mbcgn.kr/03_rad/rad05.asp','https://mbcgn.kr/03_rad/rad06.asp'),
'dg':('https://dgmbc.com/FMTimetable','https://dgmbc.com/FM4UTimetable'),'ad':('https://andongmbc.co.kr/main/radio/radioTable.php',)*2,
'ph':('https://www.phmbc.co.kr/www/support/scheduler/scheduler_fm','https://www.phmbc.co.kr/www/support/scheduler/scheduler_fm4u'),
'gj':('https://kjmbc.co.kr/Timetable/FM','https://kjmbc.co.kr/Timetable/FM4U'),'mp':('https://www.mpmbc.co.kr/FirstFM','https://www.mpmbc.co.kr/2ndFM'),
'ys':('https://ysmbc.co.kr/FMTimetable','https://ysmbc.co.kr/FM4UTimetable'),'jn':('https://www.jmbc.co.kr/schedule/sfm','https://www.jmbc.co.kr/schedule/fm4u'),
'dj':('https://tjmbc.co.kr/StandardFM','https://tjmbc.co.kr/FM4U'),'cj':('https://mbccb.co.kr/rb/?r=home&c=78/109/668/798','https://mbccb.co.kr/rb/?r=home&c=78/109/668/797'),
'cu':('https://mbccb.co.kr/rb/?r=home&c=78/109/668/798','https://mbccb.co.kr/rb/?r=home&c=78/109/668/797'),'cc':('https://www.chmbc.co.kr/guide2/channel/radio2','https://www.chmbc.co.kr/guide2/channel/radio'),
'wj':('https://www.wjmbc.co.kr/radio/am.html','https://www.wjmbc.co.kr/radio/fm.html'),'gn':('https://www.mbceg.co.kr/schedule/cp_depart?g=am&a=g','https://www.mbceg.co.kr/schedule/cp_depart?g=fm&a=g'),
'je':('https://jejumbc.com/FMTimetable','https://jejumbc.com/FM4UTimetable')}
for s in out:
    i=s['id']; v=('',)
    if i in G0: v=G0[i]
    else:
        c,k=i.split('.')
        if s['org']=='KBS': v=('kbs:'+s['src'].replace('_',':'),)
        elif s['org']=='CBS': v=('cbsapp:'+CB[s['src'].split('/')[-2].replace('.stream','')],)
        elif s['org']=='TBN': v=('tbn:%d'%TB[s['src'].split('/')[3]],)
        elif k in PV: v=PV[k]
        elif s['org']=='MBC': v=('',GM[c][k=='fm4u'])
    if v[0]: s['s']=v[0]
    g=v[1] if len(v)>1 else 'https://schedule.kbs.co.kr' if s['org']=='KBS' else 'https://www.cbs.co.kr/schedule?type=fm' if s['org']=='CBS' else 'https://www.tbn.or.kr/broadcast/program.tbn?page_code=%s&area_code=%s'%((v[0].split(':')[1],)*2) if s['org']=='TBN' else ''
    if g: s['g']=g
print('편성 자료',sum('s' in s for s in out),'링크만',sum('s' not in s for s in out))
assert len({s['id'] for s in out})==len(out) and all(87.5<s['freq']<108 for s in out)
json.dump(out,open('assets/stations.json','w'),ensure_ascii=False,separators=(',',':'))
print(len(out),len({s['r'] for s in out}))
