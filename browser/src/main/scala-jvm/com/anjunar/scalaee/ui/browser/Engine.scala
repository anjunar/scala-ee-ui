package com.anjunar.scalaee.ui.browser

import com.anjunar.scalaee.property.Subscription
import com.anjunar.scalaee.ui.component.{AbstractComponent, UiDispatcher}

import java.nio.charset.StandardCharsets.UTF_8
import java.nio.charset.{CodingErrorAction, MalformedInputException}
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import scala.concurrent.ExecutionContext
import scala.concurrent.duration.FiniteDuration

/** What the browser's modules ask of the engine they run on (12.5): a JVM here, which renders pages for a server. The
  * browser's own types are on its class path, so that one source serves both, and calling one of them throws, as on
  * Node.js, where there is no DOM either.
  */
private[ui] object Engine {

  /** The dispatcher of a new tree: one of its own, or that of the turn it is made in, since a tree that another one's
    * component mounts, an editor's document in its page, is changed from there.
    */
  def dispatcher(): UiDispatcher = TurnDispatcher.current.getOrElse(new TurnDispatcher)

  /** Where code in the current turn continues, if no component says so: in the turns of the tree it runs for. */
  def executionContext: ExecutionContext =
    TurnDispatcher.current.fold(ExecutionContext.global)(_.executionContext)

  /** Where `component`'s tree continues a future, for which the application chose a context: there, if that is in a turn
    * of the tree, as a context that runs its work at once may be, and in its next turn otherwise. It never waits for the
    * turn: two trees that wait for each other's futures would wait for ever.
    */
  def continuing(component: AbstractComponent, chosen: ExecutionContext): ExecutionContext = {
    val dispatcher = component.environment.dispatcher
    new ExecutionContext {
      def execute(runnable: Runnable): Unit =
        chosen.execute(() => if (dispatcher.isUiThread) runnable.run() else dispatcher.execute(() => runnable.run()))
      def reportFailure(cause: Throwable): Unit = chosen.reportFailure(cause)
    }
  }

  /** Runs `task` once after `delay`, outside every tree; closing the subscription cancels it. */
  def after(delay: FiniteDuration)(task: => Unit): Subscription = {
    val timer = TurnDispatcher.timers.schedule(
      (() => { val _ = Thread.startVirtualThread(() => task) }): Runnable,
      delay.toNanos,
      TimeUnit.NANOSECONDS
    )
    Subscription.onClose { val _ = timer.cancel(false) }
  }

  private val log = System.getLogger("com.anjunar.scalaee.ui")

  def error(message: String, cause: Throwable): Unit = log.log(System.Logger.Level.ERROR, message, cause)
  def warning(message: String): Unit                 = log.log(System.Logger.Level.WARNING, message)

  def hasWindow: Boolean       = false
  def developmentMode: Boolean = false

  def isUndefined(value: Any): Boolean = false

  /** There is no browser here that would have one. */
  def toJson(value: Any): String = ""

  /** The bytes JavaScript's `encodeURIComponent` leaves as they are. */
  private def isUnreserved(byte: Byte): Boolean = {
    val char = byte.toChar
    char >= 'a' && char <= 'z' || char >= 'A' && char <= 'Z' || char >= '0' && char <= '9' || "-_.!~*'()".indexOf(char) >= 0
  }

  def encodeUriComponent(value: String): String = {
    val bytes = value.getBytes(UTF_8)
    if (bytes.forall(isUnreserved)) value
    else {
      val out = new java.lang.StringBuilder(bytes.length + 16)
      bytes.foreach { byte =>
        if (isUnreserved(byte)) out.append(byte.toChar)
        else out.append('%').append(hex(byte >> 4)).append(hex(byte))
      }
      out.toString
    }
  }

  private def hex(value: Int): Char = Character.toUpperCase(Character.forDigit(value & 15, 16))

  /** Throws on an escape that is none. */
  def decodeUriComponent(value: String): String =
    if (value.indexOf('%') < 0) value
    else {
      val out   = new java.io.ByteArrayOutputStream(value.length)
      var index = 0
      while (index < value.length) {
        if (value.charAt(index) == '%') {
          val high = if (index + 2 < value.length) Character.digit(value.charAt(index + 1), 16) else -1
          val low  = if (index + 2 < value.length) Character.digit(value.charAt(index + 2), 16) else -1
          if (high < 0 || low < 0) throw new IllegalArgumentException(s"URI malformed: $value")
          out.write(high << 4 | low)
          index += 3
        } else {
          val next = value.indexOf('%', index)
          val end  = if (next < 0) value.length else next
          out.writeBytes(value.substring(index, end).getBytes(UTF_8))
          index = end
        }
      }
      try
        UTF_8.newDecoder
          .onMalformedInput(CodingErrorAction.REPORT)
          .onUnmappableCharacter(CodingErrorAction.REPORT)
          .decode(java.nio.ByteBuffer.wrap(out.toByteArray))
          .toString
      catch { case _: MalformedInputException => throw new IllegalArgumentException(s"URI malformed: $value") }
    }

  /** A number as JavaScript writes it: `100`, not `100.0`, and an exponent only from 1e21 on and below 1e-6. */
  def number(value: Double): String =
    if (value.isNaN || value.isInfinite) value.toString
    else if (value == 0) "0"
    else {
      // The shortest digits that name the number, as in JavaScript, and where its point stands among them.
      val decimal = new java.math.BigDecimal(value.abs.toString).stripTrailingZeros
      val digits  = decimal.unscaledValue.toString
      val point   = digits.length - decimal.scale
      val text    =
        if (point > 21 || point <= -6) {
          val exponent = point - 1
          val fraction = if (digits.length == 1) "" else s".${digits.substring(1)}"
          s"${digits.charAt(0)}${fraction}e${if (exponent > 0) "+" else ""}$exponent"
        } else if (point <= 0) s"0.${"0" * -point}$digits"
        else if (point >= digits.length) digits + "0" * (point - digits.length)
        else s"${digits.substring(0, point)}.${digits.substring(point)}"
      if (value < 0) s"-$text" else text
    }

  /** `value.toString` as it is in the browser, where a whole `Double` has no point, so that a page that is rendered here
    * and hydrated there shows the same.
    */
  def text(value: Any): String = value match {
    case number: Double => Engine.number(number)
    case number: Float  => Engine.number(number.toDouble)
    case other          => other.toString
  }

  def today(): LocalDate = LocalDate.now()

  /** `json` with objects as `Map`, arrays as `Vector`, and its strings, numbers, booleans and `null` as they are. */
  def parseJson(json: String): Any = new JsonReader(json).read()
}
