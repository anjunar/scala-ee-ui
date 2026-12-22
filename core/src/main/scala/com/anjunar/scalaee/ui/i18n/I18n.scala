package com.anjunar.scalaee.ui.i18n

import com.anjunar.scalaee.property.{Property, ReadOnlyProperty, Tracking}
import com.anjunar.scalaee.ui.component.AbstractComponent

import java.lang.{Long as JavaLong}
import java.util.regex.Matcher

import scala.collection.mutable

// scala-jfx's i18n runtime (a superset of scalajs-ui's: plural forms, catalogues built from messages, a runtime without
// a catalogue that costs nothing), carried over from JavaFX's observables onto Scala EE Property (ARCHITECTURE 9.1). The
// runtime of a tree is its root's (6.6), not a lexical given: a message reaches it through the component in scope.

final case class RuntimeMessage(key: MessageKey, args: Vector[MessageArg]) {
  require(
    args.map(_.name) == key.placeholders,
    s"Runtime args ${args.map(_.name).mkString(", ")} do not match placeholders ${key.placeholders.mkString(", ")}."
  )
}

object RuntimeMessage {
  extension (message: RuntimeMessage)(using component: AbstractComponent) {

    /** The message in the tree's current language, following later language switches. */
    def text: ReadOnlyProperty[String] = component.environment.i18n.text(message)

    /** The message in the tree's current language, once. */
    def resolveNow: String = component.environment.i18n.resolveNow(message)
  }
}

final class MessageCatalog private (entries: Map[MessageFingerprint, CatalogEntry]) {
  def entryFor(key: MessageKey): Option[CatalogEntry] =
    entries.get(key.fingerprint).filter(_.key.context == key.context)

  def keys: Iterable[MessageKey] =
    entries.values.map(_.key)

  def ++(other: MessageCatalog): MessageCatalog =
    new MessageCatalog(entries ++ other.entriesMap)

  private def entriesMap: Map[MessageFingerprint, CatalogEntry] = entries
}

object MessageCatalog {
  val empty: MessageCatalog = new MessageCatalog(Map.empty)

  def apply(entries: CatalogEntry*): MessageCatalog = {
    val indexed = entries.map(entry => entry.key.fingerprint -> entry).toMap
    require(indexed.size == entries.size, "Duplicate message fingerprints in catalog.")
    new MessageCatalog(indexed)
  }

  /** One catalog from several languages, each a list of `i18n"..."` messages with their translation:
    * {{{
    * MessageCatalog.translations(
    *   I18nLocale.De -> Seq(i18n"New tab" -> "Neuer Tab"),
    *   I18nLocale("fr") -> Seq(i18n"New tab" -> "Nouvel onglet")
    * )
    * }}}
    * A message listed twice for one language, or with other placeholders than in another language,
    * is rejected with its source text.
    */
  def translations(languages: (I18nLocale, Seq[(RuntimeMessage, String)])*): MessageCatalog = {
    val byKey = mutable.LinkedHashMap.empty[MessageFingerprint, (MessageKey, Map[I18nLocale, LocalizedPattern])]
    for ((locale, entries) <- languages; (message, translated) <- entries) {
      val key = message.key
      byKey.get(key.fingerprint) match {
        case None =>
          byKey(key.fingerprint) = key -> Map(locale -> LocalizedPattern(translated))
        case Some((known, values)) =>
          require(
            known.source == key.source && known.context == key.context && known.placeholders == key.placeholders,
            s"Messages '${known.source}' and '${key.source}' share a fingerprint or disagree on placeholders."
          )
          require(!values.contains(locale), s"'${key.source}' is translated twice for ${locale.code}.")
          byKey(key.fingerprint) = known -> (values + (locale -> LocalizedPattern(translated)))
      }
    }
    new MessageCatalog(byKey.iterator.map { case (fingerprint, (key, values)) =>
      fingerprint -> CatalogEntry(key, MessageValue(values))
    }.toMap)
  }
}

/** Picks one of the plural forms of a `{name|form|form…}` placeholder for a count (see [[I18nResolver]]). */
trait PluralRule {

  /** Index of the form for `count`, given how many forms the pattern offers. */
  def formIndex(count: BigDecimal, forms: Int): Int
}

object PluralRule {

  /** English, German and most Germanic and Romance languages: exactly 1 is singular. */
  val OneOther: PluralRule = (count, forms) => if (count == BigDecimal(1) || forms < 2) 0 else 1

  /** French, Portuguese: 0 and 1 (and anything below 2) are singular. */
  val OneBelowTwo: PluralRule = (count, forms) => if (count.abs < BigDecimal(2) || forms < 2) 0 else 1

