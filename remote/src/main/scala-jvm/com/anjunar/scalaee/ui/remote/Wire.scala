package com.anjunar.scalaee.ui.remote

import com.anjunar.scalaee.ui.browser.Engine

/** A message's arrays as the JSON reader of the browser module gives them; a number is a `Double`. */
private[remote] object Wire {
  type Values = Vector[Any]

  def parse(text: String): Any      = Engine.parseJson(text)
  def isValues(value: Any): Boolean = value.isInstanceOf[Vector[?]]
  def values(value: Any): Values    = value.asInstanceOf[Vector[Any]]
}

/** What has a number. */
private[remote] final class Numbered[A <: AnyRef] {
  private val entries = new java.util.HashMap[Integer, A]()

  def get(id: Int): A | Null       = entries.get(id)
  def put(id: Int, value: A): Unit = { val _ = entries.put(id, value) }
  def remove(id: Int): Unit        = { val _ = entries.remove(id) }
  def size: Int                    = entries.size
  def foreach(each: A => Unit): Unit = entries.values.forEach(value => each(value))
}
