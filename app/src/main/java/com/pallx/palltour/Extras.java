package com.pallx.palltour;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;
import android.widget.*;
import org.json.*;
import org.osmdroid.util.GeoPoint;
import java.net.*;
import java.io.*;
import java.util.*;
import java.text.SimpleDateFormat;
public final class Extras {
 private static String duration(long s){s=Math.max(0,s/1000);return String.format(Locale.US,"%02d:%02d",s/3600,s/60%60);}
 private static String date(long t){return new SimpleDateFormat("dd MMM yyyy • HH:mm",Locale.getDefault()).format(new Date(t));}
 private static void toast(Activity a,String s){Toast.makeText(a,s,Toast.LENGTH_LONG).show();}
 private static Uri save(Activity a,String name,String mime,byte[] bytes,boolean image)throws Exception{
  if(Build.VERSION.SDK_INT<29)throw new IOException("Android 10 atau lebih baru diperlukan");
  ContentValues v=new ContentValues();v.put(MediaStore.MediaColumns.DISPLAY_NAME,name);v.put(MediaStore.MediaColumns.MIME_TYPE,mime);
  v.put(MediaStore.MediaColumns.RELATIVE_PATH,image?"Pictures/PallTour":"Download/PallTour");v.put(MediaStore.MediaColumns.IS_PENDING,1);
  Uri uri=a.getContentResolver().insert(image?MediaStore.Images.Media.EXTERNAL_CONTENT_URI:MediaStore.Downloads.EXTERNAL_CONTENT_URI,v);
  if(uri==null)throw new IOException();
  try{try(OutputStream out=a.getContentResolver().openOutputStream(uri)){if(out==null)throw new IOException();out.write(bytes);}v.clear();v.put(MediaStore.MediaColumns.IS_PENDING,0);a.getContentResolver().update(uri,v,null,null);return uri;}
  catch(Exception e){a.getContentResolver().delete(uri,null,null);throw e;}
 }
 private static void send(Activity a,Uri uri,String type){Intent i=new Intent(Intent.ACTION_SEND).setType(type).putExtra(Intent.EXTRA_STREAM,uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);i.setClipData(ClipData.newRawUri("PallTour",uri));a.startActivity(Intent.createChooser(i,"Bagikan perjalanan"));}
 public static void shareImage(Activity a,JSONObject ride){
  new Thread(()->{try{
   JSONArray arr=ride.optJSONArray("points");if(arr==null||arr.length()<2){a.runOnUiThread(()->toast(a,"Belum ada jalur GPS yang cukup."));return;}
   Bitmap b=Bitmap.createBitmap(1080,1920,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(b);c.drawColor(Color.rgb(17,22,25));
   Paint p=new Paint(3);p.setColor(Color.WHITE);p.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));p.setTextSize(75);c.drawText("PallTour",80,155,p);
   p.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));p.setColor(0xffa9b4b7);p.setTextSize(35);c.drawText(date(ride.optLong("start")),80,215,p);
   double minX=Double.MAX_VALUE,minY=Double.MAX_VALUE,maxX=-Double.MAX_VALUE,maxY=-Double.MAX_VALUE;
   double[] xs=new double[arr.length()],ys=new double[arr.length()];double latitude=arr.getJSONObject(0).getDouble("lat");
   for(int i=0;i<arr.length();i++){JSONObject q=arr.getJSONObject(i);xs[i]=q.getDouble("lon")*Math.cos(Math.toRadians(latitude));ys[i]=-q.getDouble("lat");minX=Math.min(minX,xs[i]);maxX=Math.max(maxX,xs[i]);minY=Math.min(minY,ys[i]);maxY=Math.max(maxY,ys[i]);}
   double scale=Math.min(860/Math.max(maxX-minX,0.000001),1000/Math.max(maxY-minY,0.000001));
   float ox=(float)((1080-(maxX-minX)*scale)/2),oy=(float)(300+(1000-(maxY-minY)*scale)/2);
   Path path=new Path();float fx=0,fy=0,lx=0,ly=0;for(int i=0;i<xs.length;i++){lx=ox+(float)((xs[i]-minX)*scale);ly=oy+(float)((ys[i]-minY)*scale);if(i==0){fx=lx;fy=ly;path.moveTo(lx,ly);}else path.lineTo(lx,ly);}
   p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(18);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);p.setColor(0xfff49143);c.drawPath(path,p);p.setStyle(Paint.Style.FILL);p.setColor(0xff62d0a0);c.drawCircle(fx,fy,17,p);p.setColor(0xfff49143);c.drawCircle(lx,ly,17,p);
   p.setColor(Color.WHITE);p.setTextSize(100);p.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));c.drawText(String.format(Locale.US,"%.2f km",ride.optDouble("meters")/1000),80,1500,p);
   p.setTextSize(60);c.drawText(duration(ride.optLong("end")-ride.optLong("start"))+" jam",80,1640,p);
   p.setColor(0xffa9b4b7);p.setTypeface(Typeface.DEFAULT);p.setTextSize(33);c.drawText("Jarak dan durasi perjalanan GPS",80,1710,p);c.drawText("Satu Jalan, Satu Tujuan.",80,1830,p);
   ByteArrayOutputStream out=new ByteArrayOutputStream();b.compress(Bitmap.CompressFormat.PNG,100,out);b.recycle();Uri uri=save(a,"PallTour-"+ride.optLong("start")+".png","image/png",out.toByteArray(),true);a.runOnUiThread(()->send(a,uri,"image/png"));
  }catch(Exception e){a.runOnUiThread(()->toast(a,"Gagal membuat gambar: "+e.getMessage()));}}).start();
 }
 public static void exportGpx(Activity a,JSONObject ride){
  new Thread(()->{try{
   JSONArray arr=ride.optJSONArray("points");if(arr==null||arr.length()==0)throw new IOException("Jalur kosong");
   StringBuilder xml=new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?><gpx version=\"1.1\" creator=\"PallTour\" xmlns=\"http://www.topografix.com/GPX/1/1\"><trk><name>PallTour Ride</name><trkseg>");
   SimpleDateFormat fmt=new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'",Locale.US);fmt.setTimeZone(TimeZone.getTimeZone("UTC"));
   for(int i=0;i<arr.length();i++){JSONObject p=arr.getJSONObject(i);xml.append("<trkpt lat=\"").append(p.getDouble("lat")).append("\" lon=\"").append(p.getDouble("lon")).append("\"><ele>").append(p.optDouble("ele",0)).append("</ele><time>").append(fmt.format(new Date(p.getLong("time")))).append("</time></trkpt>");}
   xml.append("</trkseg></trk></gpx>");Uri uri=save(a,"PallTour-"+ride.optLong("start")+".gpx","application/gpx+xml",xml.toString().getBytes("UTF-8"),false);a.runOnUiThread(()->send(a,uri,"application/gpx+xml"));
  }catch(Exception e){a.runOnUiThread(()->toast(a,"Gagal ekspor GPX: "+e.getMessage()));}}).start();
 }
 public static void garage(Activity a){records(a,"Garasi motor","garage",new String[]{"Nama motor","Merek / tipe","Tahun","Odometer (km)","Catatan servis"});}
 public static void planner(Activity a){records(a,"Touring Planner","planner",new String[]{"Judul touring","Titik kumpul","Tujuan","Tanggal / jam","Catatan & perlengkapan"});}
 private static void records(Activity a,String title,String key,String[] fields){
  android.content.SharedPreferences prefs=a.getSharedPreferences("local_features",0);JSONArray data;
  try{data=new JSONArray(prefs.getString(key,"[]"));}catch(Exception e){data=new JSONArray();}
  final JSONArray rows=data;String[] labels=new String[rows.length()];for(int i=0;i<labels.length;i++)labels[i]=rows.optJSONObject(i).optString("0")+" • "+rows.optJSONObject(i).optString("2");
  new AlertDialog.Builder(a).setTitle(title).setItems(labels,(d,i)->edit(a,title,key,fields,rows,i)).setNegativeButton("Tutup",null).setPositiveButton("Tambah",(d,i)->edit(a,title,key,fields,rows,-1)).show();
 }
 private static void edit(Activity a,String title,String key,String[] fields,JSONArray rows,int index){
  LinearLayout layout=new LinearLayout(a);layout.setOrientation(LinearLayout.VERTICAL);layout.setPadding(36,12,36,12);
  EditText[] inputs=new EditText[fields.length];JSONObject current=index<0?new JSONObject():rows.optJSONObject(index);
  for(int i=0;i<fields.length;i++){TextView l=new TextView(a);l.setText(fields[i]);layout.addView(l);inputs[i]=new EditText(a);inputs[i].setSingleLine(i<fields.length-1);inputs[i].setText(current.optString(""+i));layout.addView(inputs[i]);}
  ScrollView scroll=new ScrollView(a);scroll.addView(layout);
  AlertDialog.Builder b=new AlertDialog.Builder(a).setTitle(title).setView(scroll).setNegativeButton("Batal",null).setPositiveButton("Simpan",null);
  if(index>=0)b.setNeutralButton("Hapus",(d,n)->new AlertDialog.Builder(a).setMessage("Hapus data ini?").setNegativeButton("Batal",null).setPositiveButton("Hapus",(x,y)->{rows.remove(index);a.getSharedPreferences("local_features",0).edit().putString(key,rows.toString()).apply();records(a,title,key,fields);}).show());
  AlertDialog dialog=b.create();dialog.setOnShowListener(d->dialog.getButton(-1).setOnClickListener(v->{if(inputs[0].getText().toString().trim().isEmpty()){inputs[0].setError("Wajib diisi");return;}try{JSONObject row=new JSONObject();for(int i=0;i<inputs.length;i++)row.put(""+i,inputs[i].getText().toString().trim());if(index<0)rows.put(row);else rows.put(index,row);a.getSharedPreferences("local_features",0).edit().putString(key,rows.toString()).apply();dialog.dismiss();records(a,title,key,fields);}catch(Exception e){toast(a,"Gagal menyimpan.");}}));dialog.show();
 }
 public static final class Route { public final ArrayList<GeoPoint> points=new ArrayList<>();public String summary,instructions; }
 public static Route route(String endpoint,double a,double b,double c,double d)throws Exception{
  JSONObject req=new JSONObject().put("locations",new JSONArray().put(new JSONObject().put("lat",a).put("lon",b)).put(new JSONObject().put("lat",c).put("lon",d))).put("costing","motorcycle").put("costing_options",new JSONObject().put("motorcycle",new JSONObject().put("use_highways",0.0).put("use_tolls",0.0))).put("units","kilometers");
  URL url=new URL(endpoint.replaceAll("/+$","")+"/route");HttpURLConnection con=(HttpURLConnection)url.openConnection();con.setConnectTimeout(15000);con.setReadTimeout(20000);con.setRequestMethod("POST");con.setRequestProperty("Content-Type","application/json");con.setRequestProperty("User-Agent","PallTour/0.2.0");con.setDoOutput(true);con.setInstanceFollowRedirects(false);
  try{try(OutputStream out=con.getOutputStream()){out.write(req.toString().getBytes("UTF-8"));}
   if(con.getResponseCode()!=200)throw new IOException("Routing HTTP "+con.getResponseCode());
   ByteArrayOutputStream bytes=new ByteArrayOutputStream();try(InputStream in=con.getInputStream()){byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){if(bytes.size()+n>5000000)throw new IOException("Rute terlalu besar");bytes.write(buf,0,n);}}
   JSONObject trip=new JSONObject(bytes.toString("UTF-8")).getJSONObject("trip");JSONObject s=trip.getJSONObject("summary");Route r=new Route();r.summary=String.format(Locale.US,"%.1f km • %d menit",s.getDouble("length"),Math.round(s.getDouble("time")/60));StringBuilder steps=new StringBuilder();JSONArray legs=trip.getJSONArray("legs");
   for(int j=0;j<legs.length();j++){JSONObject leg=legs.getJSONObject(j);decode(leg.getString("shape"),r.points);JSONArray maneuvers=leg.optJSONArray("maneuvers");if(maneuvers!=null)for(int k=0;k<maneuvers.length();k++){JSONObject m=maneuvers.getJSONObject(k);steps.append(m.optString("instruction")).append(" • ").append(String.format(Locale.US,"%.1f km",m.optDouble("length",0))).append("\n\n");}}
   r.instructions=steps.toString();return r;
  }finally{con.disconnect();}
 }
 private static void decode(String s,ArrayList<GeoPoint> pts){int i=0,lat=0,lon=0;while(i<s.length()){int[] vals=new int[2];for(int k=0;k<2;k++){int shift=0,value=0,v;do{v=s.charAt(i++)-63;value|=(v&31)<<shift;shift+=5;}while(v>=32&&shift<35);vals[k]=(value&1)!=0?~(value>>1):value>>1;}lat+=vals[0];lon+=vals[1];pts.add(new GeoPoint(lat/1000000.0,lon/1000000.0));}}
}
