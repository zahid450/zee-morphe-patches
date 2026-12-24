// Ported for Zahid Brave Patches from jkennethcarino/adobo (GPL-3.0). Original authors retain copyright.
package zahid.adobo.util

/**
 * Converts a nullable Boolean to its Dex hex string representation.
 *
 * @receiver Boolean? The nullable boolean value to convert.
 * @return "0x1" if true, "0x0" if false or null.
 */
internal fun Boolean?.toHexString(): String =
    if (this == true) "0x1" else "0x0"
