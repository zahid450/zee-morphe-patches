// Canonical shared copy. Duplicate per-app copies removed in 1.2.0 integration; package unchanged.
package app.morphe.util
import app.morphe.patcher.extensions.InstructionExtensions.addInstruction
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.getInstruction
import app.morphe.patcher.extensions.InstructionExtensions.removeInstruction
import app.morphe.patcher.util.proxy.mutableTypes.MutableClass
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.util.MethodUtil
import app.morphe.patcher.util.smali.ExternalLabel
fun MutableClass.findMutableMethodOf(method: MethodReference): MutableMethod =
    this.methods.first { MethodUtil.methodSignaturesMatch(it, method) }
fun MutableMethod.addInstructionsAtControlFlowLabel(insertIndex: Int, instructions: String, vararg externalLabels: ExternalLabel) {
    addInstruction(insertIndex + 1, getInstruction(insertIndex))
    addInstructions(insertIndex + 1, instructions, *externalLabels)
    removeInstruction(insertIndex)
}
