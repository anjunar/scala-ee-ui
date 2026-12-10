package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.property.computed
import com.anjunar.scalaee.ui.component.{Runtime, UiEnvironment}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.i18n.{I18nConfig, I18nLocale, I18nResolver, I18nRuntime, MessageCatalog, i18n}
import com.anjunar.scalaee.ui.testkit.ManualDispatcher
import com.anjunar.scalaee.ui.testkit.headless.{RecordingErrors, Screen}
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

/** Where a text without an entry for the tree's locale comes from: English, then its source text, as in scalajs-ui
  * 1.1.7, never the default locale. A German site's English pages showed German wherever a text had no English entry
  * (the Anjunar stack's `SiteI18nSpec`, phase D).
  */
class I18nFallbackSpec extends AnyFlatSpec with Matchers {

  private val catalog = MessageCatalog.translations(
    I18nLocale.De -> Seq(i18n"Save" -> "Speichern", i18n"Open" -> "Öffnen", i18n"Name is required" -> "Name fehlt"),
    I18nLocale.En -> Seq(i18n"Open" -> "Open the file")
  )

  /** A German site: German is its default, English a language it offers. */
  private def germanSite(locale: I18nLocale): I18nRuntime = I18nRuntime.managed(
    I18nConfig(new I18nResolver(catalog), Seq(I18nLocale.En, I18nLocale.De), defaultLocale = I18nLocale.De),
    locale
  )

  "A tree's runtime" should "fall back to English and the source text, not to the site's default locale" in {
    val runtime = germanSite(I18nLocale.En)
    runtime.resolveNow(i18n"Save") shouldBe "Save"
    runtime.resolveNow(i18n"Open") shouldBe "Open the file"
    val live    = runtime.text(i18n"Save")
    val tracked = computed(runtime.translate(i18n"Save"))
    live.get shouldBe "Save"
    tracked.get shouldBe "Save"

    runtime.setLocale(I18nLocale.De)
    live.get shouldBe "Speichern"
    tracked.get shouldBe "Speichern"
    runtime.setLocale(I18nLocale("de-AT"))
    runtime.resolveNow(i18n"Save") shouldBe "Speichern"
    runtime.setLocale(I18nLocale("fr"))
    runtime.resolveNow(i18n"Open") shouldBe "Open the file"
    runtime.resolveNow(i18n"Save") shouldBe "Save"
  }

  "A form's message" should "follow the same fallback" in {
    val environment = new UiEnvironment(new ManualDispatcher, new RecordingErrors, germanSite(I18nLocale.En))
    var name: HeadlessField = null
    val form = DslLayer.root(new HeadlessForm(new Signup), new Screen, environment) {
      val form = summon[HeadlessForm[Signup]]
      name = DslLayer.child(new HeadlessField("name")) {}
      name.fieldBinding = FieldBinding.byName("name")
      form.register(name)
    }

    form.validate() shouldBe false
    name.messages.get shouldBe Vector("Name is required")
    environment.i18n.setLocale(I18nLocale.De)
    name.messages.get shouldBe Vector("Name fehlt")

    Runtime.unmount(form)
  }
}
