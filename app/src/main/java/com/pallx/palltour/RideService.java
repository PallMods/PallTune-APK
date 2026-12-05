package com.pallx.palltour;

import android.app.*;
import android.content.*;
import android.location.*;
import android.os.*;
import org.json.*;
import java.io.*;
import java.util.Locale;

public class RideService extends Service implements LocationListener {
 public static boolean running=false;
 public static JSONArray points=new JSONArray();
 public static long start=0;
 public static double meters=0, speed=0;
 public static String error="";
 private LocationManager manager;
 private Location last;
 @Override public IBinder onBind(Intent intent){return null;}
 @Override public int onStartCommand(Intent intent,int flags,int id){
  if(intent!=null && "STOP".equals(intent.getAction())){finishRide();return START_NOT_STICKY;}
  if(running)return START_NOT_STICKY;
  error="";points=new JSONArray();meters=0;speed=0;last=null;start=System.currentTimeMillis();
  NotificationManager nm=getSystemService(NotificationManager.class);
  nm.createNotificationChannel(new NotificationChannel("rides","Perekaman perjalanan",NotificationManager.IMPORTANCE_LOW));
  PendingIntent open=PendingIntent.getActivity(this,1,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
  PendingIntent stop=PendingIntent.getService(this,2,new Intent(this,RideService.class).setAction("STOP"),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
  Notification n=new Notification.Builder(this,"rides").setSmallIcon(android.R.drawable.ic_menu_mylocation).setContentTitle("PallTour • Merekam perjalanan").setContentText("Lokasi aktif selama perekaman").setContentIntent(open).setOngoing(true).addAction(new Notification.Action.Builder(null,"Selesai",stop).build()).build();
  startForeground(11,n);
  manager=getSystemService(LocationManager.class);
  try {
   if(!manager.isProviderEnabled(LocationManager.GPS_PROVIDER))throw new IllegalStateException("Aktifkan GPS dahulu.");
   manager.requestLocationUpdates(LocationManager.GPS_PROVIDER,1000L,2f,this);
   running=true;
  } catch(Exception e){error="GPS tidak tersedia atau izin lokasi belum diberikan.";stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();}
  return START_NOT_STICKY;
 }
 @Override public void onLocationChanged(Location l){
  if(!running || !l.hasAccuracy() || l.getAccuracy()>45)return;
  if(last!=null){
   double delta=l.distanceTo(last);
   long dt=l.getElapsedRealtimeNanos()-last.getElapsedRealtimeNanos();
   if(dt<=0 || delta/(dt/1e9)>80)return;
   if(delta<3){speed=l.hasSpeed()?l.getSpeed()*3.6:0;return;}
   meters+=delta;
  }
  last=new Location(l);speed=l.hasSpeed()?l.getSpeed()*3.6:0;
  try{
   JSONObject p=new JSONObject();
   p.put("lat",l.getLatitude());p.put("lon",l.getLongitude());p.put("time",l.getTime());p.put("ele",l.hasAltitude()?l.getAltitude():0);
   points.put(p);
  }catch(JSONException ignored){}
 }
 private void finishRide(){
  if(running){
   running=false;
   try{
    JSONObject ride=new JSONObject();
    ride.put("start",start);ride.put("end",System.currentTimeMillis());ride.put("meters",meters);ride.put("points",points);
    File dir=new File(getFilesDir(),"rides");dir.mkdirs();
    File file=new File(dir,start+".json");
    try(FileOutputStream out=new FileOutputStream(file)){out.write(ride.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));}
   }catch(Exception e){error="Gagal menyimpan perjalanan.";}
  }
  if(manager!=null)manager.removeUpdates(this);
  stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();
 }
 @Override public void onDestroy(){if(manager!=null)manager.removeUpdates(this);running=false;super.onDestroy();}
 @Override public void onProviderEnabled(String p){}
 @Override public void onProviderDisabled(String p){speed=0;error="GPS dimatikan. Aktifkan kembali untuk melanjutkan.";}
 @Override public void onStatusChanged(String p,int status,Bundle extras){}
}
