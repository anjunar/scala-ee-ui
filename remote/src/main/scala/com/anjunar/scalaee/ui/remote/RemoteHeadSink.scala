package com.anjunar.scalaee.ui.remote

import com.anjunar.scalaee.ui.browser.HostElement
import com.anjunar.scalaee.ui.html.{HeadEntry, HeadSink}

import scala.collection.mutable

/** Writes the document head into the mirror. An entry keeps its element for as long as it is there: a title that changes
  * is the change of a text, and a script that stays is not run again.
  */
private final class RemoteHeadSink(head: RemoteElement, html: Option[HostElement]) extends HeadSink {
  private final class Shown(val entry: HeadEntry, val element: HostElement)

  private var shown         = mutable.LinkedHashMap.empty[String, Shown]
  private val ownAttributes = mutable.LinkedHashSet.empty[String]

  def update(entries: Seq[HeadEntry], htmlAttributes: Seq[(String, String)]): Unit = {
    val next = mutable.LinkedHashMap.empty[String, Shown]
    entries.foreach { entry =>
      val known   = shown.get(entry.key).filter(_.entry.tagName == entry.tagName)
      val element = known.fold(head.newElement(entry.tagName))(_.element)
      if (known.forall(_.entry != entry)) write(element, known.map(_.entry), entry)
      next(entry.key) = new Shown(entry, element)
    }
    shown.valuesIterator.foreach(old => if (!next.get(old.entry.key).exists(_.element eq old.element)) head.removeChild(old.element))
    // From the end, as an element goes before the one that follows it; what is in its place already stays there.
    next.valuesIterator.toVector.reverseIterator.foldLeft(Option.empty[HostElement]) { (following, current) =>
      head.insertBefore(current.element, following)
      Some(current.element)
    }
    shown = next

    html.foreach { element =>
      val names = htmlAttributes.map(_._1).toSet
      ownAttributes.filterNot(names).foreach(element.removeAttribute)
      ownAttributes.clear()
      htmlAttributes.foreach { case (name, value) =>
        element.setAttribute(name, value)
        ownAttributes += name
      }
    }
  }

  private def write(element: HostElement, before: Option[HeadEntry], entry: HeadEntry): Unit = {
    element.setAttribute(HeadSink.Marker, entry.key)
    val names = entry.attributes.map(_._1).toSet
    before.foreach(_.attributes.foreach { case (name, _) => if (!names(name)) element.removeAttribute(name) })
    entry.attributes.foreach { case (name, value) => element.setAttribute(name, value) }
    if (before.flatMap(_.text) != entry.text) {
      element.clearChildren()
      entry.text.foreach(text => element.insertBefore(element.newText(text), None))
    }
  }
}
