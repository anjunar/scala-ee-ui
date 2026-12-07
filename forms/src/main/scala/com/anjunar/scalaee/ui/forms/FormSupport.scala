package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.property.resolution.PropertyResolver
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.context.Context
import com.anjunar.scalaee.ui.i18n.I18nLocale
import com.anjunar.scalaee.validation.property.{LiveValidation, PropertyValueAccess}
import com.anjunar.scalaee.validation.spi.MessageCatalog
import com.anjunar.scalaee.validation.{LocaleTag, Path, Validator, ValidatorFactory, Violation, Violations}

/** What the forms find in the tree (2.0, 6.2; D3): the resolver that pairs fields with models, the validator of live
  * validation, and the catalogues of Validation's messages, which a violation is rendered with in the tree's locale (D9).
  *
  * `validator` is `None` for forms that validate nothing but their checks. Its factory must read values through
  * Property's logical model (`PropertyValueAccess`), which `FormSupport.validatorFactory` does; `catalogs` should be the
  * catalogues the factory was given.
  */
final class FormSupport(
    val resolver: PropertyResolver,
    val validator: Option[Validator],
    val catalogs: Seq[MessageCatalog] = Nil
) {

  /** Live validation of `model`, or none without a validator. */
  def liveValidation(model: AnyRef): Option[LiveValidation[AnyRef]] = validator.map(v => LiveValidation(model, v))

  /** `violation`'s message in `locale`: its template interpolated with Validation's catalogues (8.6). */
  def render(violation: Violation, locale: I18nLocale): String =
    Violations(Vector(violation), Vector.empty, Vector.empty).render(FormSupport.tag(locale), catalogs*).all.head.message

  /** A server's template rendered in `locale`, or `None` when a key of it is in no catalogue the client has (8.4). */
  def render(template: String, parameters: Map[String, Any], locale: I18nLocale): Option[String] = {
    // Validation renders violations, not templates: a violation of the template alone, with no constraint and no leaf,
    // is what `Violations.render` interpolates (XR-UI7).
    val carrier = Violation(Path.root, null, template, parameters, template, null, "", null)
    val text    = render(carrier, locale)
    if (text.indexOf('{') >= 0) None else Some(text)
  }
}

object FormSupport {

  /** Where a tree provides its `FormSupport`: `FormSupport.context.provide(support)` in a root or a subtree. */
  val context: Context[FormSupport] = Context.create[FormSupport]("FormSupport")

  /** A factory whose validators live validation can use: values read through Property's logical model. */
  def validatorFactory(catalogs: MessageCatalog*): ValidatorFactory =
    ValidatorFactory.builder.valueAccess(PropertyValueAccess.default).messages(catalogs*).build()

  /** The support of a tree that provides none: one resolver and a validator over Property's values, built once. */
  lazy val default: FormSupport = new FormSupport(new PropertyResolver, Some(validatorFactory().validator))

  /** The support `component`'s tree provides, or the default. */
  def of(using component: AbstractComponent): FormSupport = context.inject.getOrElse(default)

  private[forms] def tag(locale: I18nLocale): LocaleTag = LocaleTag(locale.code)
}
