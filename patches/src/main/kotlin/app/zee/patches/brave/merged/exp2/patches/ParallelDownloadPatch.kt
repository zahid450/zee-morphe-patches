// Experimental 2 (GPL-3.0): Parallel Downloading 6 connections (1.0.66).
//
// Zahid asked for the patch at 6 max. Chromium native default is
// request_count 3 / min slice ~1.3 MB; 6 matches the net stack per-host
// socket cap (g_max_sockets_per_group=6), so higher would only queue.
// min_slice_size 256 KB lets smaller files parallelize too. Default ON
// because Zahid asked to add it (opt-in OFF would silently do nothing);
// untick it to revert. Clean bundle untouched.
//
// Method credit: upstream Blue (zimza1abim/blue-morphe-patches, GPL-3.0)
// FontismNativeFontPatch / LibraryLoaderFingerprint (loader predicate
// below) + FontismBootstrap.appendCommandLineSwitch (runtime, see
// ParallelDownload.java). Blue hooks beforeChromiumLoad at the library
// loader entry; we keep that hook AND add the deterministic window
// verified in Brave 1.102.72 Monoarm64 dex: LibraryLoader.initialize()
// (same class as the loader) first ensures CommandLine.init() ran, then
// hands argv to native and nulls the Java switch map. Inserting right
// after that init-check (at the sget-object CommandLine convergence
// point, both branches) guarantees the merged enable-features switch is
// in the argv native FeatureList init later reads - appending before
// init would be wiped, after the handoff silently ignored.
package exp2.patches

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.bytecodePatch
import com.android.tools.smali.dexlib2.AccessFlags
import com.android.tools.smali.dexlib2.Opcode
import app.morphe.patcher.util.proxy.mutableTypes.MutableMethod
import com.android.tools.smali.dexlib2.iface.Method
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import com.android.tools.smali.dexlib2.iface.reference.StringReference
import zahid.kveld.patches.shared.Constants

private const val COMMAND_LINE = "Lorg/chromium/base/CommandLine;"
private const val RUNTIME = "Lexp2/runtime/ParallelDownload;"

// Blue LibraryLoaderFingerprint.isChromiumLibraryLoader (GPL-3.0):
// loadAlreadyLocked(ApplicationInfo) - behavior, not obfuscated names.
private fun isChromiumLibraryLoader(method: Method): Boolean {
    if (AccessFlags.STATIC.isSet(method.accessFlags) || method.returnType != "V" ||
        method.parameterTypes.map(CharSequence::toString) !=
        listOf("Landroid/content/pm/ApplicationInfo;")
    ) return false
    val references = method.implementation?.instructions?.mapNotNull {
        (it as? ReferenceInstruction)?.reference
    } ?: return false
    return references.any {
        it is FieldReference && it.definingClass == "Landroid/content/pm/ApplicationInfo;" &&
            it.name == "packageName"
    } && references.any {
        it is MethodReference &&
            it.definingClass == "Lorg/chromium/base/library_loader/ProcessInitException;" &&
            it.name == "<init>"
    } && references.any {
        it is MethodReference && it.definingClass == "Ljava/lang/System;" &&
            it.name == "loadLibrary" && it.returnType == "V" &&
            it.parameterTypes.map(CharSequence::toString) == listOf("Ljava/lang/String;")
    }
}

// LibraryLoader.initialize(): same class as the loader, ()V, ensures
// CommandLine.init then hands argv to native. Pinned by behavior:
// CommandLine isInitialized/init calls + success log string.
private fun isLibraryInitialize(method: Method, loaderClass: String): Boolean {
    if (method.definingClass != loaderClass ||
        AccessFlags.STATIC.isSet(method.accessFlags) || method.returnType != "V" ||
        method.parameterTypes.isNotEmpty()
    ) return false
    val references = method.implementation?.instructions?.mapNotNull {
        (it as? ReferenceInstruction)?.reference
    } ?: return false
    return references.any {
        it is StringReference && it.string == "Successfully loaded native library"
    } && references.any {
        it is MethodReference && it.definingClass == COMMAND_LINE &&
            it.returnType == "Z" && it.parameterTypes.isEmpty()
    } && references.any {
        it is MethodReference && it.definingClass == COMMAND_LINE &&
            it.returnType == "V" &&
            it.parameterTypes.map(CharSequence::toString) == listOf("[Ljava/lang/String;")
    }
}

