package cn.coke.micamtv;
import android.app.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.text.InputType;
import android.graphics.drawable.GradientDrawable;
import android.content.SharedPreferences;
import android.net.Uri;
import java.util.*;
import java.io.*;
import org.json.*;
import org.videolan.libvlc.*;
import org.videolan.libvlc.interfaces.IVLCVout;

public class Main extends Activity {
    SharedPreferences prefs;
    LibVLC engine;
    MediaPlayer player;
    Handler h = new Handler(Looper.getMainLooper());
    boolean watching, muted=true, active;
    int retries;
    TextView status;
    SurfaceView surface;
    FrameLayout screen;
    int dp(int v){return Math.round(v*getResources().getDisplayMetrics().density);}
    TextView label(String s,int size,int color){
        TextView t=new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color); return t;
    }
    void style(View v,boolean focus){
        GradientDrawable bg=new GradientDrawable(); bg.setCornerRadius(dp(10));
        bg.setColor(focus?0xff65e6ca:0xff213746); v.setBackground(bg);
        ((TextView)v).setTextColor(focus?0xff08212c:0xffe9f4ff);
        v.setPadding(dp(18),0,dp(18),0);
    }
    EditText field(LinearLayout box,String hint,String key,int input){
        EditText e=new EditText(this); e.setSingleLine(); e.setHint(hint); e.setHintTextColor(0xff7896ab);
        e.setInputType(input); e.setText(prefs.getString(key,"")); e.setTextSize(18);
        style(e,false); e.setOnFocusChangeListener((v,f)->style(v,f));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(50)); lp.topMargin=dp(12); box.addView(e,lp); return e;
    }
    volatile java.lang.Process backend;
    BufferedReader reader;
    PrintWriter writer;
    String stream;
    boolean busy;
    LinearLayout box;
    interface Callback {void done(int code,String data)throws Exception;}
    void request(String op,String data,Callback cb){
        if(busy)return;
        busy=true;
        page("正在连接…","请稍候");
        new Thread(()->{
            try{
                if(backend==null){
                    File exe=new File(getApplicationInfo().nativeLibraryDir,"libmicam.so");
                    backend=new ProcessBuilder(exe.getAbsolutePath()).directory(getFilesDir()).redirectErrorStream(true).start();
                    if(isDestroyed()){stopBackend();return;}
                    reader=new BufferedReader(new InputStreamReader(backend.getInputStream(),"UTF-8"));
                    writer=new PrintWriter(new OutputStreamWriter(backend.getOutputStream(),"UTF-8"),true);
                }
                writer.println(new JSONObject().put("Op",op).put("Data",data).toString());
                String line;
                while((line=reader.readLine())!=null&&!line.startsWith("TVRESULT")){}
                if(line==null)throw new IOException();
                JSONObject reply=new JSONObject(line.substring(8));
                h.post(()->{
                    busy=false;
                    if(isDestroyed()||isFinishing())return;
                    try{cb.done(reply.getInt("code"),reply.getString("data"));}
                    catch(Exception e){failure("无法读取米家返回的数据");}
                });
            }catch(Exception e){
                h.post(()->{busy=false;stopBackend();if(!isDestroyed())failure("取流程序启动失败或已退出，请确认电视支持 ARMv7");});
            }
        }).start();
    }
    void stopBackend(){
        if(backend!=null){backend.destroy();backend=null;}
    }
    void page(String title,String desc){
        watching=false;
        getWindow().clearFlags(128);
        ScrollView root=new ScrollView(this);root.setFillViewport(true);root.setBackgroundColor(0xff0b1b27);
        FrameLayout center=new FrameLayout(this);root.addView(center);
        box=new LinearLayout(this);box.setOrientation(1);box.setPadding(0,dp(20),0,dp(20));
        center.addView(box,new FrameLayout.LayoutParams(Math.min(dp(500),getResources().getDisplayMetrics().widthPixels*8/10),-2,17));
        box.addView(label("●   小窗监控     /     MI CAM TV",15,0xff65e6ca));
        box.addView(label(title,28,-1));box.addView(label(desc,15,0xffadc5d6));
        setContentView(root);
    }
    Button button(String title,Runnable action){
        Button b=new Button(this);b.setText(title);b.setTextSize(17);b.setAllCaps(false);style(b,false);
        b.setOnFocusChangeListener((v,f)->style(v,f));b.setOnClickListener(v->action.run());
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(48));lp.topMargin=dp(12);box.addView(b,lp);return b;
    }
    void failure(String msg){
        page("暂时无法连接",msg);
        button("重新连接",this::accounts).requestFocus();
        button("清除本机登录并重试",this::logout);
    }
    void logout(){
        stopBackend();
        File f=new File(getFilesDir(),"session.yaml");
        if(f.exists()&&!f.delete()){failure("无法删除登录信息，请清除应用数据");return;}
        prefs.edit().clear().apply();stream=null;login("");
    }
    void accounts(){
        request("accounts","",(code,data)->{
            JSONArray users=new JSONArray(data);
            if(users.length()==0){login("");return;}
            request("list",users.getString(0),(status,body)->{
                if(status!=200){failure(status==404?"中国大陆区未找到摄像头，请核对账号及设备绑定":"无法读取摄像头，请检查网络或重新登录");return;}
                JSONArray list=new JSONObject(body).getJSONArray("sources");
                page("选择摄像头","电视和摄像头需在同一局域网");
                for(int i=0;i<list.length();i++){
                    JSONObject cam=list.getJSONObject(i);
                    String src=cam.getString("url"),id=Uri.parse(src).getQueryParameter("did");
                    if(list.length()==1||prefs.getString("did","").equals(id)){select(src);return;}
                    button(cam.optString("name","摄像头"),()->select(src));
                }
                button("退出登录",this::logout);
            });
        });
    }
    void select(String src){
        request("play",src,(code,data)->{
            if(code!=200||!data.startsWith("rtsp://127.0.0.1:")){failure("无法初始化该摄像头");return;}
            stream=data;prefs.edit().putString("did",Uri.parse(src).getQueryParameter("did")).apply();
            retries=0;watching=true;play();
        });
    }
    String enc(EditText e){return Uri.encode(e.getText().toString());}
    void login(String error){
        page("登录小米账号",error.isEmpty()?"中国大陆区  ·  第三方客户端，仅在电视内保存登录令牌":error);
        EditText user=field(box,"小米 ID、手机号或邮箱","user",33);
        EditText pass=field(box,"小米账号密码","password",129);
        button("登录并查找摄像头",()->{
            if(user.length()==0||pass.length()==0){Toast.makeText(this,"请填写账号和密码",0).show();return;}
            String form="username="+enc(user)+"&password="+enc(pass);
            pass.setText("");auth(form);
        }); user.requestFocus();
    }
    void auth(String form){
        request("login",form,(code,data)->{
            if(code==200){accounts();return;}
            if(code!=401){login("登录未成功，请检查网络、账号密码及小米安全验证");return;}
            JSONObject challenge=new JSONObject(data);
            boolean image=challenge.has("captcha");
            page("安全验证",image?"请输入图片中的字符":"验证码已发送至 "+challenge.optString("verify_phone",challenge.optString("verify_email","绑定账号")));
            if(image){
                byte[] bytes=android.util.Base64.decode(challenge.getString("captcha"),0);
                ImageView view=new ImageView(this);
                view.setImageBitmap(android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.length));
                box.addView(view,-1,dp(68));
            }
            EditText value=field(box,"验证码","verify",image?1:2);
            button("确认",()->{if(value.length()>0)auth((image?"captcha=":"verify=")+enc(value));});
            button("重新登录",this::logout);value.requestFocus();
        });
    }
    public void onCreate(Bundle b){
        super.onCreate(b);prefs=getSharedPreferences("camera",0);
        engine=new LibVLC(this,new ArrayList<>(Arrays.asList("--no-video-title-show","--rtsp-tcp","--network-caching=650")));
        accounts();
    }
    void settings(){
        releaseStream();page("摄像头设置","确认键切换声音    右键重新连接");
        button("继续观看",()->{watching=true;retries=0;play();}).requestFocus();
        button("重新查找摄像头",()->{prefs.edit().remove("did").apply();accounts();});
        button("退出登录并清除令牌",this::logout);
        button("关闭应用",this::finish);
    }
    void releaseStream(){
        h.removeCallbacksAndMessages(null);
        MediaPlayer old=player; player=null;
        if(old!=null){old.setEventListener(null); old.getVLCVout().detachViews();
            new Thread(()->{old.stop();old.release();}).start();}
    }
    void play(){
        if(!active||!watching)return;
        releaseStream(); getWindow().addFlags(128);
        screen=new FrameLayout(this); screen.setBackgroundColor(0xff000000);
        surface=new SurfaceView(this); screen.addView(surface,new FrameLayout.LayoutParams(-1,-1,17));
        status=label("正在连接摄像头…     返回键修改设置",18,-1);
        status.setBackgroundColor(0xc0102332); status.setPadding(dp(18),dp(10),dp(18),dp(10));
        screen.addView(status,new FrameLayout.LayoutParams(-2,-2,17)); setContentView(screen);
        MediaPlayer m=player=new MediaPlayer(engine);
        IVLCVout out=m.getVLCVout(); out.setVideoView(surface);
        out.setWindowSize(getResources().getDisplayMetrics().widthPixels,getResources().getDisplayMetrics().heightPixels);
        out.attachViews((o,w,height,vw,vh,sn,sd)->{
            if(m!=player||vw<=0||vh<=0)return;
            double aspect=(double)vw/vh*(sn>0&&sd>0?(double)sn/sd:1);
            int x=screen.getWidth(),y=screen.getHeight(); if(x==0||y==0)return;
            surface.setLayoutParams(new FrameLayout.LayoutParams(Math.min(x,(int)(y*aspect)),Math.min(y,(int)(x/aspect)),17));
        });
        m.setEventListener(e->{
            if(m!=player)return;
            if(e.type==MediaPlayer.Event.Playing)m.setVolume(muted?0:100);
            if(e.type==MediaPlayer.Event.Vout&&e.getVoutCount()>0){
                h.removeCallbacksAndMessages(null); retries=0; hint();
            }
            if(e.type==MediaPlayer.Event.EncounteredError||e.type==MediaPlayer.Event.EndReached)retry();
        });
        String url=stream;
        Media media=new Media(engine,Uri.parse(url)); media.setHWDecoderEnabled(true,false);
        media.addOption(":rtsp-tcp"); m.setMedia(media); media.release(); m.play();
        h.postDelayed(this::retry,25000);
    }
    void hint(){
        status.setVisibility(0); status.setText((muted?"已静音":"声音开启")+"    确认键切换声音    右键重连    返回键设置");
        h.postDelayed(()->status.setVisibility(8),3500);
    }
    void retry(){
        releaseStream(); status.setVisibility(0);
        int delay=Math.min(15,3*(++retries));
        if(retries>=4){failure("未收到视频，请确认摄像头在线、与电视同网，且型号受支持");return;}
        status.setText("连接中断，"+delay+" 秒后重试    请检查网络及摄像头    返回键设置");
        h.postDelayed(this::play,delay*1000);
    }
    public boolean onKeyDown(int k,KeyEvent e){
        if(watching&&k==22){play();return true;}
        if(watching&&(k==23||k==66)){
            if(player!=null&&player.isPlaying()){muted=!muted;player.setVolume(muted?0:100);hint();}
            return true;
        }
        return super.onKeyDown(k,e);
    }
    public void onBackPressed(){if(watching)settings();else finish();}
    protected void onStart(){super.onStart();active=true;if(watching)play();}
    protected void onStop(){active=false;if(watching)releaseStream();super.onStop();}
    protected void onDestroy(){stopBackend();engine.release();super.onDestroy();}
}
