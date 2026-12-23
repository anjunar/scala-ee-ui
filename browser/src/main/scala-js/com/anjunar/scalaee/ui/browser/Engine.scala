package com.anjunar.scalaee.ui.browser

import com.anjunar.scalaee.property.Subscription
import com.anjunar.scalaee.ui.component.{AbstractComponent, UiDispatcher}
import org.scalajs.dom

import java.time.LocalDate
import scala.concurrent.ExecutionContext
import scala.concurrent.duration.FiniteDuration
import scala.scalajs.{js, LinkingInfo}

/** What the browser's modules ask of the engine they run on: a browser or Node.js here, a JVM in the source directory
  * `scala-jvm` (12.5). Everything else in these modules is the same code on both; what touches the DOM runs in a browser
  * only, on Node.js as on the JVM.
  */
private[ui] object Engine {

  /** The dispatcher of a new tree: one for all, the event loop. */
  def dispatcher(): UiDispatcher = EventLoopDispatcher

  /** Where code in the current turn continues, if no component says so: a list that is made without one. */
  def executionContext: ExecutionContext = ExecutionContext.global

  /** Where `component`'s tree continues a future, for which the application chose a context. There is one thread, so any
    * context is on it.
    */
  def continuing(component: AbstractComponent, chosen: ExecutionContext): ExecutionContext = chosen

  /** Runs `task` once after `delay`, outside every tree; closing the subscription cancels it. */
  def after(delay: FiniteDuration)(task: => Unit): Subscription = EventLoopDispatcher.schedule(delay)(task)

  def error(message: String, cause: Throwable): Unit   = dom.console.error(s"$message $cause")
  def warning(message: String): Unit                   = dom.console.warn(message)

  def hasWindow: Boolean       = js.typeOf(js.Dynamic.global.selectDynamic("window")) != "undefined"
  def developmentMode: Boolean = LinkingInfo.developmentMode

  /** Whether a property's value is JavaScript's `undefined`. */
  def isUndefined(value: Any): Boolean = js.isUndefined(value)

  def encodeUriComponent(value: String): String = js.URIUtils.encodeURIComponent(value)

  /** Throws on an escape that is none. */
  def decodeUriComponent(value: String): String = js.URIUtils.decodeURIComponent(value)

  /** A number as JavaScript writes it: `100`, not `100.0`, and an exponent only from 1e21 on and below 1e-6. */
  def number(value: Double): String = value.toString

  /** `value.toString` as it is in the browser, where a whole `Double` has no point. */
  def text(value: Any): String = value.toString

  /** Today where the engine runs. java.time's own clock would need a time-zone database. */
  def today(): LocalDate = {
    val now = new js.Date()
    LocalDate.of(now.getFullYear().toInt, now.getMonth().toInt + 1, now.getDate().toInt)
  }

  /** A value of the browser's as JSON, empty for one that has none, such as an element. */
  def toJson(value: Any): String =
    try js.JSON.stringify(value.asInstanceOf[js.Any]).asInstanceOf[Any] match {
      case json: String => json
      case _            => ""
    } catch { case _: js.JavaScriptException => "" }

  /** `json` with objects as `Map`, arrays as `Vector`, and its strings, numbers, booleans and `null` as they are. */
  def parseJson(json: String): Any = {
    def value(node: Any): Any =
      if (js.Array.isArray(node.asInstanceOf[js.Any])) node.asInstanceOf[js.Array[Any]].toVector.map(value)
      else if (node != null && js.typeOf(node.asInstanceOf[js.Any]) == "object")
        node.asInstanceOf[js.Dictionary[Any]].toSeq.map((name, member) => name -> value(member)).to(scala.collection.immutable.ListMap)
      else node
    value(js.JSON.parse(json))
  }
}
