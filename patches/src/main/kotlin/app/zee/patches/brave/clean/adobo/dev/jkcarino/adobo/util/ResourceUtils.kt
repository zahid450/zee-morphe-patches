// Ported for Zahid Brave Patches from jkennethcarino/adobo (GPL-3.0). Original authors retain copyright.
package zahid.adobo.util

import app.morphe.patcher.xml.ResourceXml
import app.morphe.patcher.xml.XmlElement

/**
 * Returns the first element in the [ResourceXml] with the specified tag name.
 */
operator fun ResourceXml.get(tagName: String): XmlElement = elements(tagName).first()

/**
 * Returns the value of the specified attribute of the [XmlElement].
 */
operator fun XmlElement.get(attrName: String): String = attribute(attrName)!!

/**
 * Sets the value of the specified attribute of the [XmlElement].
 */
operator fun XmlElement.set(
    attrName: String,
    attrValue: String,
): Unit = setAttribute(attrName, attrValue)
