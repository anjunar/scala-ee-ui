package com.anjunar.scalaee.ui.forms.validators

import java.time.{Instant, LocalDate, LocalDateTime, OffsetDateTime, ZonedDateTime}
import java.util
import com.anjunar.scalaee.ui.i18n.{RuntimeMessage, i18n}
import scala.scalajs.js
import scala.util.Try
import scala.util.matching.Regex
import scala.Null

final case class NotNullValidator[V](message: String | Null = null) extends MessageValidator[V] {
  override protected def defaultMessage: RuntimeMessage = i18n"Must not be null"

  def validate(value: V): Option[String] = Option.when(value == null)(resolvedMessage)
}
