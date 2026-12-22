package com.anjunar.scalaee.ui.router

import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.i18n.{I18nConfig, I18nLocale, I18nResolver, I18nRuntime, MessageCatalog}
import com.anjunar.scalaee.ui.html.Anchor.*
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.browser.testkit.{TestElement, TestRender, TestRoot, UiSuite}
import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.ui.router.RouterLink.*
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import scala.collection.mutable
import scala.concurrent.{ExecutionContext, Future}
import scala.scalajs.js

class RouterLinkSpec extends AnyFlatSpec with UiSuite with Matchers {

  "RouterLink" should "resolve application paths, track the active route and navigate on click" in {
    val currentPath = Property("/users/42")
    val navigations = mutable.ArrayBuffer.empty[String]
    val handler     = RouterLinkHandler(
      navigate = navigations += _,
      currentPath = currentPath,
      hrefForAppPath = path => s"/app/de$path"
    )
    var linkHost: TestElement = null
    val testRoot = new TestRoot(onCreate = host => if (host.tagName == "a") linkHost = host)

    val root = TestRender.mount(
      new RouterLinkRoot(handler) {
        override protected def content(using AbstractComponent): Unit =
          routerLink("/users", activeClass = "selected") {}
      },
      testRoot
    )

    linkHost.attribute("href") shouldBe Some("/app/de/users")
    linkHost.classNames should contain("selected")

    currentPath.set("/settings")
    linkHost.classNames should not contain "selected"

    linkHost.fireClick() shouldBe true
    navigations.toSeq shouldBe Seq("/app/de/users")

    Runtime.unmount(root)
    currentPath.set("/users")

    linkHost.classNames should not contain "selected"
    linkHost.hasListener("click") shouldBe false
  }

  it should "leave external destinations to the browser" in {
    val handler = RouterLinkHandler(
      navigate = _ => fail("external links must not use router navigation"),
      currentPath = Property("/"),
      hrefForAppPath = path => s"/app$path"
    )
    var linkHost: TestElement = null
    val testRoot = new TestRoot(onCreate = host => if (host.tagName == "a") linkHost = host)

    val root = TestRender.mount(
      new RouterLinkRoot(handler) {
        override protected def content(using AbstractComponent): Unit =
          routerLink("https://example.test") {
            target = "_blank"
            rel = "noopener noreferrer"
          }
      },
      testRoot
    )

    linkHost.attribute("href") shouldBe Some("https://example.test")
    linkHost.attribute("target") shouldBe Some("_blank")
    linkHost.attribute("rel") shouldBe Some("noopener noreferrer")
    linkHost.hasListener("click") shouldBe false

    Runtime.unmount(root)
  }

  it should "use the router's locale resolver for its active state" in {
    val handler = RouterLinkHandler(
      navigate = _ => (),
      currentPath = Property("/articles"),
      hrefForAppPath = identity,
      appPathFor = path => path.stripPrefix("/fr")
    )
    var linkHost: TestElement = null
    val testRoot = new TestRoot(onCreate = host => if (host.tagName == "a") linkHost = host)

    val root = TestRender.mount(
      new RouterLinkRoot(handler) {
        override protected def content(using AbstractComponent): Unit =
          routerLink("/fr/articles", activeClass = "selected") {}
      },
      testRoot
    )

    linkHost.classNames should contain("selected")

    Runtime.unmount(root)
  }

  it should "leave a click with a modifier or another button to the browser" in {
    onJavaScriptOnly()
    val navigations = mutable.ArrayBuffer.empty[String]
    val handler     = RouterLinkHandler(
      navigate = navigations += _,
      currentPath = Property("/"),
      hrefForAppPath = identity
    )
    var linkHost: TestElement = null
    val testRoot = new TestRoot(onCreate = host => if (host.tagName == "a") linkHost = host)

    val root = TestRender.mount(
      new RouterLinkRoot(handler) {
        override protected def content(using AbstractComponent): Unit =
          routerLink("/users") {}
      },
      testRoot
    )

    // Ctrl/Cmd+click, Shift+click, middle button, and a click someone else already handled.
    linkHost.fireClick(js.Dynamic.literal(button = 0, ctrlKey = true)) shouldBe false
    linkHost.fireClick(js.Dynamic.literal(button = 0, metaKey = true)) shouldBe false
    linkHost.fireClick(js.Dynamic.literal(button = 0, shiftKey = true)) shouldBe false
    linkHost.fireClick(js.Dynamic.literal(button = 0, altKey = true)) shouldBe false
    linkHost.fireClick(js.Dynamic.literal(button = 1)) shouldBe false
    linkHost.fireClick(js.Dynamic.literal(button = 0, defaultPrevented = true)) shouldBe false
    navigations shouldBe empty

    linkHost.fireClick(js.Dynamic.literal(button = 0)) shouldBe true
    navigations.toSeq shouldBe Seq("/users")

    Runtime.unmount(root)
  }

