package android.content;
import android.net.Uri;
public class ClipData {
 public ClipData(ClipDescription d, Item i){}
 public ClipDescription getDescription(){return null;} public int getItemCount(){return 0;} public Item getItemAt(int i){return null;} public void addItem(Item i){}
 public static class Item{ public Item(CharSequence t,String h,Intent in,Uri u){} public CharSequence getText(){return null;} public String getHtmlText(){return null;} public Intent getIntent(){return null;} public Uri getUri(){return null;} }
}