  /** Russian, Ukrainian, Polish, Czech… are not covered by a default; pass a rule of your own. */
  def forLocale(locale: I18nLocale): PluralRule =
    locale.code.takeWhile(_ != '-').toLowerCase match {
      case "fr" | "pt" => OneBelowTwo
      case _           => OneOther
    }
}

/** Resolves messages for a locale and fills in their placeholders.
  *
  * A translation (or a source text written through a catalog entry) may choose a word form by a
  * count: `{count|# entry|# entries}` takes the form for the placeholder's value according to the
  * locale's [[PluralRule]], with `#` standing for the value itself. Forms contain neither braces nor
  * `|`.
  */
final class I18nResolver(
    val catalog: MessageCatalog,
    pluralRules: I18nLocale => PluralRule = PluralRule.forLocale
) {

  def resolve(message: RuntimeMessage, locale: I18nLocale): String =
    resolve(message, LocaleFallback(locale))

  def resolve(message: RuntimeMessage, fallback: LocaleFallback): String = {
    val found =
      catalog
        .entryFor(message.key)
        .flatMap(entry => fallback.chain.iterator.flatMap(locale => entry.value.at(locale).map(locale -> _)).nextOption())

    found match {
      case Some((locale, pattern)) => interpolate(pattern.value, message.args, locale)
      case None                    => interpolate(message.key.source, message.args, fallback.defaultLocale)
    }
  }

  /** The message in the locale's current value, following it: a derived value of Property (9.1). */
  def resolve(
      message: RuntimeMessage,
      locale: ReadOnlyProperty[I18nLocale],
      defaultLocale: I18nLocale
  ): ReadOnlyProperty[String] =
    locale.map(loc => resolve(message, LocaleFallback(if (loc == null) defaultLocale else loc)))

  private def interpolate(pattern: String, args: Vector[MessageArg], locale: I18nLocale): String =
    if (args.isEmpty || pattern.indexOf('{') < 0) pattern
    else {
      val values = args.iterator.map(arg => arg.name -> arg.value).toMap
      I18n.PlaceholderPattern.replaceAllIn(
        pattern,
        matched =>
          values.get(matched.group(1)) match {
            case None => Matcher.quoteReplacement(matched.matched)
            case Some(value) =>
              val text = String.valueOf(value)
              val choice = matched.group(2) match {
                case null => text
                case alternatives =>
                  val forms = alternatives.substring(1).split("\\|", -1)
                  val index = pluralRules(locale).formIndex(I18nResolver.countOf(value), forms.length)
                  forms(math.max(0, math.min(forms.length - 1, index))).replace("#", text)
              }
              Matcher.quoteReplacement(choice)
          }
      )
    }
}

object I18nResolver {

  /** The count a plural choice is made by: numbers as they are, text by its digits (so that an
    * already formatted "1,024" counts as 1024). A value without digits counts as plural.
    */
  private[i18n] def countOf(value: Any): BigDecimal = value match {
    case n: Int                  => BigDecimal(n)
    case n: Long                 => BigDecimal(n)
    case n: Short                => BigDecimal(n.toInt)
    case n: Byte                 => BigDecimal(n.toInt)
    case n: Double               => BigDecimal(n)
    case n: Float                => BigDecimal(n.toDouble)
    case n: BigInt               => BigDecimal(n)
    case n: BigDecimal           => n
    case n: java.math.BigDecimal => BigDecimal(n)
    case n: java.math.BigInteger => BigDecimal(BigInt(n))
    case n: java.lang.Number     => BigDecimal(n.doubleValue)
    case other =>
      val digits = String.valueOf(other).filter(_.isDigit)
      if (digits.isEmpty) BigDecimal(-1) else BigDecimal(digits)
  }
}

final case class I18nConfig(
    resolver: I18nResolver,
    supportedLocales: Seq[I18nLocale],
    defaultLocale: I18nLocale = I18nLocale.En
) {
  require(supportedLocales.nonEmpty, "I18nConfig.supportedLocales must not be empty.")
  require(
    supportedLocales.contains(defaultLocale),
    "I18nConfig.defaultLocale must be part of supportedLocales."
  )

  val localesByCode: Map[String, I18nLocale] =
    supportedLocales.iterator.map(locale => locale.code -> locale).toMap
}

/** The locale of a tree as a holder, and its catalogues (6.6, 9.1). One per root: a server renders requests of several
  * languages in one process, and a desktop application may give each window its own.
  *
  * A text without an entry for the locale or its parents falls back to English, the language of the source texts, and
  * then to its source text, as in scalajs-ui 1.1.7; `defaultLocale` stands in only for a tree without a locale. Falling
  * back to the default locale would show a German site's English pages in German wherever a text has no English entry.
  */
trait I18nRuntime {
  def locale: ReadOnlyProperty[I18nLocale]
  def resolver: I18nResolver
  def supportedLocales: Seq[I18nLocale]
  def defaultLocale: I18nLocale
  def setLocale(next: I18nLocale): Unit

