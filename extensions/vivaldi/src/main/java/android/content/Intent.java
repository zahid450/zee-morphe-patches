package android.content;
import android.net.Uri;
public class Intent {
 public static final String EXTRA_TEXT="android.intent.extra.TEXT";
 public CharSequence getCharSequenceExtra(String n){return null;}
 public Intent putExtra(String n,CharSequence v){return this;}
 public Uri getData(){return null;} public Intent setData(Uri u){return this;}
 public ClipData getClipData(){return null;} public void setClipData(ClipData c){}
}
