package com.anjunar.scalaee.ui.control

import com.anjunar.scalaee.ui.browser.{HostElement, HostView}
import com.anjunar.scalaee.ui.component.AbstractComponent

/** A component's element and what it measures, wherever its tree lives: in this browser, or on a server for another one
  * (16.8). None before the mount and for a virtual component; no measures in what a server renders once.
  */
private[control] object Hosts {

  def element(component: AbstractComponent | Null): Option[HostElement] =
    Option(component).flatMap(_.hostNodeOption).collect { case element: HostElement => element }

  def view(component: AbstractComponent | Null): Option[HostView] =
    element(component).flatMap(_.view)
}
