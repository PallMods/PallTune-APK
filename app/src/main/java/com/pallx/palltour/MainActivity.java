package com.pallx.palltour;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.*;
import android.view.*;
import android.widget.*;
import org.json.*;
import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.Polyline;
import java.io.*;
import java.util.*;

public class MainActivity extends Activity {
 private MapView map;
 private Polyline track, plannedRoute;
 private TextView routeInfo;
 private Marker marker;
 private TextView status, stats, title;
 private Button record, follow;
 private Handler handler=new Handler(Looper.getMainLooper());
 private boolean following=true, wasRunning=false;
 private int drawn=-1;
 private JSONObject selected;
 private final int INK=Color.rgb(17,22,25), SURFACE=Color.rgb(29,36,40), ACCENT=Color.rgb(244,145,67);
 private final Runnable tick=new Runnable(){public void run(){refresh();handler.postDelayed(this,1000);}};
 private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 private TextView label(String s,int size,int color){
  TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);return t;
 }
 private Button button(String s,Runnable fn){
  Button b=new Button(this);b.setText(s);b.setAllCaps(false);b.setTextColor(Color.WHITE);b.setMinHeight(dp(48));b.setOnClickListener(v->fn.run());return b;
 }
 @Override public void onCreate(Bundle state){
  super.onCreate(state);
  getWindow().setStatusBarColor(INK);getWindow().setNavigationBarColor(INK);
  Configuration.getInstance().load(this,getSharedPreferences("map",MODE_PRIVATE));
  Configuration.getInstance().setUserAgentValue("PallTour/0.2.0 (PallMods Android preview)");
  Configuration.getInstance().setOsmdroidBasePath(new File(getCacheDir(),"osm"));
  Configuration.getInstance().setOsmdroidTileCache(new File(getCacheDir(),"osm/tiles"));
  LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(INK);root.setPadding(dp(14),dp(12),dp(14),dp(8));
  title=label("PallTour",28,Color.WHITE);title.setTypeface(null,1);root.addView(title);
  status=label("Mulai perekaman untuk melihat lokasi GPS.",13,Color.LTGRAY);status.setPadding(0,dp(4),0,dp(10));root.addView(status);
  map=new MapView(this);map.setTileSource(TileSourceFactory.MAPNIK);map.setMultiTouchControls(true);
  map.getController().setZoom(12.0);map.getController().setCenter(new GeoPoint(-6.2,106.85));
  track=new Polyline(map);track.getOutlinePaint().setColor(ACCENT);track.getOutlinePaint().setStrokeWidth(dp(5));map.getOverlays().add(track);
  plannedRoute=new Polyline(map);plannedRoute.getOutlinePaint().setColor(Color.rgb(67,151,255));plannedRoute.getOutlinePaint().setStrokeWidth(dp(5));map.getOverlays().add(plannedRoute);
  marker=new Marker(map);marker.setAnchor(Marker.ANCHOR_CENTER,Marker.ANCHOR_BOTTOM);marker.setTitle("Posisi terakhir");
  root.addView(map,new LinearLayout.LayoutParams(-1,0,1));
  TextView attribution=label("© OpenStreetMap contributors • openstreetmap.org/copyright",11,Color.LTGRAY);root.addView(attribution);
  stats=label("0,00 km  •  00:00  •  0 km/j",20,Color.WHITE);stats.setPadding(0,dp(12),0,dp(8));root.addView(stats);
  LinearLayout row=new LinearLayout(this);record=button("Mulai perjalanan",()->toggle());row.addView(record,new LinearLayout.LayoutParams(0,-2,1));
  follow=button("Ikuti GPS",()->{following=!following;follow.setText(following?"Ikuti GPS":"Peta bebas");drawn=-1;});row.addView(follow,new LinearLayout.LayoutParams(0,-2,1));root.addView(row);
  LinearLayout bottom=new LinearLayout(this);bottom.addView(button("Riwayat",()->history()),new LinearLayout.LayoutParams(0,-2,1));bottom.addView(button("Bagikan",()->share()),new LinearLayout.LayoutParams(0,-2,1));root.addView(bottom);
  LinearLayout tools=new LinearLayout(this);
  tools.addView(button("Rute",()->routeDialog()),new LinearLayout.LayoutParams(0,-2,1));
  tools.addView(button("Garasi",()->Extras.garage(this)),new LinearLayout.LayoutParams(0,-2,1));
  tools.addView(button("Planner",()->Extras.planner(this)),new LinearLayout.LayoutParams(0,-2,1));root.addView(tools);
  routeInfo=label("",12,Color.LTGRAY);root.addView(routeInfo);
  TextView version=label("PallX • 0.2.0 preview • data perjalanan tersimpan di perangkat",11,Color.LTGRAY);root.addView(version);setContentView(root);
 }
 private void toggle(){
  if(RideService.running){startService(new Intent(this,RideService.class).setAction("STOP"));return;}
  if(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED){
   requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION},1);return;
  }
  if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){
   requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},2);return;
  }
  startRide();
 }
 private void startRide(){selected=null;following=true;drawn=-1;startForegroundService(new Intent(this,RideService.class));}
 @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){
  super.onRequestPermissionsResult(r,p,g);
  if(r==1){if(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED)toggle();else status.setText("Izin lokasi presisi diperlukan untuk merekam rute.");}
  if(r==2)startRide();
 }
 private String duration(long ms){long s=Math.max(0,ms/1000);return String.format(Locale.US,"%02d:%02d:%02d",s/3600,s/60%60,s%60);}
 private void refresh(){
  boolean active=RideService.running;
  if(wasRunning&&!active){selected=null;drawn=-1;}
  wasRunning=active;record.setText(active?"Selesai perjalanan":"Mulai perjalanan");
  if(active){
   title.setText("PallTour • Ride");
   status.setText(RideService.error.isEmpty()?(RideService.points.length()>0?"Merekam GPS • tersimpan saat selesai":"Menunggu sinyal GPS..."):RideService.error);
   stats.setText(String.format(Locale.US,"%.2f km  •  %s  •  %.0f km/j",RideService.meters/1000,duration(System.currentTimeMillis()-RideService.start),RideService.speed));
   plot(RideService.points,following);
  } else if(selected!=null){
   title.setText("Riwayat perjalanan");status.setText(new java.text.SimpleDateFormat("dd MMM yyyy, HH:mm",Locale.getDefault()).format(new Date(selected.optLong("start"))));
   stats.setText(String.format(Locale.US,"%.2f km  •  %s",selected.optDouble("meters")/1000,duration(selected.optLong("end")-selected.optLong("start"))));plot(selected.optJSONArray("points"),following);
  } else {
   title.setText("PallTour");
   status.setText(RideService.error.isEmpty()?"Mulai perekaman untuk melihat lokasi GPS.":RideService.error);
   if(RideService.start>0){stats.setText(String.format(Locale.US,"%.2f km • perjalanan terakhir",RideService.meters/1000));plot(RideService.points,false);}
  }
 }
 private void plot(JSONArray a,boolean center){
  if(a==null||a.length()==drawn)return;drawn=a.length();
  ArrayList<GeoPoint> list=new ArrayList<>();
  for(int i=0;i<a.length();i++){JSONObject p=a.optJSONObject(i);if(p!=null)list.add(new GeoPoint(p.optDouble("lat"),p.optDouble("lon")));}
  track.setPoints(list);
  map.getOverlays().remove(marker);
  if(!list.isEmpty()){GeoPoint last=list.get(list.size()-1);marker.setPosition(last);map.getOverlays().add(marker);if(center){map.getController().setZoom(16.0);map.getController().setCenter(last);}}
  map.invalidate();
 }
 private ArrayList<JSONObject> rides(){
  ArrayList<JSONObject> result=new ArrayList<>();File[] fs=new File(getFilesDir(),"rides").listFiles();if(fs==null)return result;
  Arrays.sort(fs,Comparator.comparing(File::getName).reversed());
  for(File f:fs)try(FileInputStream in=new FileInputStream(f)){ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);result.add(new JSONObject(out.toString("UTF-8")));}catch(Exception ignored){}
  return result;
 }
 private void history(){
  if(RideService.running){Toast.makeText(this,"Selesaikan perjalanan aktif terlebih dahulu.",Toast.LENGTH_SHORT).show();return;}
  ArrayList<JSONObject> data=rides();if(data.isEmpty()){new AlertDialog.Builder(this).setTitle("Riwayat").setMessage("Belum ada perjalanan tersimpan.").setPositiveButton("Tutup",null).show();return;}
  String[] items=new String[data.size()];for(int i=0;i<data.size();i++){JSONObject r=data.get(i);items[i]=new java.text.SimpleDateFormat("dd MMM, HH:mm",Locale.getDefault()).format(new Date(r.optLong("start")))+" • "+String.format(Locale.US,"%.2f km",r.optDouble("meters")/1000);}
  new AlertDialog.Builder(this).setTitle("Riwayat perjalanan").setItems(items,(d,i)->{selected=data.get(i);drawn=-1;following=true;refresh();}).setNegativeButton("Tutup",null).show();
 }
 private void share(){
  JSONObject r=selected;if(r==null){ArrayList<JSONObject> data=rides();if(!data.isEmpty())r=data.get(0);}
  if(r==null){Toast.makeText(this,"Belum ada perjalanan tersimpan.",Toast.LENGTH_SHORT).show();return;}
  String text=String.format(Locale.US,"PallTour • Aktivitas perjalanan\nJarak: %.2f km\nDurasi: %s\nSatu Jalan, Satu Tujuan.",r.optDouble("meters")/1000,duration(r.optLong("end")-r.optLong("start")));
  final JSONObject ride=r;
  new AlertDialog.Builder(this).setTitle("Bagikan aktivitas").setItems(new String[]{"Gambar Story 9:16","Teks","Ekspor GPX"},(d,n)->{
   if(n==0) Extras.shareImage(this,ride);
   if(n==1){Intent i=new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,text);startActivity(Intent.createChooser(i,"Bagikan aktivitas"));}
   if(n==2) Extras.exportGpx(this,ride);
  }).show();
 }
 private void routeDialog(){
  if(!RideService.running || RideService.points.length()==0){new AlertDialog.Builder(this).setTitle("Rute").setMessage("Mulai perjalanan dan tunggu GPS. Lalu geser peta ke tujuan, atau masukkan koordinat tujuan.").setPositiveButton("Tutup",null).show();return;}
  following=false;follow.setText("Peta bebas");
  JSONObject last=RideService.points.optJSONObject(RideService.points.length()-1);
  if(last==null)return;
  GeoPoint center=(GeoPoint)map.getMapCenter();
  LinearLayout form=new LinearLayout(this);form.setOrientation(LinearLayout.VERTICAL);form.setPadding(dp(20),dp(6),dp(20),dp(6));
  EditText lat=new EditText(this),lon=new EditText(this),server=new EditText(this);
  lat.setSingleLine();lon.setSingleLine();server.setSingleLine();lat.setHint("Lintang tujuan");lon.setHint("Bujur tujuan");server.setHint("HTTPS endpoint Valhalla");
  lat.setText(String.format(Locale.US,"%.6f",center.getLatitude()));lon.setText(String.format(Locale.US,"%.6f",center.getLongitude()));
  server.setText(getPreferences(0).getString("routing","https://valhalla1.openstreetmap.de"));
  form.addView(label("Lintang tujuan",13,Color.LTGRAY));form.addView(lat);form.addView(label("Bujur tujuan",13,Color.LTGRAY));form.addView(lon);form.addView(label("Server routing (demo untuk tes)",13,Color.LTGRAY));form.addView(server);
  form.addView(label("Koordinat awal dan tujuan dikirim ke server pilihan. Demo hanya untuk pengujian ringan; bukan layanan produksi.",12,Color.LTGRAY));
  new AlertDialog.Builder(this).setTitle("Rencanakan rute motor").setView(form).setNegativeButton("Batal",null).setNeutralButton("Hapus rute",(d,n)->{plannedRoute.setPoints(new ArrayList<GeoPoint>());routeInfo.setText("");map.invalidate();}).setPositiveButton("Hitung rute",(d,n)->{
   try{
    double y=Double.parseDouble(lat.getText().toString()),x=Double.parseDouble(lon.getText().toString());
    String url=server.getText().toString().trim();
    if(!Double.isFinite(y)||!Double.isFinite(x)||Math.abs(y)>90||Math.abs(x)>180||!url.startsWith("https://"))throw new IllegalArgumentException();
    getPreferences(0).edit().putString("routing",url).apply();routeInfo.setText("Menghitung rute...");
    new Thread(()->{
     try{Extras.Route r=Extras.route(url,last.optDouble("lat"),last.optDouble("lon"),y,x);
      runOnUiThread(()->{if(isFinishing()||isDestroyed())return;plannedRoute.setPoints(r.points);map.invalidate();routeInfo.setText(r.summary);new AlertDialog.Builder(this).setTitle("Panduan rute • "+r.summary).setMessage(r.instructions).setPositiveButton("Tutup",null).show();});
     }catch(Exception e){runOnUiThread(()->routeInfo.setText("Rute gagal. Cek koneksi atau endpoint."));}
    }).start();
   }catch(Exception e){Toast.makeText(this,"Koordinat atau server tidak valid.",Toast.LENGTH_SHORT).show();}
  }).show();
 }
 @Override public void onResume(){super.onResume();map.onResume();handler.post(tick);}
 @Override public void onPause(){handler.removeCallbacks(tick);map.onPause();super.onPause();}
 @Override public void onDestroy(){handler.removeCallbacks(tick);map.onDetach();super.onDestroy();}
}
