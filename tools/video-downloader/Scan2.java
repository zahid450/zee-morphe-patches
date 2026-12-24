import com.android.tools.smali.dexlib2.*;
import com.android.tools.smali.dexlib2.iface.*;
import com.android.tools.smali.dexlib2.iface.instruction.*;
import com.android.tools.smali.dexlib2.iface.reference.*;
import java.io.File; import java.util.*;
public class Scan2 {
 public static void main(String[] a) throws Exception {
  List<ClassDef> all=new ArrayList<>();
  for(int i=0;i<4;i++) all.addAll(DexFileFactory.loadDexFile(new File(a[i]), Opcodes.getDefault()).getClasses());
  for(ClassDef c:all){
    boolean hasA=false,hasAV=false;
    for(Method m:c.getMethods()){
      if(m.getReturnType().equals("Z")&&m.getParameterTypes().toString().equals("[Landroid/app/Activity;]")) hasA=true;
      if(m.getReturnType().equals("Z")&&m.getParameterTypes().toString().equals("[Landroid/app/Activity;, Landroid/view/ViewGroup;]")) hasAV=true;
    }
    if(hasA&&hasAV){
      System.out.println("BANNER? "+c.getType()+" super="+c.getSuperclass());
      for(Method m:c.getMethods()) if(m.getReturnType().equals("Z")) System.out.println("  "+m.getName()+m.getParameterTypes()+" regs="+(m.getImplementation()==null?0:m.getImplementation().getRegisterCount()));
    }
    // Lew0 readers count
  }
  // dump Lew0 and Lbc0 summary
  for(ClassDef c:all) if(c.getType().equals("Lew0;")||c.getType().equals("Lbc0;")){
    System.out.println("\nCLASS "+c.getType()+" super="+c.getSuperclass());
    for(Field f:c.getFields()) System.out.println(" field "+f.getName()+":"+f.getType()+" flags="+f.getAccessFlags());
    for(Method m:c.getMethods()){
      System.out.println(" method "+m.getName()+m.getParameterTypes()+m.getReturnType()+" flags="+m.getAccessFlags()+" regs="+(m.getImplementation()==null?0:m.getImplementation().getRegisterCount()));
      if(c.getType().equals("Lew0;")&&m.getName().equals("a")&&m.getImplementation()!=null){
        int idx=0; for(Instruction ins:m.getImplementation().getInstructions()){
          String ref=""; if(ins instanceof ReferenceInstruction) ref=" "+((ReferenceInstruction)ins).getReference();
          String lit=""; if(ins instanceof NarrowLiteralInstruction) lit=" ="+((NarrowLiteralInstruction)ins).getNarrowLiteral();
          String reg=""; if(ins instanceof OneRegisterInstruction) reg=" v"+((OneRegisterInstruction)ins).getRegisterA();
          if(ins instanceof TwoRegisterInstruction) reg=" v"+((TwoRegisterInstruction)ins).getRegisterA()+",v"+((TwoRegisterInstruction)ins).getRegisterB();
          System.out.println("   "+(idx++)+" "+ins.getOpcode()+reg+lit+ref);
        }
      }
    }
  }
 }
}
