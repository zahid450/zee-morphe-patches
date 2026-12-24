package zahid.ary.patches.shared

import app.morphe.patcher.extensions.InstructionExtensions.instructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.AccessFlags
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

// Independent implementation for ARY PLUS 3.8.3 (versionCode 183), written
// 2026-12-24 from dex audit of genuine stock. The original ARY-specific
// Morphe patch source was not found in the public searches recorded in
// BUILD-REPORT.md, so no creator code/hooks were copied. Hooks anchor on
// readable class/method names, SDK calls and strings; obfuscated utility
// and provider classes are discovered from those anchors and every
// unexpected shape fails loudly with PatchException.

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

fun Method.hasMethodRef(definingClass: String? = null, name: String? = null): Boolean =
    methodRefs().any {
        (definingClass == null || it.definingClass == definingClass) &&
            (name == null || it.name == name)
    }

fun Method.fieldRefs(): List<FieldReference> = instructionsOrEmpty().mapNotNull { insn ->
    (insn as? ReferenceInstruction)?.reference as? FieldReference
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

/**
 * Dynamic register computation (1.0.2). Register counts differ between
 * different app versions, so no hook may
 * hardcode a register count or a parameter register number. Parameter
 * registers sit at the END of the register file: the first parameter
 * register is registerCount - (this? + declared parameter widths), with
 * long/double parameters taking two registers. Locals below that are
 * dead at method entry (uninitialized; the stock body writes before it
 * reads), so v0.. are safe scratch registers only when verified to lie
 * below the parameter block. Every failure here is a loud PatchException:
 * a genuinely different build must fail, never silently mis-patch.
 */
fun MutableMethod.registerCountOrFail(what: String): Int =
    implementation?.registerCount
        ?: throw PatchException("$what: ${sig()} has no body")

private fun MutableMethod.parameterWidths(): List<Int> =
    (if (AccessFlags.STATIC.isSet(accessFlags)) emptyList() else listOf(1)) +
        parameterTypes.map { if (it.toString() == "J" || it.toString() == "D") 2 else 1 }

private fun MutableMethod.firstParameterRegister(what: String): Int {
    val regs = registerCountOrFail(what)
    val first = regs - parameterWidths().sum()
    if (first < 0) {
        throw PatchException(
            "$what: ${sig()} has $regs registers, fewer than its parameter block"
        )
    }
    return first
}

/** Register holding `this` (p0). Fails loudly on a static method. */
fun MutableMethod.thisRegister(what: String): Int {
    if (AccessFlags.STATIC.isSet(accessFlags)) {
        throw PatchException("$what: ${sig()} is static, it has no this register")
    }
    return firstParameterRegister(what)
}

/** Register holding declared parameter [index] (0-based, excluding this). */
fun MutableMethod.argumentRegister(index: Int, what: String): Int {
    val widths = parameterWidths()
    val offset = if (AccessFlags.STATIC.isSet(accessFlags)) 0 else 1
    if (index < 0 || index + offset >= widths.size) {
        throw PatchException("$what: ${sig()} has no declared parameter $index")
    }
    return firstParameterRegister(what) + widths.take(index + offset).sum()
}

/**
 * [count] verified dead-local scratch registers (v0, v1, ...). Each must
 * lie strictly below the parameter block, so it can never alias `this`
 * or an argument; otherwise this fails loudly instead of clobbering one.
 */
fun MutableMethod.scratchRegisters(count: Int, what: String): List<Int> {
    val first = firstParameterRegister(what)
    if (count > first) {
        throw PatchException(
            "$what: ${sig()} has $first local register(s) below its parameters, " +
                "need $count scratch register(s)"
        )
    }
    return (0 until count).toList()
}

fun MutableMethod.scratchRegister(what: String): Int = scratchRegisters(1, what)[0]

/** Loud check for registers used in 4-bit operands (non-range invoke, iput). */
fun MutableMethod.requireRegisterFits4Bit(register: Int, what: String): Int {
    if (register > 15) {
        throw PatchException(
            "$what: register v$register in ${sig()} does not fit a 4-bit operand"
        )
    }
    return register
}

fun <T> List<T>.singleOrFail(what: String): T {
    if (size != 1) throw PatchException("$what: expected exactly 1 match, found $size: $this")
    return single()
}
