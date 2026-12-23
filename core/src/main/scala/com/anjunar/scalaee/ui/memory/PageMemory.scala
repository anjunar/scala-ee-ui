package com.anjunar.scalaee.ui.memory

import com.anjunar.scalaee.property.{Property, Subscription}
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.context.Context

import scala.collection.mutable

/** What a page takes over from itself when it is built again (12.9): what the user entered and has not saved, and what
  * the application names with [[remembered]]. A page that a server runs ends when the server stops, when its browser has
  * hidden it for long and when the user reloads it; what is kept here is what the next one begins with.
  *
  * Who runs the page provides one in its root (`PageMemory.context`), keeps [[state]] outside of the page, and gives it
  * to the page that follows. A tree without one remembers nothing, and everything here works as if nothing had been kept.
  *
  * An entry has a name, which should be the only one of its kind in the page. A name that several components use at the
  * same time counts them in the order in which they are mounted.
  *
  * It belongs to the UI thread of its page.
  *
  * @param before what the page before had, as its [[state]] gave it
  * @param told   whether the user is told what came back: after a reload, and not where the page never left the screen
  */
final class PageMemory(before: Seq[(String, String)] = Nil, val told: Boolean = true) {

  private val waiting = mutable.LinkedHashMap.from(before)
  private val entries = mutable.LinkedHashMap.empty[String, PageMemory.Entry]

  /** Keeps `values` under `name` for as long as `component` is mounted; they are asked for whenever [[state]] is. */
  def entry(name: String, values: () => Seq[String])(using component: AbstractComponent): PageMemory.Entry = {
    var count = 1
    while (entries.contains(PageMemory.key(name, count))) count += 1
    val key   = PageMemory.key(name, count)
    val entry = new PageMemory.Entry(this, name, key, values)
    entries.put(key, entry)
    val _ = component.own(Subscription.onClose(entries.remove(key)))
    entry
  }

  /** What the page would lose if it ended now: what its components have, and what nobody has asked for yet. */
  def state: Seq[(String, String)] = {
    val all = mutable.LinkedHashMap.empty[String, String]
    entries.valuesIterator.foreach { entry =>
      entry.values().zipWithIndex.foreach { (value, index) => all.put(PageMemory.part(entry.key, index), value) }
    }
    waiting.foreach((key, value) => put(key, value, all))
    all.toSeq
  }

  /** Behind what is in its place already: of a component that did not want it. */
  private def put(key: String, value: String, all: mutable.Map[String, String]): Unit = {
    var free = key
    var part = 1
    while (all.contains(free)) {
      free = PageMemory.part(PageMemory.wholeOf(key), part)
      part += 1
    }
    all.put(free, value)
  }

  /** The names of what the page before had and nobody has asked for: a form in a window that is not open yet. */
  def unclaimed: Seq[String] = waiting.keysIterator.map(PageMemory.nameOf).toSeq.distinct

  /** Drops what nobody has asked for: the user went elsewhere. */
  def forget(): Unit = waiting.clear()

  private def candidates(entry: PageMemory.Entry): Seq[String] = {
    val own = waiting.keysIterator.filter(key => PageMemory.wholeOf(key) == entry.key).toVector
    own ++ waiting.keysIterator.filter(key => !own.contains(key) && PageMemory.nameOf(key) == entry.name)
  }
}

object PageMemory {

  /** Where a page's root provides its memory. */
  val context: Context[PageMemory] = Context.create[PageMemory]("PageMemory")

  /** A name in a [[PageMemory]] that a mounted component has. */
  final class Entry private[memory] (
      memory: PageMemory,
      private[memory] val name: String,
      private[memory] val key: String,
      private[memory] val values: () => Seq[String]
  ) {

    /** What the page before had in this place, once. */
    def take(): Option[String] = memory.waiting.remove(key)

    /** Shows `mine` everything that the page before had under this name, what was in this place first. What it answers
      * `true` for is gone from the memory: it belongs to this component now.
      */
    def takeEach(mine: String => Boolean): Unit =
      memory.candidates(this).foreach { key =>
        if (memory.waiting.get(key).exists(mine)) { val _ = memory.waiting.remove(key) }
      }

    /** Puts something taken back: it is for another component of this name, or for this one later. */
    def giveBack(value: String): Unit = memory.put(key, value, memory.waiting)
  }

  // Characters that no name has: the count of components with one name, and the parts of what one of them has.
  private val Count = '\u0001'
  private val Part  = '\u0002'

  private def key(name: String, count: Int): String  = if (count == 1) name else s"$name$Count$count"
  private def part(key: String, index: Int): String  = if (index == 0) key else s"$key$Part$index"
  private def wholeOf(key: String): String           = before(key, Part)
  private def nameOf(key: String): String            = before(wholeOf(key), Count)

  private def before(text: String, mark: Char): String = {
    val end = text.indexOf(mark)
    if (end < 0) text else text.substring(0, end)
  }
}

/** A value that outlives its page: which tab is open, what is in the search field, how far a wizard has come.
  *
  * {{{
  * val tab = remembered("customer.tab", Tab.Contacts)
  * }}}
  *
  * It is an ordinary property that begins with `initial`; in a page that is built again, it begins with what it had. In a
  * tree without a [[PageMemory]] it is nothing but the property. The name should say what the value belongs to
  * (`s"open.${item.id}"` in a list), as it is the only way from the one page to the next.
  *
  * What the address can say belongs into the address: a link to it finds it, too.
  */
def remembered[T](name: String, initial: T)(using component: AbstractComponent, written: Remembered[T]): Property[T] =
  PageMemory.context.inject match {
    case None => Property(initial)
    case Some(memory) =>
      val value = Property(initial)
      // What it begins with needs no place in the memory.
      val entry = memory.entry(name, () => if (value.get == initial) Nil else Seq(written.write(value.get)))
      entry.take().flatMap(written.read).foreach(value.set)
      value
  }
