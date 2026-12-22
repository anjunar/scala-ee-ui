package com.anjunar.scalaee.ui.browser

/** What an element that is shown measures and how far it is scrolled, in pixels (16.8). The virtual lists read it.
  *
  * In the browser these are the element's own numbers at the moment. Where the tree lives on a server they are what its
  * browser told last, 0 before; what is not told is not known: a component asks for the sizes with `HostElement.onResize`
  * and for the positions with a listener for `scroll`.
  */
private[ui] trait HostView {

  /** The room for the content, without scroll bars and borders. */
  def clientWidth: Double
  def clientHeight: Double

  /** The height with borders, in whole pixels, and what it is exactly. */
  def offsetHeight: Double
  def exactHeight: Double

  def scrollTop: Double
  def scrollTop_=(value: Double): Unit
  def scrollLeft: Double
  def scrollLeft_=(value: Double): Unit

  /** Keeps what is seen where it is after something above it has become higher by `change`: scrolls to `position`, or by
    * `change` from where the user is by now.
    */
  def keepPlace(position: Double, change: Double): Unit
}

private[ui] object HostView {

  /** The CSS variable of `HostElement.tellScrollLeft`, in pixels. */
  final val ScrollLeft = "--ui-scroll-left"
}
