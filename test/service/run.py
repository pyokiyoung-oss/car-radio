"""재생 서비스 시험: 안드로이드를 흉내 낸 최소 모형 위에서 PlayerService.java를 그대로 돌린다. (JDK 필요)"""
import os,subprocess,shutil,sys
R=os.path.abspath(os.path.join(os.path.dirname(__file__),'../..'));W=R+'/out/service';shutil.rmtree(W,True)
F={
'android.os.Handler':'''public class Handler{public static long now;static class T{long at;Runnable r;}static java.util.List<T> q=new java.util.concurrent.CopyOnWriteArrayList<T>();
 public Handler(Looper l){} public boolean post(Runnable r){return postDelayed(r,0);} public synchronized boolean postDelayed(Runnable r,long d){T t=new T();t.at=now+d;t.r=r;q.add(t);return true;}
 public void removeCallbacks(Runnable r){for(T t:q)if(t.r==r)q.remove(t);}
 public static void run(long ms){long end=now+ms;while(true){T b=null;for(T t:q)if(t.at<=end&&(b==null||t.at<b.at))b=t;if(b==null)break;q.remove(b);now=Math.max(now,b.at);b.r.run();}now=end;}}''',
'android.os.Looper':'public class Looper{public static Looper getMainLooper(){return null;}}',
'android.os.SystemClock':'public class SystemClock{public static long elapsedRealtime(){return 1000000+Handler.now;}}',
'android.os.IBinder':'public interface IBinder{}',
'android.os.Build':'public class Build{public static class VERSION{public static int SDK_INT=23;}}',
'android.os.PowerManager':'public class PowerManager{public static final int PARTIAL_WAKE_LOCK=1;public static boolean held;public class WakeLock{public void setReferenceCounted(boolean b){} public boolean isHeld(){return held;} public void acquire(){held=true;} public void release(){held=false;}} public WakeLock newWakeLock(int a,String t){return new WakeLock();}}',
'android.net.wifi.WifiManager':'public class WifiManager{public static final int WIFI_MODE_FULL_HIGH_PERF=3;public class WifiLock{public void setReferenceCounted(boolean b){} public void acquire(){} public void release(){}} public WifiLock createWifiLock(int a,String t){return new WifiLock();}}',
'android.net.Uri':'public class Uri{String s;public static Uri parse(String s){Uri u=new Uri();u.s=s;return u;} public String toString(){return s;}}',
'android.util.Log':'public class Log{public static int i(String a,String b){return 0;} public static int w(String a,String b,Throwable t){return 0;}}',
'android.view.Surface':'public class Surface{public boolean isValid(){return true;}}',
'android.content.SharedPreferences':'''public class SharedPreferences{public java.util.Map<String,String> m=new java.util.HashMap<String,String>();public String getString(String k,String d){return m.containsKey(k)?m.get(k):d;}
 public Editor edit(){return new Editor();} public class Editor{public Editor putString(String k,String v){m.put(k,v);return this;} public void apply(){}}}''',
'android.content.Intent':'public class Intent{String a;java.util.Map<String,Object> x=new java.util.HashMap<String,Object>();public Intent(){} public Intent(Context c,Class<?> k){} public Intent setAction(String s){a=s;return this;} public String getAction(){return a;} public Intent putExtra(String k,Object v){x.put(k,v);return this;} public String getStringExtra(String k){return (String)x.get(k);} public int getIntExtra(String k,int d){return x.containsKey(k)?(Integer)x.get(k):d;}}',
'android.content.IntentFilter':'public class IntentFilter{public IntentFilter(String s){}}',
'android.content.BroadcastReceiver':'public abstract class BroadcastReceiver{public abstract void onReceive(Context c,Intent i);}',
'android.content.Context':'''public class Context{public static final String AUDIO_SERVICE="audio",POWER_SERVICE="power",WIFI_SERVICE="wifi",NOTIFICATION_SERVICE="n";public static android.media.AudioManager am=new android.media.AudioManager();public static SharedPreferences p=new SharedPreferences();
 public Object getSystemService(String s){return s.equals("audio")?am:s.equals("power")?new android.os.PowerManager():s.equals("wifi")?new android.net.wifi.WifiManager():null;} public Context getApplicationContext(){return this;} public Intent registerReceiver(BroadcastReceiver r,IntentFilter f){return null;} public void unregisterReceiver(BroadcastReceiver r){}}''',
'android.app.Service':'public abstract class Service extends android.content.Context{public static final int START_NOT_STICKY=2;public static boolean fg;public void onCreate(){} public void onDestroy(){} public abstract android.os.IBinder onBind(android.content.Intent i);public int onStartCommand(android.content.Intent i,int a,int b){return 0;} public void startForeground(int i,Notification n){fg=true;} public void stopForeground(boolean b){fg=false;}}',
'android.app.NotificationManager':'public class NotificationManager{}',
'android.app.PendingIntent':'public class PendingIntent{public static final int FLAG_UPDATE_CURRENT=1,FLAG_IMMUTABLE=2;public static PendingIntent getService(Object c,int i,Object n,int f){return null;} public static PendingIntent getActivity(Object c,int i,Object n,int f){return null;}}',
'android.app.Notification':'''public class Notification{public static final int VISIBILITY_PUBLIC=1;public static class MediaStyle{public MediaStyle setMediaSession(Object o){return this;} public MediaStyle setShowActionsInCompactView(int... i){return this;}}
 public static class Builder{public Builder(Object c){} public Builder setSmallIcon(int i){return this;} public Builder setContentTitle(String s){return this;} public Builder setContentText(String s){return this;} public Builder setOngoing(boolean b){return this;} public Builder setShowWhen(boolean b){return this;} public Builder setVisibility(int i){return this;} public Builder setContentIntent(PendingIntent p){return this;} public Builder addAction(int i,String s,PendingIntent p){return this;} public Builder setStyle(MediaStyle m){return this;} public Notification build(){return new Notification();}}}''',
'android.R':'public class R{public static class drawable{public static int ic_media_previous,ic_media_pause,ic_media_next;}}',
'android.media.AudioAttributes':'public class AudioAttributes{public static final int USAGE_MEDIA=1,CONTENT_TYPE_MUSIC=2;public static class Builder{public Builder setUsage(int i){return this;} public Builder setContentType(int i){return this;} public AudioAttributes build(){return null;}}}',
'android.media.AudioManager':'''public class AudioManager{public static final String ACTION_AUDIO_BECOMING_NOISY="x";public static final int STREAM_MUSIC=3,MODE_NORMAL=0,AUDIOFOCUS_GAIN=1,AUDIOFOCUS_REQUEST_GRANTED=1,AUDIOFOCUS_LOSS=-1,AUDIOFOCUS_LOSS_TRANSIENT=-2,AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK=-3;
 public interface OnAudioFocusChangeListener{void onAudioFocusChange(int f);} public int mode,requests;public boolean music;public OnAudioFocusChangeListener l;public int getMode(){return mode;} public boolean isMusicActive(){return music;}
 public int requestAudioFocus(OnAudioFocusChangeListener x,int a,int b){l=x;requests++;return 1;} public int abandonAudioFocus(OnAudioFocusChangeListener x){l=null;return 1;}}''',
'android.media.MediaPlayer':'''public class MediaPlayer{public static final int MEDIA_INFO_BUFFERING_START=701,MEDIA_INFO_BUFFERING_END=702;public static MediaPlayer cur;public static int made;public float vol=1;public boolean on;OnPreparedListener p;OnErrorListener e;
 public MediaPlayer(){cur=this;made++;} public interface OnVideoSizeChangedListener{void onVideoSizeChanged(MediaPlayer p,int a,int b);} public interface OnPreparedListener{void onPrepared(MediaPlayer p);} public interface OnErrorListener{boolean onError(MediaPlayer p,int a,int b);} public interface OnCompletionListener{void onCompletion(MediaPlayer p);} public interface OnInfoListener{boolean onInfo(MediaPlayer p,int a,int b);}
 public void setAudioStreamType(int i){} public void setWakeMode(Object c,int i){} public void setDataSource(Object c,Object u,Object m){} public void setSurface(android.view.Surface s){} public void setOnVideoSizeChangedListener(OnVideoSizeChangedListener l){} public void setOnPreparedListener(OnPreparedListener l){p=l;} public void setOnErrorListener(OnErrorListener l){e=l;} public void setOnCompletionListener(OnCompletionListener l){} public void setOnInfoListener(OnInfoListener l){}
 public void prepareAsync(){} public void ready(){p.onPrepared(this);} public void fail(){e.onError(this,1,1);} public void start(){on=true;} public void reset(){on=false;} public void release(){if(cur==this)cur=null;} public void setVolume(float a,float b){vol=a;}}''',
'android.media.MediaMetadata':'public class MediaMetadata{public static final String METADATA_KEY_TITLE="t",METADATA_KEY_ARTIST="a";public static class Builder{public Builder putString(String a,String b){return this;} public MediaMetadata build(){return null;}}}',
'android.media.session.MediaSession':'public class MediaSession{public static final int FLAG_HANDLES_MEDIA_BUTTONS=1,FLAG_HANDLES_TRANSPORT_CONTROLS=2;public static class Callback{public void onPlay(){} public void onPause(){} public void onStop(){} public void onSkipToNext(){} public void onSkipToPrevious(){}} public MediaSession(Object c,String s){} public void setFlags(int i){} public void setCallback(Callback c,Object h){} public void setActive(boolean b){} public void setPlaybackState(PlaybackState p){} public void setMetadata(android.media.MediaMetadata m){} public Object getSessionToken(){return null;} public void release(){}}',
'android.media.session.PlaybackState':'public class PlaybackState{public static final int STATE_PLAYING=3,STATE_STOPPED=1,STATE_PAUSED=2,STATE_BUFFERING=6;public static final long PLAYBACK_POSITION_UNKNOWN=-1,ACTION_PLAY=1,ACTION_PAUSE=2,ACTION_PLAY_PAUSE=4,ACTION_STOP=8,ACTION_SKIP_TO_NEXT=16,ACTION_SKIP_TO_PREVIOUS=32;public static class Builder{public Builder setState(int a,long b,float c){return this;} public Builder setActions(long a){return this;} public PlaybackState build(){return null;}}}',
'com.carradio.R':'public class R{public static class drawable{public static int note;}}',
'com.carradio.MainActivity':'public class MainActivity{}',
'com.carradio.Station':'''import java.util.*;import android.content.*;public class Station{static class OffAir extends Exception{} static final String UA="";String id,org="",name="",video="v";Station(String i){id=i;}
 static boolean off;static String json(Object c){return "";} static List<Station> parse(String s){return Arrays.asList(new Station("a"),new Station("b"));} static SharedPreferences prefs(Object c){return Context.p;} static List<Station> ordered(List<Station> a,String s){return a;} static Station step(List<Station> l,String i,int d){return l.get(i.equals("a")?1:0);}
 String resolve(){return "http://x/"+id;} String resolveVideo() throws Exception{if(off)throw new OffAir();return "http://v/"+id;}}''',
'com.carradio.ServiceTest':r'''import android.content.*;import android.media.*;import android.os.*;
public class ServiceTest{static PlayerService s;static AudioManager am=Context.am;
 static void cmd(String a,Object... x){Intent i=new Intent().setAction(a);for(int k=0;k<x.length;k+=2)i.putExtra((String)x[k],x[k+1]);s.onStartCommand(i,0,0);}
 static void t(long ms)throws Exception{for(int k=0;k<4;k++){Thread.sleep(15);Handler.run(k==3?ms:0);}Thread.sleep(15);Handler.run(0);}
 static void ready()throws Exception{t(0);MediaPlayer.cur.ready();}
 static void ok(boolean b,String m){System.out.println((b?"통과  ":"실패  ")+m);if(!b)System.exit(1);}
 static boolean on(){return MediaPlayer.cur!=null&&MediaPlayer.cur.on;}
 static void fresh()throws Exception{cmd("stop");am.music=false;am.mode=0;cmd("play","id","a");ready();}
 public static void main(String[] z)throws Exception{s=new PlayerService();s.onCreate();
  fresh();ok(on()&&PowerManager.held,"재생하면 소리가 나고 절전 잠금을 잡는다");
  am.l.onAudioFocusChange(-3);ok(Math.abs(MediaPlayer.cur.vol-.2f)<.01,"안내 음성에는 20%로 줄인다");
  int r=am.requests;cmd("play","id","b");ready();ok(Math.abs(MediaPlayer.cur.vol-.2f)<.01&&am.requests==r,"안내 중 채널을 바꿔도 20%를 유지하고 소리 권한을 다시 뺏지 않는다");
  am.l.onAudioFocusChange(1);ok(MediaPlayer.cur.vol==1,"안내가 끝나면 원래 음량");
  am.l.onAudioFocusChange(-2);am.mode=2;t(600);ok(MediaPlayer.cur.vol==0,"통화 중에는 무음");am.mode=0;am.l.onAudioFocusChange(1);
  am.l.onAudioFocusChange(-1);ok(!on()&&PlayerService.status.equals("paused"),"소리를 완전히 뺏기면 잠시 멈춘다");
  am.music=true;t(6000);ok(!on(),"안내가 나오는 동안 기다린다");am.music=false;t(1000);ok(MediaPlayer.cur==null,"말 사이 잠깐의 틈에는 끼어들지 않는다");t(1500);ready();ok(on()&&PlayerService.current.equals("b"),"짧은 안내가 끝나면 같은 채널로 돌아온다");
  am.l.onAudioFocusChange(-1);am.music=true;t(21000);ok(PlayerService.status.equals("stopped")&&!PowerManager.held,"길게 이어지면 완전히 멈춘다");am.music=false;t(30000);ok(MediaPlayer.cur==null,"그 뒤 스스로 다시 켜지 않는다");
  fresh();am.l.onAudioFocusChange(-1);t(21000);ok(PlayerService.status.equals("stopped"),"아무 소리도 없으면 끼어들지 않고 멈춘다");
  fresh();PlayerService.handoff=true;am.l.onAudioFocusChange(-1);ok(PlayerService.status.equals("stopped"),"유튜브로 넘어간 때는 바로 멈춘다");
  fresh();am.l.onAudioFocusChange(-1);am.music=true;t(3000);cmd("toggle");am.music=false;t(30000);ok(PlayerService.status.equals("stopped")&&MediaPlayer.cur==null,"기다리는 중 정지를 누르면 돌아오지 않는다");
  fresh();am.l.onAudioFocusChange(-1);cmd("play","id","b");ready();am.music=true;t(30000);ok(on(),"기다리는 중 채널을 누르면 바로 재생한다");am.music=false;
  fresh();cmd("sleep","min",15);am.l.onAudioFocusChange(-1);am.music=true;t(3000);am.music=false;t(2500);ready();ok(on()&&PlayerService.sleepLeft()>800,"안내 뒤에도 취침 예약이 남는다");t(900000);ok(PlayerService.status.equals("stopped")&&PlayerService.slept&&!PowerManager.held,"예약 시간에 꺼지고 잠금을 놓는다");
  fresh();MediaPlayer.cur.fail();ok(PowerManager.held&&PlayerService.status.equals("retrying"),"끊겨도 잠금을 유지하고 재연결한다");t(2500);ready();ok(on(),"재연결 뒤 재생");
  Station.off=true;cmd("video");ready();ok(PlayerService.notice.length()>0&&!PlayerService.video&&on(),"영상이 없으면 안내하고 소리로 잇는다");t(13000);ok(PlayerService.notice.isEmpty()&&on(),"안내 문구는 12초 뒤 사라진다");
  System.out.println("모두 통과");System.exit(0);}}''',
}
for k,v in F.items():
    d,c=k.rsplit('.',1);p=W+'/src/'+d.replace('.','/');os.makedirs(p,exist_ok=True);open(p+'/'+c+'.java','w').write('package '+d+';\n'+v)
shutil.copy(R+'/src/com/carradio/PlayerService.java',W+'/src/com/carradio/')
fs=[os.path.join(a,f) for a,_,b in os.walk(W+'/src') for f in b]
subprocess.check_call(['javac','-nowarn','-encoding','UTF-8','-d',W+'/cls']+fs)
sys.exit(subprocess.call(['java','-Dfile.encoding=UTF-8','-Dstdout.encoding=UTF-8','-cp',W+'/cls','com.carradio.ServiceTest']))
