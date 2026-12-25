package app.zee.patches.shared

import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.instruction.NarrowLiteralInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.instruction.WideLiteralInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference
import com.android.tools.smali.dexlib2.iface.reference.TypeReference

/**
 * Formats a single dexlib2 [Instruction] into searchable text containing its opcode,
 * referenced string/method/field/type, and literal value.
 *
 * `Instruction.toString()` only returns the Java object identity in dexlib2 and never
 * contains referenced string literals or member names.
 */
internal fun Instruction.searchableText(): String = buildString {
    append(opcode.name)
    if (this@searchableText is ReferenceInstruction) {
        when (val ref = reference) {
            is StringReference -> {
                append(' ')
                append(ref.string)
            }
            is MethodReference -> {
                append(' ')
                append(ref.definingClass)
                append("->")
                append(ref.name)
            }
            is FieldReference -> {
                append(' ')
                append(ref.definingClass)
                append("->")
                append(ref.name)
                append(':')
                append(ref.type)
            }
            is TypeReference -> {
                append(' ')
                append(ref.type)
            }
        }
    }
    if (this@searchableText is NarrowLiteralInstruction) {
        append(' ')
        append(narrowLiteral)
        append(" 0x")
        append(Integer.toHexString(narrowLiteral))
    } else if (this@searchableText is WideLiteralInstruction) {
        append(' ')
        append(wideLiteral)
        append(" 0x")
        append(java.lang.Long.toHexString(wideLiteral))
    }
}

/**
 * Returns searchable text across all instructions in this method, or `null` if the method
 * has no implementation.
 */
internal fun Method.searchableInstructionText(): String? =
    implementation?.instructions?.joinToString("\n") { it.searchableText() }

/**
 * Returns `true` if any instruction in this method references a string containing [needle].
 */
internal fun Method.containsStringLiteral(needle: String, ignoreCase: Boolean = false): Boolean =
    implementation?.instructions?.any { insn ->
        val ref = (insn as? ReferenceInstruction)?.reference as? StringReference
        ref != null && ref.string.contains(needle, ignoreCase = ignoreCase)
    } == true
