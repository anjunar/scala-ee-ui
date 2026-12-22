package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.ui.browser.testkit.UiSuite
import com.anjunar.scalaee.ui.component.Runtime
import com.anjunar.scalaee.ui.dsl.DslLayer.render
import com.anjunar.scalaee.ui.forms.Input.input
import com.anjunar.scalaee.ui.forms.InputContainer.inputContainer
import com.anjunar.scalaee.ui.forms.SubForm.subForm
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.i18n.{I18n, I18nLocale, I18nResolver, I18nRuntime, MessageCatalog, i18n}
import com.anjunar.scalaee.ui.ssr.{SsrRoot, UiServer}
import org.scalatest.funsuite.AnyFunSuite

/** Validation's messages in the tree's locale (D9): Validation renders its own templates for the locale, and the UI's
  * catalogue may still translate a custom text, as it translated 1.x's messages.
  */
class FormValidationI18nSpec extends AnyFunSuite with UiSuite {
  private val de                          = I18nLocale("de")
  private def runtime(locale: I18nLocale) = I18nRuntime(
    Property(locale),
    I18nResolver(
      MessageCatalog(
        I18n.entry(i18n"Name is required".key).translations(de   -> "Der Name fehlt"),
        I18n.entry(i18n"Already registered".key).translations(de -> "Bereits registriert")
      )
    )
  )

  private final class Page(language: I18nRuntime) {
    var form: Form[ValidationPerson] = null
    var name: Input                  = null
    var email: Input                 = null
    val cursor                       = new SsrRoot()
    val root                         = Runtime.mountRoot(
      new ElementComponent {
        val tagName = "main"
        override def compose(): Unit =
          render(this) {
            form = Form.form(new ValidationPerson) {
              inputContainer("Name") { name = input(_.name) {} }
              subForm(_.contact) {
                inputContainer("Email") { email = input(_.email) {} }
              }
            }
          }
      },
      cursor,
      UiServer.environment(language)
    )
  }

  test("constraint messages follow the tree's locale, and the UI's catalogue translates a custom one") {
    val language = runtime(I18nLocale.En)
    val page     = new Page(language)
    try {
      assert(!page.form.validate())
      assert(page.name.messages.get == Vector("Name is required"))
      assert(page.email.messages.get == Vector("must be a well-formed email address"))

      language.setLocale(de)
      assert(page.name.messages.get == Vector("Der Name fehlt"))
      assert(page.email.messages.get == Vector("muss eine korrekt formatierte E-Mail-Adresse sein"))
      assert(page.cursor.collectHtml().contains("Der Name fehlt"))

      page.email.value.set("ada@example.org")
      assert(page.email.messages.get.isEmpty)
    } finally Runtime.unmount(page.root)
  }

  test("a server violation of 1.x's shape shows its text, translated where the catalogue knows it, until cleared") {
    val language = runtime(I18nLocale.En)
    val page     = new Page(language)
    try {
      page.form.setServerViolations(Seq(ServerViolation.of("Already registered", "contact", "email")))
      assert(page.email.messages.get == Vector("Already registered"))
      language.setLocale(de)
      assert(page.email.messages.get == Vector("Bereits registriert"))

      page.form.clearErrors()
      language.setLocale(I18nLocale.En)
      assert(page.name.messages.get.isEmpty && page.email.messages.get.isEmpty)
      assert(!page.cursor.collectHtml().contains("Already registered"))
    } finally Runtime.unmount(page.root)
  }

  test("a server violation with a template renders it in the tree's locale with its parameters (D10)") {
    val language = runtime(I18nLocale.En)
    val page     = new Page(language)
    try {
      page.form.setServerViolations(
        Seq(
          ServerViolation(
            Vector("name"),
            "size must be between 2 and 40",
            template = Some("{scalaee.validation.Size.message}"),
            constraint = Some("Size"),
            parameters = Map("min" -> 2, "max" -> 40)
          )
        )
      )
      assert(page.name.messages.get == Vector("size must be between 2 and 40"))
      language.setLocale(de)
      assert(page.name.messages.get == Vector("Größe muss zwischen 2 und 40 sein"))
    } finally Runtime.unmount(page.root)
  }

  test("a template the catalogues do not know falls back to the server's text") {
    val language = runtime(de)
    val page     = new Page(language)
    try {
      page.form.setServerViolations(
        Seq(ServerViolation(Vector("name"), "taken by another account", template = Some("{app.Unique.message}")))
      )
      assert(page.name.messages.get == Vector("taken by another account"))
    } finally Runtime.unmount(page.root)
  }

  test("runtime string keys match the macro's") {
    assert(I18n.literal("Name is required").key.fingerprint == i18n"Name is required".key.fingerprint)
  }
}
