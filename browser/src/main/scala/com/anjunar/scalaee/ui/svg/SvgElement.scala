package com.anjunar.scalaee.ui.svg

import com.anjunar.scalaee.ui.html.ElementComponent

/** An element of SVG (12.1). It is an element of the browser like one of HTML, with the same members: a class, styles,
  * events, and its attributes through `setAttribute`, which writes the name as it is given (`viewBox`, `d`).
  *
  * The one difference is where its node comes from. A server writes its name into the markup, and the browser's parser
  * knows by the `<svg>` around it that it is SVG's; a node that is made in the browser has to be made in SVG's namespace,
  * and the component says so.
  *
  * An element that has no class here is one of an application's own:
  * {{{
  * final class Polygon extends SvgElement { val tagName = "polygon" }
  * }}}
  */
abstract class SvgElement extends ElementComponent {
  override private[ui] final def isSvg: Boolean = true
}
