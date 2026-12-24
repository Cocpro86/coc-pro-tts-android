package vn.cocpro.voice;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.ArrayAdapter;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import android.speech.tts.Voice;

public class MainActivity extends Activity {
 private static final int PICK_AUDIO=42;
 private final int bg=Color.rgb(9,30,34),surface=Color.rgb(20,48,51),accent=Color.rgb(75,225,164),fg=Color.WHITE,muted=Color.rgb(170,197,194);
 private TextToSpeech tts;
 private MediaPlayer preview;
 private Uri sample;
 private EditText input;
 private Spinner voiceSpinner;
 private TextView state,rateLabel,sampleLabel;
 private SeekBar speed;
 private final List<Voice> voices=new ArrayList<>();
 private boolean ready=false;
 private int px(int dp){return Math.round(dp*getResources().getDisplayMetrics().density);}
 private GradientDrawable box(int color,int radius){GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(px(radius));return g;}
 private TextView text(String value,int sp,int color,boolean bold){
  TextView t=new TextView(this);t.setText(value);t.setTextColor(color);t.setTextSize(sp);
  if(bold)t.setTypeface(null,Typeface.BOLD);t.setPadding(0,px(5),0,px(5));return t;
 }
 private void add(LinearLayout root,View child){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.bottomMargin=px(12);root.addView(child,p);}
 private Button button(String caption,boolean primary){
  Button b=new Button(this);b.setAllCaps(false);b.setText(caption);b.setTextSize(15);
  b.setTextColor(primary?bg:fg);b.setBackground(box(primary?accent:surface,14));
  b.setMinHeight(px(52));return b;
 }
 private void update(String text){state.setText(text);}
 @Override public void onCreate(Bundle saved){
  super.onCreate(saved);
  getWindow().setStatusBarColor(bg);getWindow().setNavigationBarColor(bg);
  ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(bg);
  LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setPadding(px(20),px(20),px(20),px(28));scroll.addView(root);setContentView(scroll);
  add(root,text("CÓC PRO VOICE",27,accent,true));
  add(root,text("Giọng đọc tiếng Việt · Bản Android thử nghiệm",14,muted,false));
  add(root,text("ĐỌC VĂN BẢN",17,fg,true));
  input=new EditText(this);input.setTextColor(fg);input.setHintTextColor(muted);input.setTextSize(16);
  input.setHint("Nhập văn bản tiếng Việt cần đọc...");input.setMinLines(4);input.setMaxLines(10);
  input.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
  input.setPadding(px(14),px(12),px(14),px(12));input.setBackground(box(surface,14));
  input.setText("Xin chào! Đây là Cóc Pro Voice, ứng dụng giọng đọc tiếng Việt.");
  add(root,input);
  add(root,text("Chọn giọng Android",15,fg,true));
  voiceSpinner=new Spinner(this);voiceSpinner.setBackground(box(surface,12));add(root,voiceSpinner);
  rateLabel=text("Tốc độ đọc: 1.0x",14,fg,false);add(root,rateLabel);
  speed=new SeekBar(this);speed.setMax(150);speed.setProgress(50);speed.setProgressTintList(android.content.res.ColorStateList.valueOf(accent));
  add(root,speed);
  speed.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
   public void onProgressChanged(SeekBar v,int val,boolean user){rateLabel.setText(String.format(Locale.US,"Tốc độ đọc: %.2fx", (val+50)/100f));}
   public void onStartTrackingTouch(SeekBar v){}
   public void onStopTrackingTouch(SeekBar v){getPreferences(0).edit().putInt("rate",v.getProgress()).apply();}
  });
  speed.setProgress(getPreferences(0).getInt("rate",50));
  Button play=button("▶ Đọc văn bản",true);add(root,play);play.setOnClickListener(v->speak());
  Button stop=button("■ Dừng đọc",false);add(root,stop);stop.setOnClickListener(v->{if(tts!=null)tts.stop();update("Đã dừng đọc.");});
  Button settings=button("Cài đặt giọng đọc hệ thống",false);add(root,settings);
  settings.setOnClickListener(v->{try{startActivity(new Intent("com.android.settings.TTS_SETTINGS"));}catch(Exception e){startActivity(new Intent(android.provider.Settings.ACTION_SETTINGS));}});
  add(root,text("NGHE THỬ FILE GIỌNG",17,fg,true));
  sampleLabel=text("Chưa chọn MP3/WAV",14,muted,false);add(root,sampleLabel);
  Button pick=button("Chọn MP3 hoặc WAV",false);add(root,pick);
  pick.setOnClickListener(v->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("audio/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,PICK_AUDIO);});
  Button listen=button("▶ Nghe thử file đã chọn",false);add(root,listen);listen.setOnClickListener(v->previewFile());
  Button stopSample=button("Dừng nghe thử",false);add(root,stopSample);stopSample.setOnClickListener(v->{if(preview!=null){preview.release();preview=null;}update("Đã dừng nghe thử.");});
  String savedSample=getPreferences(0).getString("sample_uri","");
  if(!savedSample.isEmpty()){sample=Uri.parse(savedSample);sampleLabel.setText("Đã lưu: "+sample.getLastPathSegment());}
  add(root,text("Lưu ý: File MP3/WAV hiện chỉ dùng để nghe thử. Chưa nhân bản giọng hoặc đăng ký thành giọng hệ thống Android.",13,muted,false));
  add(root,text("CÓC PRO CLOUD",17,fg,true));
  add(root,text("Cổng Cloud dùng chung đã có mã nguồn. Đăng nhập Firebase và phân tích giọng trực tuyến sẽ được bật sau khi cấu hình ứng dụng Voice trong Firebase.",14,muted,false));
  state=text("Đang khởi động bộ đọc Android...",13,accent,false);add(root,state);
  String engine=selectExternalEngine();
  if(engine==null){update("Chưa có bộ đọc TTS bên ngoài. Hãy cài bộ đọc hỗ trợ tiếng Việt.");return;}
  tts=new TextToSpeech(this,result->runOnUiThread(()->{
   ready=result==TextToSpeech.SUCCESS;
   if(!ready){update("Không kết nối được bộ đọc Android. Kiểm tra cài đặt TTS.");return;}
   int language=tts.setLanguage(new Locale("vi","VN"));
   if(language<TextToSpeech.LANG_AVAILABLE){ready=false;update("Bộ đọc chưa có dữ liệu tiếng Việt. Hãy cài giọng tiếng Việt trong cài đặt TTS.");}else update("Đã sẵn sàng. Chọn giọng và nhấn Đọc.");
   populateVoices();
  }),engine);
 }
 private String selectExternalEngine(){
  Intent query=new Intent("android.intent.action.TTS_SERVICE");
  List<android.content.pm.ResolveInfo> engines=getPackageManager().queryIntentServices(query,0);
  String preferred=android.provider.Settings.Secure.getString(getContentResolver(),"tts_default_synth");
  String fallback=null;
  for(android.content.pm.ResolveInfo info:engines){
   if(info.serviceInfo==null)continue;
   String name=info.serviceInfo.packageName;
   if(getPackageName().equals(name))continue;
   if(name.equals(preferred))return name;
   if(fallback==null||name.compareTo(fallback)<0)fallback=name;
  }
  return fallback;
 }
 private void populateVoices(){
  voices.clear();
  if(tts.getVoices()!=null)for(Voice v:tts.getVoices())if("vi".equals(v.getLocale().getLanguage()))voices.add(v);
  Collections.sort(voices,Comparator.comparing(Voice::getName));
  List<String> names=new ArrayList<>();
  for(Voice v:voices)names.add(v.getName()+(v.isNetworkConnectionRequired()?" (online)":" (offline)"));
  if(names.isEmpty())names.add(ready?"Giọng tiếng Việt mặc định":"Chưa có giọng tiếng Việt");
  ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,names);adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
  voiceSpinner.setAdapter(adapter);
  String saved=getPreferences(0).getString("voice","");
  for(int i=0;i<voices.size();i++)if(voices.get(i).getName().equals(saved)){voiceSpinner.setSelection(i);break;}
 }
 private void speak(){
  if(preview!=null){preview.release();preview=null;}
  if(!ready||tts==null){update("Bộ đọc tiếng Việt chưa sẵn sàng. Kiểm tra cài đặt TTS và mở lại ứng dụng.");return;}
  String value=input.getText().toString().trim();
  if(value.isEmpty()){update("Hãy nhập văn bản.");return;}
  if(!voices.isEmpty()&&voiceSpinner.getSelectedItemPosition()>=0&&voiceSpinner.getSelectedItemPosition()<voices.size()){
   Voice voice=voices.get(voiceSpinner.getSelectedItemPosition());
   if(tts.setVoice(voice)!=TextToSpeech.SUCCESS){update("Không chọn được giọng này. Hãy chọn giọng khác.");return;}getPreferences(0).edit().putString("voice",voice.getName()).apply();
  }
  tts.setSpeechRate((speed.getProgress()+50)/100f);
  tts.stop();
  int cap=Math.min(1200,TextToSpeech.getMaxSpeechInputLength());
  int at=0;boolean first=true;
  while(at<value.length()){
   int end=Math.min(at+cap,value.length());
   if(end<value.length()){
    int cut=value.lastIndexOf(' ',end);if(cut>at+100)end=cut;
    if(Character.isHighSurrogate(value.charAt(end-1)))end--;
   }
   String part=value.substring(at,end);
   int code=tts.speak(part,first?TextToSpeech.QUEUE_FLUSH:TextToSpeech.QUEUE_ADD,null,"cocpro_voice_"+at);
   if(code==TextToSpeech.ERROR){update("Không phát được giọng đọc.");return;}
   at=end;first=false;
  }
  update("Đang đọc văn bản bằng giọng Android.");
 }
 private void previewFile(){
  if(tts!=null)tts.stop();
  if(sample==null){update("Chọn file MP3/WAV để nghe thử.");return;}
  try{
   if(preview!=null){preview.release();preview=null;}
   preview=new MediaPlayer();preview.setDataSource(this,sample);
   preview.setOnPreparedListener(p->{p.start();update("Đang nghe thử file giọng...");});
   preview.setOnCompletionListener(p->{if(preview==p){preview=null;p.release();update("Đã nghe xong file.");}});
   preview.setOnErrorListener((p,what,extra)->{if(preview==p){preview=null;p.release();update("Lỗi phát file âm thanh: "+what+"/"+extra);}return true;});
   preview.prepareAsync();
  }catch(Exception e){if(preview!=null){preview.release();preview=null;}update("Không mở được file này. Hãy chọn lại file.");}
 }
 @Override protected void onActivityResult(int req,int result,Intent data){
  super.onActivityResult(req,result,data);
  if(req==PICK_AUDIO&&result==RESULT_OK&&data!=null&&data.getData()!=null){
   sample=data.getData();
   try{getContentResolver().takePersistableUriPermission(sample,Intent.FLAG_GRANT_READ_URI_PERMISSION);getPreferences(0).edit().putString("sample_uri",sample.toString()).apply();}catch(SecurityException e){getPreferences(0).edit().remove("sample_uri").apply();}
   sampleLabel.setText("Đã chọn: "+sample.getLastPathSegment());update("Đã tải file để nghe thử.");
  }
 }
 @Override protected void onDestroy(){if(tts!=null){tts.stop();tts.shutdown();tts=null;}if(preview!=null){preview.release();preview=null;}super.onDestroy();}
}