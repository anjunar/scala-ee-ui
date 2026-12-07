package com.anjunar.scalaee.ui.control

import com.anjunar.scalaee.ui.browser.DomNodes
import com.anjunar.scalaee.ui.component.AbstractComponent
import org.scalajs.dom

/** A component's DOM element in a browser render; none on a server, before the mount and for a virtual component.
  * 1.1.7's controls read it as `host.asInstanceOf[DomHostElement].node`; the host belongs to the browser module now,
  * and [[DomNodes]] is its explicit interop (UI2).
  */
private[control] object DomElements {

  def element(component: AbstractComponent | Null): Option[dom.Element] =
    Option(component).flatMap(_.hostNodeOption).flatMap(DomNodes.option).collect { case element: dom.Element =>
      element
    }

  def htmlElement(component: AbstractComponent | Null): Option[dom.html.Element] =
    element(component).collect { case element: dom.html.Element => element }
}
