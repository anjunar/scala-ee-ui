package com.anjunar.scalaee.ui.component

/** The components below one component, in order. A page on a server is held for as long as its browser shows it, and most
  * components have no child or one: the list has no array until it has a child, and grows from there. What goes in or out
  * moves the shorter side, so that a long list loses its first row as cheaply as its last.
  */
private[ui] final class Children:
  private var elements: Array[AbstractComponent] = Children.Nothing
  private var start                              = 0
  private var size                               = 0

  def length: Int                          = size
  def isEmpty: Boolean                     = size == 0
  def apply(index: Int): AbstractComponent =
    if index < 0 || index >= size then throw new IndexOutOfBoundsException(s"$index of $size children")
    elements(start + index)
  def last: AbstractComponent = apply(size - 1)

  def insert(index: Int, component: AbstractComponent): Unit =
    if index < 0 || index > size then throw new IndexOutOfBoundsException(s"$index of $size children")
    if start > 0 && index < size - index then
      System.arraycopy(elements, start, elements, start - 1, index)
      start -= 1
    else
      if start + size == elements.length then makeRoom()
      System.arraycopy(elements, start + index, elements, start + index + 1, size - index)
    elements(start + index) = component
    size += 1

  /** Room at the end: a list that lost as many at the front goes there, any other one grows. */
  private def makeRoom(): Unit =
    val from = elements
    if start == 0 || start < size then elements = new Array[AbstractComponent](if size == 0 then 1 else if size < 4 then 4 else size * 2)
    System.arraycopy(from, start, elements, 0, size)
    if from eq elements then java.util.Arrays.fill(elements.asInstanceOf[Array[AnyRef]], size, start + size, null)
    start = 0

  def remove(index: Int): Unit =
    if index < 0 || index >= size then throw new IndexOutOfBoundsException(s"$index of $size children")
    size -= 1
    if index < size - index then
      System.arraycopy(elements, start, elements, start + 1, index)
      elements(start) = null.asInstanceOf[AbstractComponent]
      start += 1
    else
      System.arraycopy(elements, start + index + 1, elements, start + index, size - index)
      elements(start + size) = null.asInstanceOf[AbstractComponent]
    if size == 0 then clear()

  def clear(): Unit =
    elements = Children.Nothing
    start = 0
    size = 0

  /** Puts `components`, which are the same ones in another order, in the place of what is here. */
  def reorder(components: Int => AbstractComponent): Unit =
    val ordered = new Array[AbstractComponent](size)
    var index   = 0
    while index < size do
      ordered(index) = components(index)
      index += 1
    elements = ordered
    start = 0

  def indexOf(component: AbstractComponent): Int =
    var index = 0
    while index < size && !(elements(start + index) eq component) do index += 1
    if index == size then -1 else index

  /** A caller that changes the list while it goes through it sees what is in it then. */
  def foreach(use: AbstractComponent => Unit): Unit =
    var index = 0
    while index < size do
      use(elements(start + index))
      index += 1

  def iterator: Iterator[AbstractComponent] = Iterator.range(0, size).map(apply)

  def toVector: Vector[AbstractComponent] =
    if size == 0 then Vector.empty
    else
      val all = Vector.newBuilder[AbstractComponent]
      foreach(all += _)
      all.result()

private object Children:
  private val Nothing = new Array[AbstractComponent](0)
