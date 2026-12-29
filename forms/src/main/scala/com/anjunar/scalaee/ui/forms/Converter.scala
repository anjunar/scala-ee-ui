package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.ui.i18n.{I18n, RuntimeMessage}

import java.time.format.DateTimeParseException
import java.time.{LocalDate, LocalDateTime, LocalTime}

/** How a model's value of type `M` is shown in a control that holds a `C`, and read back (2.0, 7.3). `toModel` answers
  * `Left` with a message when the control's value is no value of `M`: the model keeps what it had, the control shows
  * the message and is invalid (D6).
  *
  * The givens cover identity, the numeric types, `Option` of any type with a converter to text (empty text is `None`)
  * and the date and time types in ISO form, which is what an `<input type="date">` holds. A typed selector finds the
  * converter where the field is written, so a missing one is a compile error (D4).
  */
trait Converter[M, C]:
  def toControl(value: M): C
  def toModel(value: C): Either[RuntimeMessage, M]

object Converter extends LowPriorityConverters:

  def apply[M, C](to: M => C, from: C => Either[RuntimeMessage, M]): Converter[M, C] =
    new Converter[M, C]:
      def toControl(value: M): C                     = to(value)
      def toModel(value: C): Either[RuntimeMessage, M] = from(value)

  /** A converter to text whose reading throws `NumberFormatException` or `DateTimeParseException` on text that is no
    * value; blank text is no value either.
    */
  def text[M](message: RuntimeMessage)(show: M => String)(read: String => M): Converter[M, String] =
    apply(
      value => if value == null then "" else show(value),
      text =>
        val trimmed = if text == null then "" else text.trim
        if trimmed.isEmpty then Left(message)
        else
          try Right(read(trimmed))
          catch
            case _: NumberFormatException | _: DateTimeParseException => Left(message)
    )

  private val wholeNumber = I18n.literal("Enter a whole number")
  private val number      = I18n.literal("Enter a number")
  private val date        = I18n.literal("Enter a date")
  private val time        = I18n.literal("Enter a time")
  private val dateTime    = I18n.literal("Enter a date and a time")

  given int: Converter[Int, String]       = text[Int](wholeNumber)(_.toString)(_.toInt)
  given long: Converter[Long, String]     = text[Long](wholeNumber)(_.toString)(_.toLong)
  given short: Converter[Short, String]   = text[Short](wholeNumber)(_.toString)(_.toShort)
  given byte: Converter[Byte, String]     = text[Byte](wholeNumber)(_.toString)(_.toByte)
  given double: Converter[Double, String] = text[Double](number)(_.toString)(_.toDouble)
  given float: Converter[Float, String]   = text[Float](number)(_.toString)(_.toFloat)
  given bigInt: Converter[BigInt, String] = text[BigInt](wholeNumber)(_.toString)(BigInt(_))
  given bigDecimal: Converter[BigDecimal, String] =
    text[BigDecimal](number)(_.bigDecimal.toPlainString)(BigDecimal(_))

  given localDate: Converter[LocalDate, String]         = text[LocalDate](date)(_.toString)(LocalDate.parse)
  given localTime: Converter[LocalTime, String]         = text[LocalTime](time)(_.toString)(LocalTime.parse)
  given localDateTime: Converter[LocalDateTime, String] = text[LocalDateTime](dateTime)(_.toString)(LocalDateTime.parse)

  /** Empty text is `None`; any other text is read by `T`'s converter. */
  given option[T](using inner: Converter[T, String]): Converter[Option[T], String] =
    apply(
      value => if value == null then "" else value.fold("")(inner.toControl),
      text => if text == null || text.trim.isEmpty then Right(None) else inner.toModel(text).map(Some(_))
    )

  /** Whether `converter` is the identity, which a form binds as one bidirectional binding. */
  def isIdentity(converter: Converter[?, ?]): Boolean = converter eq Identity

  private object Identity extends Converter[Any, Any]:
    def toControl(value: Any): Any                       = value
    def toModel(value: Any): Either[RuntimeMessage, Any] = Right(value)

  private[forms] def identityInstance[T]: Converter[T, T] = Identity.asInstanceOf[Converter[T, T]]

  /** A value the model may lack, in a control of its type written by name: `None` shows as the control's empty value,
    * the one it was built with (`null` for a sub-form, empty text for a text field), and that value reads back as
    * `None`, blank text too.
    */
  private[forms] def optional[T](empty: T): Converter[Option[T], T] =
    apply(
      value => if value == null then empty else value.getOrElse(empty),
      shown =>
        val absent = shown == empty || shown == null || (shown match
          case text: String => text.trim.isEmpty
          case _            => false
        )
        Right(if absent then None else Some(shown))
    )

trait LowPriorityConverters:
  /** A control of the model's own type. */
  given identity[T]: Converter[T, T] = Converter.identityInstance[T]
