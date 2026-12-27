"""편성표 시험: 앱의 Guide·OnAir 코드로 모든 채널의 편성표를 실제로 받아 본다. (JDK와 인터넷 필요)"""
import glob,os,shutil,subprocess,sys
H=os.path.dirname(os.path.abspath(__file__));R=os.path.abspath(H+'/../..');W=R+'/out/onair';shutil.rmtree(W,True);os.makedirs(W+'/cache')
fs=glob.glob(H+'/src/**/*.java',recursive=True)+[R+'/src/com/carradio/'+n+'.java' for n in ('Guide','OnAir','Station','Catalog')]
subprocess.check_call(['javac','-nowarn','-encoding','UTF-8','-d',W+'/cls']+fs)
sys.exit(subprocess.call(['java','-Dassets='+R+'/assets','-Dfile.encoding=UTF-8','-Dstdout.encoding=UTF-8','-cp',W+'/cls','com.carradio.Main',W+'/cache'],timeout=100))
