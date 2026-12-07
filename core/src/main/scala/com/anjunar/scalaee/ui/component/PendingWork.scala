package com.anjunar.scalaee.ui.component

import scala.concurrent.Future

/** Work a render waits for (12.3): a server render before it serializes, a hydration before it completes. A root host
  * that waits implements it (the browser's render roots, with their futures); a component finds it through its root, so
  * that a neutral module can register a call without naming a platform's render (6.6; UI5, D4).
  */
trait PendingWork:
  def await(task: Future[Unit]): Unit

object PendingWork:

  /** The pending work of `component`'s render, if its root's host waits for any. */
  def of(component: AbstractComponent): Option[PendingWork] =
    var current = component
    while current._parent != null do current = current._parent.nn
    current._rootHost match
      case work: PendingWork => Some(work)
      case _                 => None
