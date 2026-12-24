import com.android.tools.smali.dexlib2.*;
import com.android.tools.smali.dexlib2.iface.*;
import com.android.tools.smali.dexlib2.iface.instruction.*;
import com.android.tools.smali.dexlib2.iface.reference.*;
import java.io.File; import java.util.*;
public class Scan3{public static void main(String[] a)throws Exception{
 for(int i=0;i<4;i++)for(ClassDef c:DexFileFactory.loadDexFile(new File(a[i]),Opcodes.getDefault()).getClasses()){
  if(!"Landroid/webkit/WebChromeClient;".equals(c.getSuperclass()))continue;
  for(Method m:c.getMethods())if(m.getName().equals("onCreateWindow")){
   Set<String> calls=new HashSet<>(),fields=new HashSet<>();
   if(m.getImplementation()!=null)for(Instruction ins:m.getImplementation().getInstructions())if(ins instanceof ReferenceInstruction){Reference r=((ReferenceInstruction)ins).getReference();if(r instanceof MethodReference)calls.add(((MethodReference)r).getDefiningClass()+"->"+((MethodReference)r).getName());if(r instanceof FieldReference)fields.add(((FieldReference)r).getDefiningClass()+"->"+((FieldReference)r).getName()+":"+((FieldReference)r).getType());}
   System.out.println(c.getType()+" regs="+(m.getImplementation()==null?0:m.getImplementation().getRegisterCount())+" calls="+calls+" fields="+fields);
  }
 }}}
