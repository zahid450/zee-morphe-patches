package zahid.adm.patches.shared

import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.Instruction
import com.android.tools.smali.dexlib2.iface.instruction.NarrowLiteralInstruction
import com.android.tools.smali.dexlib2.iface.instruction.WideLiteralInstruction
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference

// Independent implementation for ADM 14.0.44, written 2026-12-23 from dex
// analysis of the stock APK. Patch concepts (disable ads, disable rating
// prompts, raise connection limits to 32 simultaneous / 64 per download,
// torrent 500/100) follow Oyasumi Patches by dunecache (GPL-3.0,
// https://github.com/dunecache/oyasumi-patches), which targeted ADM 14.0.39.
// No Oyasumi code was copied; every hook below is anchored on strings/shapes
// found in 14.0.44 and fails loudly when the anchor does not match exactly.

fun Method.instructionsOrEmpty(): List<Instruction> =
    implementation?.instructions?.toList() ?: emptyList()

/**
 * Instructions of a mutable method as dexlib2 BuilderInstructions, which
 * implement the literal/register/reference interfaces (the proxy wrappers
 * behind implementation.instructions do not).
 */
fun MutableMethod.builderInstructions(): List<Instruction> = instructions

fun Method.strings(): Set<String> = instructionsOrEmpty().mapNotNull { insn ->
    if (insn.opcode == Opcode.CONST_STRING) {
        ((insn as? ReferenceInstruction)?.reference as? StringReference)?.string
    } else null
}.toSet()

fun Method.methodRefs(): List<MethodReference> = instructionsOrEmpty().mapNotNull { insn ->
    (insn as? ReferenceInstruction)?.reference as? MethodReference
}

fun Method.fieldRefs(): List<FieldReference> = instructionsOrEmpty().mapNotNull { insn ->
    (insn as? ReferenceInstruction)?.reference as? FieldReference
}

fun Method.hasMethodRef(definingClass: String? = null, name: String? = null): Boolean =
    methodRefs().any {
        (definingClass == null || it.definingClass == definingClass) &&
            (name == null || it.name == name)
    }

fun Method.sig(): String =
    "$definingClass->$name(${parameterTypes.joinToString("")})$returnType"

/** Index of the const-string instruction loading [value], or -1. */
fun List<Instruction>.constStringIndex(value: String): Int = indexOfFirst { insn ->
    insn.opcode == Opcode.CONST_STRING &&
        ((insn as? ReferenceInstruction)?.reference as? StringReference)?.string == value
}

/**
 * Literal value of a const* instruction, or null if it is not one.
 * MutableMethod instructions are proxy wrappers that do not implement the
 * dexlib2 literal/register interfaces, so fall back to reflective getters.
 */
fun Instruction.constLiteral(): Long? {
    // Note: Opcode.name is the smali name ("const/16"), not the enum name.
    if (opcode !in setOf(
            Opcode.CONST_4, Opcode.CONST_16, Opcode.CONST, Opcode.CONST_HIGH16,
            Opcode.CONST_WIDE_16, Opcode.CONST_WIDE_32, Opcode.CONST_WIDE,
            Opcode.CONST_WIDE_HIGH16
        )
    ) return null
    return when (this) {
        is NarrowLiteralInstruction -> narrowLiteral.toLong()
        is WideLiteralInstruction -> wideLiteral
        else -> reflectiveLong("getWideLiteral") ?: reflectiveLong("getNarrowLiteral")
    }
}

private fun Instruction.reflectiveLong(getter: String): Long? = try {
    (javaClass.getMethod(getter).invoke(this) as? Number)?.toLong()
} catch (e: Exception) {
    null
}

/** Register A of an instruction, via interface or reflective getter. */
fun Instruction.registerAOrFail(what: String): Int {
    val value = (this as? OneRegisterInstruction)?.registerA
        ?: reflectiveLong("getRegisterA")?.toInt()
        ?: throw PatchException("$what: cannot read register A of $opcode (${javaClass.name})")
    return value
}

/**
 * Replaces the const instruction at [index] (which must currently hold
 * [expected]) with const/16 holding [newValue], keeping its register.
 */
fun MutableMethod.replaceConst(index: Int, expected: Long, newValue: Int, what: String) {
    val insns = instructions
    val insn = insns.getOrNull(index)
        ?: throw PatchException("$what: no instruction $index in ${sig()}")
    val literal = insn.constLiteral()
        ?: throw PatchException("$what: instruction $index in ${sig()} is not a const (${insn.opcode})")
    if (literal != expected) {
        throw PatchException("$what: expected const $expected at $index in ${sig()}, found $literal")
    }
    val register = insn.registerAOrFail(what)
    if (register > 15) {
        throw PatchException("$what: register v$register in ${sig()} does not fit const/16")
    }
    val hex = if (newValue < 0) "-0x${(-newValue).toString(16)}" else "0x${newValue.toString(16)}"
    replaceInstruction(index, "const/16 v$register, $hex")
}

/** Replaces the const-string at [index] (must load [expected]) with [newValue]. */
fun MutableMethod.replaceConstString(index: Int, expected: String, newValue: String, what: String) {
    val insns = instructions
    val insn = insns.getOrNull(index)
        ?: throw PatchException("$what: no instruction $index in ${sig()}")
    val current = ((insn as? ReferenceInstruction)?.reference as? StringReference)?.string
    if (insn.opcode != Opcode.CONST_STRING || current != expected) {
        throw PatchException("$what: expected const-string \"$expected\" at $index in ${sig()}, found \"$current\"")
    }
    val register = insn.registerAOrFail(what)
    if (register > 15) {
        throw PatchException("$what: register v$register in ${sig()} does not fit const-string")
    }
    replaceInstruction(index, "const-string v$register, \"$newValue\"")
}

fun <T> List<T>.singleOrFail(what: String): T {
    if (size != 1) throw PatchException("$what: expected exactly 1 match, found $size: $this")
    return single()
}