@Suppress("unused")
val parallelDownloadPatch = bytecodePatch(
    name = "Parallel Downloading 6 Connections",
    description = "Brave native parallel downloading raised from Chromium default 3 requests / ~1.3 MB min slice to 6 requests / 256 KB min slice (enable-features ParallelDownloading:request_count/6/min_slice_size/262144, merged with any existing enable-features, never overwritten). 6 is the hard ceiling: Chromium allows 6 sockets per host, so more would only queue - for 16-64 threads use ADM via the Download-with popup. Helps only HTTP/1.1 servers that support Range + Content-Length and throttle per connection (up to ~2x vs 3); no gain on HTTP/2/QUIC downloads or when your link is already saturated. Keep Settings > Downloads > Parallel downloading ON. Verify in logcat: Exp2ParallelDl. Clone-test first; untick and re-patch to revert.",
    default = true,
) {
    compatibleWith(Constants.COMPATIBILITY_BRAVE)
    extendWith("extensions/e171.mpe")

    execute {
        val loaders = mutableListOf<Method>()
        classDefForEach { classDef ->
            classDef.methods.filterTo(loaders, ::isChromiumLibraryLoader)
        }
        if (loaders.size != 1) {
            throw PatchException(
                "Chromium library loader must be unique: ${loaders.size} candidates"
            )
        }
        // classDefForEach yields immutable defs; Fingerprint.match(method)
        // is Blue's route to the MutableMethod (FontismNativeFontPatch).
        val loaderFound = loaders.single()
        val loader: MutableMethod = Fingerprint(
            definingClass = loaderFound.definingClass,
            name = loaderFound.name,
            returnType = "V",
            parameters = listOf("Landroid/content/pm/ApplicationInfo;"),
        ).match(loaderFound).method

        val initializes = mutableListOf<Method>()
        classDefForEach { classDef ->
            classDef.methods.filterTo(initializes) {
                isLibraryInitialize(it, loader.definingClass)
            }
        }
        if (initializes.size != 1) {
            throw PatchException(
                "LibraryLoader.initialize must be unique: ${initializes.size} candidates"
            )
        }
        val initializeFound = initializes.single()
        val initialize: MutableMethod = Fingerprint(
            definingClass = initializeFound.definingClass,
            name = initializeFound.name,
            returnType = "V",
            parameters = emptyList(),
        ).match(initializeFound).method
        val instructions = initialize.implementation?.instructions?.toList()
            ?: throw PatchException("LibraryLoader.initialize has no implementation")

        // Convergence point after the init-check: first sget-object of the
        // CommandLine singleton after the init(String[]) call. Inserting
        // after the init call itself would be jumped over when the command
        // line was already initialized (branch target is this sget).
        val initCallIndex = instructions.indices.indexOfFirst { idx ->
            val ref = (instructions[idx] as? ReferenceInstruction)?.reference
                as? MethodReference
            instructions[idx].opcode == Opcode.INVOKE_STATIC &&
                ref?.definingClass == COMMAND_LINE && ref.returnType == "V" &&
                ref.parameterTypes.map(CharSequence::toString) ==
                listOf("[Ljava/lang/String;")
        }
        if (initCallIndex < 0) throw PatchException("CommandLine.init call not found")
        val insertIndex = (initCallIndex + 1 until instructions.size).firstOrNull { idx ->
            val ref = (instructions[idx] as? ReferenceInstruction)?.reference
                as? FieldReference
            instructions[idx].opcode == Opcode.SGET_OBJECT &&
                ref?.type == COMMAND_LINE
        } ?: throw PatchException("CommandLine singleton sget after init not found")

        // No-arg static call: no registers touched, safe at both points.
        // Runtime is Throwable-guarded and idempotent; the loader-entry
        // call no-ops if CommandLine is not initialized yet, the
        // initialize() call then applies in the guaranteed window.
        // 1.0.71 audit: insert AFTER the sget, not before it. The
        // already-initialized branch jumps straight to that sget, so
        // inserting before it (1.0.70 output dex verified) skipped
        // this hook on exactly that path. After the sget both paths
        // converge, still before monitor-enter/native handoff; the
        // no-arg call touches no registers (v0 singleton preserved).
        initialize.addInstructions(
            insertIndex + 1,
            "invoke-static {}, $RUNTIME->apply()V",
        )
        loader.addInstructions(
            0,
            "invoke-static {}, $RUNTIME->apply()V",
        )
        println(
            "[Experimental 2] Parallel downloading hooks: loader=" +
                "${loader.definingClass}->${loader.name}, initialize=" +
                "${initialize.definingClass}->${initialize.name} at ${insertIndex + 1}"
        )
    }
}