  /** The message, following the locale. */
  def text(message: RuntimeMessage): ReadOnlyProperty[String] =
    resolver.resolve(message, locale, defaultLocale)

  /** The message in the current locale, as a tracked read of the locale inside `computed`. */
  def translate(message: RuntimeMessage)(using Tracking): String =
    resolver.resolve(message, LocaleFallback(trackedLocale))

  /** The locale as a tracked read inside `computed`, the default for a tree without one. */
  private[ui] def trackedLocale(using Tracking): I18nLocale = {
    val current = locale()
    if (current == null) defaultLocale else current
  }

  def resolveNow(message: RuntimeMessage): String = {
    val current = Option(locale.get).getOrElse(defaultLocale)
    resolver.resolve(message, LocaleFallback(current))
  }
}

object I18nRuntime {

  /** The runtime of a tree without catalogues: messages show their source text, and a text costs no listener.
    *
    * All such trees share it, on a server the trees of many threads at once. So it holds nothing a tree could register
    * with: its locale never changes, and whoever asks for it as a holder gets a holder of their own (12.5).
    */
  val Identity: I18nRuntime = new I18nRuntime {
    override def locale: ReadOnlyProperty[I18nLocale] = Property(I18nLocale.En)
    override val resolver: I18nResolver               = new I18nResolver(MessageCatalog.empty)
    override val supportedLocales: Seq[I18nLocale]    = Seq(I18nLocale.En)
    override val defaultLocale: I18nLocale            = I18nLocale.En
    override def setLocale(next: I18nLocale): Unit    = ()
    override private[ui] def trackedLocale(using Tracking): I18nLocale = I18nLocale.En
  }

  /** The runtime of `component`'s tree where the tree has catalogues, none for a tree on `Identity`: 1.x's lookup, for
    * code that behaves differently without languages (the router's locale prefixes, UI2).
    */
  def current(using component: AbstractComponent): Option[I18nRuntime] = {
    val runtime = component.environment.i18n
    if (runtime eq Identity) None else Some(runtime)
  }

  /** The runtime of `component`'s tree: 1.x's lookup for code that needs one (the demo's pages read its locale). Every
    * tree has a runtime, `Identity` when it has no catalogues, so this never fails where 1.x did; the runtime is the
    * root's and is given to its environment at boot (6.6).
    */
  def require(using component: AbstractComponent): I18nRuntime =
    component.environment.i18n

  def apply(
      localeProperty: Property[I18nLocale],
      resolverInstance: I18nResolver,
      configuredSupportedLocales: Seq[I18nLocale] = Seq.empty,
      configuredDefaultLocale: I18nLocale = I18nLocale.En
  ): I18nRuntime =
    new I18nRuntime {
      override val locale: ReadOnlyProperty[I18nLocale] = localeProperty
      override val resolver: I18nResolver               = resolverInstance
      override val supportedLocales: Seq[I18nLocale]    =
        if (configuredSupportedLocales.nonEmpty) configuredSupportedLocales.distinct
        else Seq(configuredDefaultLocale)
      override val defaultLocale: I18nLocale         = configuredDefaultLocale
      override def setLocale(next: I18nLocale): Unit = localeProperty.set(next)
    }

  def managed(
      config: I18nConfig,
      initialLocale: I18nLocale | Null = null
  ): I18nRuntime = {
    val start = Option(initialLocale)
      .filter(config.supportedLocales.contains)
      .getOrElse(config.defaultLocale)
    apply(Property(start), config.resolver, config.supportedLocales, config.defaultLocale)
  }
}

object I18n {

  /** `{name}`, or `{name|form|form…}` choosing a plural form by the value of `name`. */
  private[i18n] val PlaceholderPattern = "\\{([A-Za-z][A-Za-z0-9_]*)((?:\\|[^{}|]*)+)?\\}".r
  private val PlaceholderNamePattern   = "[A-Za-z][A-Za-z0-9_]*".r

  def literal(source: String): RuntimeMessage = {
    val fingerprint = source.foldLeft(0xcbf29ce484222325L) { (hash, char) =>
      (hash ^ char.toLong) * 0x100000001b3L
    }
    RuntimeMessage(
      MessageKey(
        source,
        None,
        MessageFingerprint(JavaLong.toUnsignedString(fingerprint, 16)),
        Vector.empty,
        None
      ),
      Vector.empty
    )
  }

  def named(name: String, value: Any): NamedPlaceholder = {
    require(PlaceholderNamePattern.matches(name), s"Invalid placeholder name '$name'.")
    NamedPlaceholder(name, value)
  }

  def context(value: String): MessageContext =
    MessageContext(value)

  def entry(key: MessageKey): CatalogEntryBuilder =
    CatalogEntryBuilder(key)
}
