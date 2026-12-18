package es.safephone.easy.test;
import android.app.*;
import android.content.Intent;
import android.widget.TextView;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
public class Probe extends Activity {
 public void onCreate(android.os.Bundle b){
  super.onCreate(b);
  String action=String.valueOf(getIntent().getAction());
  android.util.Log.i("SafePhoneProbe",action);
  try(FileOutputStream result=openFileOutput("last-action",MODE_PRIVATE)){
   result.write(action.getBytes(StandardCharsets.UTF_8));
  } catch(IOException e){ throw new RuntimeException(e); }
  if("qa.CLICK".equals(getIntent().getAction())){
   TextView result=new TextView(this);
   result.setText("qa.CLICK");
   setContentView(result);
  }
  if("qa.NOTIFY".equals(getIntent().getAction())){
   NotificationManager m=getSystemService(NotificationManager.class);
   m.createNotificationChannel(new NotificationChannel("qa","QA",3));
   m.notify(1,new Notification.Builder(this,"qa").setSmallIcon(android.R.drawable.ic_dialog_info)
    .setContentTitle("OpenSafePhoneProbe").setContentIntent(PendingIntent.getActivity(this,0,new Intent(this,Probe.class).setAction("qa.CLICK"),PendingIntent.FLAG_IMMUTABLE)).build());
  }
 }
}