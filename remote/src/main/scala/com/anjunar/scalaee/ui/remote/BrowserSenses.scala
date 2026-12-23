package com.anjunar.scalaee.ui.remote

import com.anjunar.scalaee.property.Subscription
import com.anjunar.scalaee.ui.browser.{AnchorPlace, DomNodes, HostElement, Watch}
import org.scalajs.dom

import scala.scalajs.js

/** Looks after what a page watches (ARCHITECTURE 16.7), and says to `tell` what comes of it: the number of the watch, the
  * numbers that its kind has, and whether the page has to hear of it even if there is something newer.
  *
  * @param knows
  *   whether the page knew the last that was told of this watch when it answered this message
  */
private[remote] final class BrowserSenses(tell: (Int, js.Array[Double], Boolean) => Unit, knows: (Int, Int) => Boolean)
    extends Player.Senses {
  import Gesture.exact

  /** What the user moves by hand, and the number of the watch. */
  private var gestures  = List.empty[(Int, Gesture)]
  private var viewports = List.empty[(HostElement, RowViewport)]

  def watch(number: Int, kind: Int, nodes: List[HostElement], numbers: List[Double]): Subscription = {
    val node = nodes.head
    kind match {
      case Watch.Size =>
        node.onSize(size => tell(number, js.Array(exact(size.width), exact(size.height), exact(size.innerWidth), exact(size.innerHeight)), false))
      case Watch.Viewport =>
        val viewport = new RowViewport(element(node), element(nodes(1)), tell(number, _, false))
        viewports ::= (node, viewport)
        Subscription.onClose {
          viewports = viewports.filter(!_._2.eq(viewport))
          viewport.close()
        }
      case Watch.Visible      => node.onVisible(isVisible => tell(number, js.Array(if (isVisible) 1.0 else 0.0), false))
      case Watch.NaturalWidth =>
        tell(number, js.Array(NaturalWidth.of(element(node), numbers.head.toInt)), true)
        Subscription.empty
      case Watch.Anchor =>
        var last = -1.0
        AnchorPlace.of(numbers).follow(element(node), element(nodes(1))) { width =>
          if (width != last) { last = width; tell(number, js.Array(exact(width)), false) }
        }
      case Watch.Columns => begin(number, new ColumnGestures(element(node), element(nodes(1)), tell(number, _, _)))
      case Watch.Window  => begin(number, new WindowGestures(element(node), numbers, tell(number, _, _)))
      case other         => throw new IllegalStateException(s"There is nothing to watch of the kind $other.")
    }
  }

  private def begin(number: Int, gesture: Gesture): Subscription = {
    gestures ::= (number, gesture)
    Subscription.onClose {
      gestures = gestures.filter(!_._2.eq(gesture))
      gesture.close()
    }
  }

  override def accepts(node: HostElement, style: String, answer: Int): Boolean =
    gestures.isEmpty || {
      val element = DomNodes.raw(node).asInstanceOf[dom.Element]
      !gestures.exists((number, gesture) => gesture.moves(element, style) || gesture.tells(element, style) && !knows(number, answer))
    }

  override def scrollTo(node: HostElement, top: Double): Boolean = viewports.exists((viewport, rows) => (viewport eq node) && rows.scrollTo(top))

  private def element(node: HostElement): dom.html.Element = DomNodes.raw(node).asInstanceOf[dom.html.Element]
}
