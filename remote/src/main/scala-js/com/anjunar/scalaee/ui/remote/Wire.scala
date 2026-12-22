package com.anjunar.scalaee.ui.remote

import scala.scalajs.js
import scala.scalajs.js.annotation.JSGlobal

/** A message's arrays as the engine's JSON reader gives them; a number is a `Double`, a missing value `null`. */
private[remote] object Wire {
  type Values = js.Array[Any]

  def parse(text: String): Any      = js.JSON.parse(text)
  def isValues(value: Any): Boolean = value.isInstanceOf[js.Array[?]]
  def values(value: Any): Values    = value.asInstanceOf[js.Array[Any]]
}

/** The engine's `Map` itself: Scala's collections over it would make the player larger. */
@js.native
@JSGlobal("Map")
private class NativeMap[A] extends js.Object {
  def get(key: Int): js.UndefOr[A]     = js.native
  def set(key: Int, value: A): js.Any  = js.native
  def delete(key: Int): Boolean        = js.native
  val size: Int                        = js.native
  def forEach(each: js.Function1[A, Unit]): Unit = js.native
}

/** What has a number. */
private[remote] final class Numbered[A <: AnyRef] {
  private val entries = new NativeMap[A]

  def get(id: Int): A | Null = {
    val found = entries.get(id)
    if (js.isUndefined(found)) null else found.asInstanceOf[A]
  }
  def put(id: Int, value: A): Unit = { val _ = entries.set(id, value) }
  def remove(id: Int): Unit        = { val _ = entries.delete(id) }
  def size: Int                    = entries.size
  def foreach(each: A => Unit): Unit = entries.forEach(value => each(value))
}