  it should "follow the locale in its href after it was composed" in {
    val locale  = Property(I18nLocale.En)
    val handler = RouterLinkHandler(
      navigate = _ => (),
      currentPath = Property("/"),
      hrefForAppPath = path => s"/${locale.get.code}$path",
      locale = Some(locale)
    )
    var linkHost: TestElement = null
    val testRoot = new TestRoot(onCreate = host => if (host.tagName == "a") linkHost = host)

    val root = TestRender.mount(
      new RouterLinkRoot(handler) {
        override protected def content(using AbstractComponent): Unit =
          routerLink("/users") {}
      },
      testRoot
    )

    linkHost.attribute("href") shouldBe Some("/en/users")

    locale.set(I18nLocale("de"))

    linkHost.attribute("href") shouldBe Some("/de/users")

    Runtime.unmount(root)
    locale.set(I18nLocale.En)

    linkHost.attribute("href") shouldBe Some("/de/users")
  }

  it should "navigate in the application for a body-provided internal href" in {
    val navigations = mutable.ArrayBuffer.empty[String]
    val handler     = RouterLinkHandler(
      navigate = navigations += _,
      currentPath = Property("/"),
      hrefForAppPath = identity
    )
    val hosts  = mutable.ArrayBuffer.empty[TestElement]
    val testRoot = new TestRoot(onCreate = host => if (host.tagName == "a") hosts += host)

    val root = TestRender.mount(
      new RouterLinkRoot(handler) {
        override protected def content(using AbstractComponent): Unit = {
          routerLink() { href = "/users/7"; text("User 7") {} }
          routerLink() { href = "https://example.test"; text("Elsewhere") {} }
        }
      },
      testRoot
    )

    hosts.head.fireClick() shouldBe true
    navigations.toSeq shouldBe Seq("/users/7")

    hosts.last.fireClick() shouldBe false
    navigations.toSeq shouldBe Seq("/users/7")

    Runtime.unmount(root)
  }

  it should "take its own tree's locale when its router is not mounted yet, as a header's link before the outlet" in {
    onJavaScriptOnly()
    // UI8: the site's header links are composed before the router, its outlet; the router is in no tree then and asked
    // its environment for the i18n runtime ("Component 'Router' is not in a tree").
    given ExecutionContext = ExecutionContext.parasitic
    val languages = I18nConfig(I18nResolver(MessageCatalog.empty), Seq(I18nLocale("de"), I18nLocale.En))
    val history   = new TestRouterHistory("/app/de/users")
    val router    = new Router(
      Seq(Route.view("/users")(_ => Future.successful(Route.component { text("users") {} }))),
      history.url,
      RouterConfig(basePath = "/app"),
      history
    )
    var linkHost: TestElement = null
    val testRoot = new TestRoot(onCreate = host => if (host.tagName == "a") linkHost = host)

    val root = TestRender.mount(
      new ElementComponent {
        val tagName = "main"
        override def compose(): Unit = {
          Router.provide(router)(using this)
          DslLayer.render(this) {
            routerLink("/users", activeClass = "selected") {}
            DslLayer.child(router) {}
          }
        }
      },
      testRoot,
      I18nRuntime.managed(languages, I18nLocale("de"))
    )

    linkHost.attribute("href") shouldBe Some("/app/de/users")
    linkHost.classNames should contain("selected")

    Runtime.unmount(root)
  }
}
