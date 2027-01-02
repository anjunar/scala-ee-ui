package com.anjunar.scalaee.ui.chart

import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.html.{ElementComponent, TextComponent}

import scala.collection.mutable

/** An element that shows a part of a chart's scene, and writes of the next one what differs. */
private[ui] trait PartElement[P] extends ElementComponent:
  def show(part: P): Unit

/** Elements below `parent` that follow a list of parts: one for each, in their order, behind the first `offset` children.
  * An element stays with its part's key, so that a window that moves along a row of values loses one at its start, gets
  * one at its end and leaves the others as they are.
  *
  * `foreach` does the same for an application. It holds a place, an index and a holder for each element; a chart's list is
  * all there is in its parent, and every part is new at once.
  */
private[ui] final class PartList[P <: Part](parent: ElementComponent, offset: Int = 0)(make: P => PartElement[P]):
  private var shown: Vector[P] = Vector.empty

  private def element(index: Int): PartElement[P] = parent._children(offset + index).asInstanceOf[PartElement[P]]

  def show(next: Vector[P]): Unit =
    val before = shown
    shown = next
    if before.isEmpty then next.foreach(part => Runtime.mount(make(part), parent))
    else if isSameOrder(before, next) then
      var index = 0
      while index < next.length do
        if next(index) ne before(index) then element(index).show(next(index))
        index += 1
    else rearrange(before, next)

  private def isSameOrder(before: Vector[P], next: Vector[P]): Boolean =
    before.length == next.length && before.indices.forall(index => before(index).key == next(index).key)

  private def rearrange(before: Vector[P], next: Vector[P]): Unit =
    val wanted = mutable.HashSet.from(next.iterator.map(_.key))
    val kept   = mutable.HashMap.empty[String, PartElement[P]]
    var last   = before.length
    while last > 0 do
      last -= 1
      val found = element(last)
      if wanted(before(last).key) then kept(before(last).key) = found else Runtime.unmount(found)
    next.indices.foreach { index =>
      val part = next(index)
      kept.get(part.key) match
        case Some(found) => found.show(part)
        case None        =>
          val added = make(part)
          Runtime.mount(added, parent, Math.min(offset + index, parent._children.length))
          kept(part.key) = added
    }
    if next.indices.exists(index => element(index) ne kept(next(index).key)) then
      Runtime.reorderChildren(parent, parent.children.take(offset) ++ next.map(part => kept(part.key)))

/** Goes through the parts of an element that are there or not, in their order, and mounts each where it belongs. */
private[ui] final class PartWalk(parent: AbstractComponent, private var index: Int = 0):

  /** What stands here from now on: `current`, one that is made, or nothing. */
  def part[C <: AbstractComponent](current: C | Null, isWanted: Boolean)(make: => C): C | Null =
    if isWanted then
      val here: C = if current != null then current.asInstanceOf[C] else Runtime.mount[C](make, parent, index)
      index += 1
      here
    else
      if current != null then Runtime.unmount(current)
      null

  /** The same for an element with a text, which is there as long as the text is not empty. */
  def text(current: TextPart | Null, text: String)(make: String => TextPart): TextPart | Null =
    if current != null && text.nonEmpty then current.show(text)
    part(current, text.nonEmpty)(make(text))

/** An element with a class and a text. */
private[ui] final class TextPart(val tagName: String, className: String, private var shown: String) extends PartElement[String]:
  private var node: TextComponent | Null = null

  override def compose(): Unit =
    addClass(className)
    node = Runtime.mount(new TextComponent(shown), this)

  def show(text: String): Unit =
    if text != shown then
      shown = text
      node.nn.setText(text)

/** One text of an axis. */
private[ui] final class TickElement(private var shown: TickPart) extends PartElement[TickPart]:
  val tagName                            = "span"
  private var node: TextComponent | Null = null

  override def compose(): Unit =
    setClasses(TickElement.classes(shown.side))
    node = Runtime.mount(new TextComponent(shown.text), this)

  def show(part: TickPart): Unit =
    if part.side != shown.side then setClasses(TickElement.classes(part.side))
    if part.text != shown.text then node.nn.setText(part.text)
    shown = part

private[ui] object TickElement:
  private val middle = List("ui-chart-tick")
  private val start  = List("ui-chart-tick", "ui-chart-tick--start")
  private val end    = List("ui-chart-tick", "ui-chart-tick--end")

  private def classes(side: Side): List[String] = side match
    case Side.Start  => start
    case Side.Middle => middle
    case Side.End    => end
