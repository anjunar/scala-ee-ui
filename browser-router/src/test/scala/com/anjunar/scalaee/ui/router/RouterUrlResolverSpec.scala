package com.anjunar.scalaee.ui.router

import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.ui.i18n.{I18nConfig, I18nLocale, I18nResolver, I18nRuntime, MessageCatalog}
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

class RouterUrlResolverSpec extends AnyFlatSpec with Matchers {

  private val config =
    RouterConfig(
      basePath = "/scalajs-ui"
    )

  private val i18n =
    I18nRuntime(
      Property(I18nLocale.En),
      I18nResolver(MessageCatalog.empty),
      configuredSupportedLocales = Seq(I18nLocale("de"), I18nLocale.En),
      configuredDefaultLocale = I18nLocale.En
    )

  "RouterUrlResolver" should "strip base path and locale before route matching" in {
    val resolved =
      RouterUrlResolver.resolve("/scalajs-ui/de/about?tab=details", config, Some(i18n))

    resolved.path shouldBe "/about"
    resolved.browserPath shouldBe "/scalajs-ui/de/about"
    resolved.search shouldBe "?tab=details"
    resolved.hash shouldBe ""
    resolved.queryParams shouldBe QueryParams("tab" -> "details")
    resolved.locale shouldBe Some(I18nLocale("de"))
  }

  it should "preserve the current locale for locale-neutral navigations" in {
    val resolved =
      RouterUrlResolver.resolve(
        "/about",
        config,
        Some(i18n),
        preferredLocale = Some(I18nLocale("de"))
      )

    resolved.path shouldBe "/about"
    resolved.browserPath shouldBe "/scalajs-ui/de/about"
    resolved.locale shouldBe Some(I18nLocale("de"))
  }

  it should "write no locale where the addresses name none, and still read one" in {
    val without = config.copy(localeInPath = false)

    for (address <- Seq("/scalajs-ui/about?tab=details#top", "/scalajs-ui/de/about?tab=details#top")) {
      val resolved = RouterUrlResolver.resolve(address, without, Some(i18n), preferredLocale = Some(I18nLocale("de")))
      resolved.path shouldBe "/about"
      resolved.url shouldBe "/scalajs-ui/about?tab=details#top"
      resolved.locale shouldBe Some(I18nLocale("de"))
    }
    RouterUrlResolver.resolve("/scalajs-ui/de", without, Some(i18n)).url shouldBe "/scalajs-ui"
    RouterUrlResolver.resolve("/de", RouterConfig("", localeInPath = false), Some(i18n)).url shouldBe "/"
  }

  it should "keep what was compiled with 1.3's configuration, of four values" in {
    val onFailure = (_: RouteFailure) => Some("/404")
    val of13      = new RouterConfig("/app", onFailure, config.fallback, true)

    of13 shouldBe RouterConfig("/app", onFailure, config.fallback, true)
    of13 shouldBe RouterConfig("/app", onFailure, config.fallback, renderErrorsOnServer = true, localeInPath = true)
    of13.copy(localeInPath = false).copy("/app", onFailure, config.fallback, true).localeInPath shouldBe false
  }

  it should "name the locale a root starts with, as 1.x's managed runtime read it from the URL" in {
    val languages = I18nConfig(I18nResolver(MessageCatalog.empty), Seq(I18nLocale("de"), I18nLocale.En))

    Router.localeOf("/scalajs-ui/de/about?tab=details", config, languages) shouldBe I18nLocale("de")
    Router.localeOf("https://example.org/scalajs-ui/de", config, languages) shouldBe I18nLocale("de")
    Router.localeOf("/scalajs-ui/about", config, languages) shouldBe I18nLocale.En
    Router.localeOf("/scalajs-ui/fr/about", config, languages) shouldBe I18nLocale.En
    Router.localeOf("/de/about", config, languages) shouldBe I18nLocale("de")
    Router.localeOf("", config, languages) shouldBe I18nLocale.En
  }

  it should "leave non-localized routes untouched when no locale is active" in {
    val resolved =
      RouterUrlResolver.resolve("/scalajs-ui/about", config, None)

    resolved.path shouldBe "/about"
    resolved.browserPath shouldBe "/scalajs-ui/about"
    resolved.locale shouldBe None
  }

  it should "decode form-style spaces and retain repeated query parameters" in {
    val resolved =
      RouterUrlResolver.resolve("/search?q=scala+js&tag=ui&tag=ssr#results%20list", config)

    resolved.queryParams.get("q") shouldBe Some("scala js")
    resolved.queryParams.get("tag") shouldBe Some("ssr")
    resolved.queryParams.getAll("tag") shouldBe Vector("ui", "ssr")
    resolved.hash shouldBe "#results%20list"
    resolved.fragment shouldBe Some("results list")
    resolved.url shouldBe "/scalajs-ui/search?q=scala+js&tag=ui&tag=ssr#results%20list"
  }
}
