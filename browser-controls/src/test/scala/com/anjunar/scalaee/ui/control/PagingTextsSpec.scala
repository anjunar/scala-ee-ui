package com.anjunar.scalaee.ui.control

import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.ui.browser.testkit.UiSuite
import com.anjunar.scalaee.ui.component.Runtime
import com.anjunar.scalaee.ui.control.virtualized.PagingTexts
import com.anjunar.scalaee.ui.i18n.{I18nLocale, I18nResolver, I18nRuntime}
import com.anjunar.scalaee.ui.ssr.{SsrRoot, UiServer}
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

/** The pager in the page's language; without one it is English, as its other suites see it. */
class PagingTextsSpec extends AnyFlatSpec with UiSuite with Matchers {

  "The pager" should "speak the page's language, and follow it" in {
    val locale = Property(I18nLocale.De)
    val i18n   = I18nRuntime(locale, new I18nResolver(PagingTexts.translations))
    val root   = new SsrRoot()
    val pager  = Runtime.mountRoot(new PagingFooterProbe(itemCount = 15), root, UiServer.environment(i18n))
    def text: String = root.collectHtml().replaceAll("<[^>]*>", " ").replaceAll("\\s+", " ").trim
    text shouldBe "Zurück Seite 1 von 3 Weiter"
    pager.pageIndexProperty.set(1)
    text shouldBe "Zurück Seite 2 von 3 Weiter"
    locale.set(I18nLocale.En)
    text shouldBe "Previous Page 2 of 3 Next"
    Runtime.unmount(pager)
    val none = Runtime.mountRoot(new PagingFooterProbe(itemCount = 0), new SsrRoot(), UiServer.environment(i18n))
    Runtime.unmount(none)
  }
}
