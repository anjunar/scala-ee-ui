package com.anjunar.scalaee.ui.i18n

// The messages and catalogues of scala-jfx (and of scalajs-ui, whose model is the same), unchanged but for the package
// (ARCHITECTURE 9.1).

final case class I18nLocale(code: String) {
  require(code != null && code.nonEmpty, "Locale code must not be empty.")

  def parent: Option[I18nLocale] =
    code.lastIndexOf('-') match {
      case index if index > 0 => Some(I18nLocale(code.substring(0, index)))
      case _                  => None
    }
}

object I18nLocale {
  val En: I18nLocale = I18nLocale("en")
  val De: I18nLocale = I18nLocale("de")
}

final case class LocaleFallback(primary: I18nLocale, defaultLocale: I18nLocale = I18nLocale.En) {
  def chain: Vector[I18nLocale] = {
    val parents =
      Iterator.iterate(primary.parent)(_.flatMap(_.parent)).takeWhile(_.isDefined).flatten
    (Iterator.single(primary) ++ parents ++ Iterator.single(defaultLocale)).toVector.distinct
  }
}

final case class MessageContext(value: String) extends AnyVal
final case class MessageFingerprint(value: String) extends AnyVal
/** Where a message is written, for whoever looks for it: the name of the source file, without its path. */
final case class MessageSourcePosition(file: String, line: Int, column: Int)
final case class LocalizedPattern(value: String) extends AnyVal
final case class MessageArg(name: String, value: Any)
final case class NamedPlaceholder(name: String, value: Any)
final case class StaleSource(source: String, fingerprint: MessageFingerprint)

enum MessageState {
  case Current
  case NeedsReview(reason: String)
  case Obsolete
}

final case class MessageKey(
    source: String,
    context: Option[MessageContext],
    fingerprint: MessageFingerprint,
    placeholders: Vector[String],
    position: Option[MessageSourcePosition]
) {
  require(source != null && source.nonEmpty, "Message source must not be empty.")
  require(placeholders.distinct == placeholders, s"Duplicate placeholders in message '$source'.")
}

final case class MessageValue(
    translations: Map[I18nLocale, LocalizedPattern],
    previousSources: Vector[StaleSource] = Vector.empty,
    state: MessageState = MessageState.Current
) {
  def at(locale: I18nLocale): Option[LocalizedPattern] =
    translations.get(locale)
}

final case class CatalogEntry(key: MessageKey, value: MessageValue)

final case class CatalogEntryBuilder(key: MessageKey) {
  def translations(values: (I18nLocale, String)*): CatalogEntry =
    CatalogEntry(
      key,
      MessageValue(values.map { case (locale, text) => locale -> LocalizedPattern(text) }.toMap)
    )
}
