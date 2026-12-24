import com.android.tools.smali.dexlib2.*;
import com.android.tools.smali.dexlib2.iface.*;
import com.android.tools.smali.dexlib2.iface.instruction.*;
import com.android.tools.smali.dexlib2.iface.reference.*;
import java.io.File; import java.util.*;
public class Scan {
 static List<ClassDef> all=new ArrayList<>();
 public static void main(String[] a) throws Exception {
  for(String p:a){ DexFile d=DexFileFactory.loadDexFile(new File(p), Opcodes.getDefault()); all.addAll(d.getClasses()); }
  System.out.println("classes "+all.size());
  for(ClassDef c:all){
   for(Method m:c.getMethods()){
    if(m.getImplementation()==null) continue;
    Set<String> strs=new HashSet<>(); Set<String> calls=new HashSet<>();
    for(Instruction ins:m.getImplementation().getInstructions()){
      if(ins instanceof ReferenceInstruction){ Reference r=((ReferenceInstruction)ins).getReference();
        if(r instanceof StringReference) strs.add(((StringReference)r).getString());
        if(r instanceof MethodReference){MethodReference mr=(MethodReference)r; calls.add(mr.getDefiningClass()+"->"+mr.getName());}
      }
    }
    boolean interesting = strs.stream().anyMatch(s->s.contains("removeads")||s.contains("Remove Ads")||s.equals("video.downloader.videodownloader.removeads"))
      || m.getName().equals("shouldOverrideUrlLoading") || m.getName().equals("onCreateWindow")
      || c.getType().contains("BrowserActivity") || c.getType().contains("MainTabsActivity") || c.getType().contains("BrowserApp");
    if(interesting){
      System.out.println("\n=="+c.getType()+" super="+c.getSuperclass()+" "+m.getName()+m.getParameterTypes()+m.getReturnType()+" regs="+(m.getImplementation()==null?0:m.getImplementation().getRegisterCount()));
      if(!strs.isEmpty()) System.out.println(" strs="+strs);
      // print calls relevant
      for(String s:calls) if(s.contains("WebView")||s.contains("Purchase")||s.contains("billing")||s.contains("getUrl")||s.contains("setWebView")) System.out.println(" call "+s);
    }
   }
  }
 }
}
