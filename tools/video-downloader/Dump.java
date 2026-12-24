import com.android.tools.smali.dexlib2.*;
import com.android.tools.smali.dexlib2.iface.*;
import com.android.tools.smali.dexlib2.iface.instruction.*;
import com.android.tools.smali.dexlib2.iface.reference.*;
import java.io.File; import java.util.*;
public class Dump {
 public static void main(String[] a) throws Exception {
  Set<String> want=new HashSet<>(Arrays.asList(Arrays.copyOfRange(a,4,a.length)));
  for(int i=0;i<4;i++){ DexFile d=DexFileFactory.loadDexFile(new File(a[i]), Opcodes.getDefault());
   for(ClassDef c:d.getClasses()) if(want.contains(c.getType())){
    System.out.println("\nCLASS "+c.getType()+" super="+c.getSuperclass()+" ifaces="+c.getInterfaces());
    for(Field f:c.getFields()) System.out.println(" field "+f.getName()+":"+f.getType()+" flags="+f.getAccessFlags());
    for(Method m:c.getMethods()){
      System.out.println(" method "+m.getName()+m.getParameterTypes()+m.getReturnType()+" flags="+m.getAccessFlags()+" regs="+(m.getImplementation()==null?0:m.getImplementation().getRegisterCount()));
      if(m.getImplementation()!=null && (m.getName().equals("onCreateWindow")||m.getName().equals("shouldOverrideUrlLoading")||m.getName().equals("onNewIntent")||m.getName().equals("onQueryPurchasesResponse")||m.getName().equals("F")||m.getName().equals("G"))){
        int idx=0; for(Instruction ins:m.getImplementation().getInstructions()){
          String ref=""; if(ins instanceof ReferenceInstruction) ref=" "+((ReferenceInstruction)ins).getReference();
          String lit=""; if(ins instanceof NarrowLiteralInstruction) lit=" ="+((NarrowLiteralInstruction)ins).getNarrowLiteral(); String reg=""; if(ins instanceof OneRegisterInstruction) reg=" v"+((OneRegisterInstruction)ins).getRegisterA();
          if(ins instanceof TwoRegisterInstruction) reg=" v"+((TwoRegisterInstruction)ins).getRegisterA()+",v"+((TwoRegisterInstruction)ins).getRegisterB();
          System.out.println("   "+(idx++)+" "+ins.getOpcode()+reg+lit+ref);
        }
      }
    }
   }
  }
 }
}
