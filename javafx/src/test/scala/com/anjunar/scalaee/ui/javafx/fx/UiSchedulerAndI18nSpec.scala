package com.anjunar.scalaee.ui.javafx.fx

import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime, UiEnvironment, UiErrorHandler, UiThread}
import com.anjunar.scalaee.ui.i18n.{I18n, I18nConfig, I18nLocale, I18nResolver, I18nRuntime, MessageCatalog, i18n, i18nc}
import com.anjunar.scalaee.ui.javafx.text.FxTextValue
import com.anjunar.scalaee.ui.text.ResolvedText
import com.anjunar.scalaee.ui.dsl.DslLayer.renderInto
import com.anjunar.scalaee.ui.javafx.fx.FxObservables.prop
import com.anjunar.scalaee.ui.i18n.I18n.named
import com.anjunar.scalaee.ui.javafx.testsupport.{TestRoot, TestContainer, TestLeaf}
import com.anjunar.scalaee.ui.javafx.testsupport.TestDsl.leaf
import com.anjunar.scalaee.ui.testkit.ManualDispatcher
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import scala.collection.mutable
import scala.concurrent.{ExecutionContext, Future}
import scala.concurrent.duration.*

class UiSchedulerAndI18nSpec extends AnyFlatSpec with Matchers {

  // scala-jfx's scheduler and error handler were givens; they are the tree's environment (6.6), the manual scheduler
  // the test kit's dispatcher (10.1).
  "ManualUiScheduler" should "execute timers deterministically, stop on unmount, and route async errors" in {
    val scheduler = new ManualDispatcher()
    val errors    = mutable.ArrayBuffer.empty[(String, String)]
    val handler: UiErrorHandler = (err, ctx) => errors += (ctx -> err.getMessage)

    val environment = new UiEnvironment(scheduler, handler)
    val root  = TestRoot.mount(new TestContainer("root"), environment)
    var ticks = 0
    var fired = false

    renderInto(root) {
      UiThread.schedule(100.millis) {
        fired = true
      }
      UiThread.interval(50.millis) {
        ticks += 1
      }
    }

    scheduler.advance(49.millis)
    ticks shouldBe 0
    fired shouldBe false

    scheduler.advance(51.millis) // total 100ms
    ticks shouldBe 2
    fired shouldBe true

    // Unmounting must cancel the interval!
    Runtime.unmount(root)
    scheduler.advance(500.millis)
    ticks shouldBe 2

    // Async exception routing via the tree's execution context (T6)
    given ec: ExecutionContext = environment.executionContext
    Future {
      throw new IllegalArgumentException("async failure")
    }.failed.foreach(ec.reportFailure)
    scheduler.runPending()

    errors.map(_._2) should contain("async failure")
  }

  "I18n and FxTextValue" should "use static fast-path for literals and reactively update on locale switch" in {
    val plainRoot = TestRoot.mount(new TestContainer("plain"))
    FxTextValue.resolve("Plain")(using summon, plainRoot) shouldBe a[ResolvedText.Static]
    Runtime.unmount(plainRoot)

    val DeAt = I18nLocale("de-AT")
    val catalog = MessageCatalog(
      I18n
        .entry(i18n"Hello ${named("user", "world")}".key)
        .translations(
          I18nLocale.En -> "Hello {user}",
          I18nLocale.De -> "Hallo {user}"
        ),
      I18n
        .entry(i18nc"Open"("verb").key)
        .translations(
          I18nLocale.De -> "Öffnen"
        ),
      I18n
        .entry(i18nc"Open"("state").key)
        .translations(
          I18nLocale.De -> "Geöffnet"
        )
    )

    val config = I18nConfig(
      resolver = new I18nResolver(catalog),
      supportedLocales = Seq(I18nLocale.En, I18nLocale.De, DeAt),
      defaultLocale = I18nLocale.En
    )
    val i18nRuntime: I18nRuntime = I18nRuntime.managed(config, I18nLocale.En)

    val root              = TestRoot.mount(new TestContainer("root"), TestRoot.environment(i18nRuntime))
    val userName          = prop("Ada")
    var greeting: TestLeaf = null
    var verbLeaf: TestLeaf = null
    var stateLeaf: TestLeaf = null

    renderInto(root) {
      greeting = leaf("") { l ?=>
        FxTextValue.applyTo(userName.map(user => i18n"Hello $user"))(l.setLabel)(using summon, l)
      }
      verbLeaf = leaf("") { l ?=>
        FxTextValue.applyTo(i18nc"Open"("verb"))(l.setLabel)(using summon, l)
      }
      stateLeaf = leaf("") { l ?=>
        FxTextValue.applyTo(i18nc"Open"("state"))(l.setLabel)(using summon, l)
      }
    }

    greeting.label shouldBe "Hello Ada"
    verbLeaf.label shouldBe "Open"
    stateLeaf.label shouldBe "Open"

    // LocaleFallback: de-AT falls back to de!
    i18nRuntime.setLocale(DeAt)
    greeting.label shouldBe "Hallo Ada"
    verbLeaf.label shouldBe "Öffnen"
    stateLeaf.label shouldBe "Geöffnet"

    // Reactive argument update while in German!
    userName.set("Grace")
    greeting.label shouldBe "Hallo Grace"
  }

  "MessageCatalog.translations" should "merge languages per message and reject contradictions" in {
    val count = ()
    val catalog = MessageCatalog.translations(
      I18nLocale.De      -> Seq(i18n"$count files" -> "{count} Dateien", i18n"Line\nbreak" -> "Zeilen\numbruch"),
      I18nLocale("fr") -> Seq(i18n"$count files" -> "{count} fichiers")
    )
    val config = I18nConfig(new I18nResolver(catalog), Seq(I18nLocale.En, I18nLocale.De, I18nLocale("fr")))
    val runtime: I18nRuntime = I18nRuntime.managed(config, I18nLocale.De)
    given AbstractComponent  = TestRoot.mount(new TestContainer("root"), TestRoot.environment(runtime))

    val files = i18n"${named("count", 3)} files"
    files.resolveNow shouldBe "3 Dateien"
    i18n"Line\nbreak".key.source shouldBe "Line\nbreak"
    i18n"Line\nbreak".resolveNow shouldBe "Zeilen\numbruch"
    val live = files.text
    runtime.setLocale(I18nLocale("fr"))
    live.get shouldBe "3 fichiers"
    runtime.setLocale(I18nLocale.En)
    live.get shouldBe "3 files"

    an[IllegalArgumentException] should be thrownBy
      MessageCatalog.translations(I18nLocale.De -> Seq(i18n"Copy" -> "Kopieren", i18n"Copy" -> "Kopie"))
  }

  "Plural placeholders" should "choose the word form by the count and the language's rule" in {
    val count = ()
    val catalog = MessageCatalog.translations(
      I18nLocale.En    -> Seq(i18n"$count entries" -> "{count|# entry|# entries}"),
      I18nLocale.De    -> Seq(i18n"$count entries" -> "{count|# Eintrag|# Einträge} gewählt ({count})"),
      I18nLocale("fr") -> Seq(i18n"$count entries" -> "{count|# entrée|# entrées}")
    )
    val config = I18nConfig(new I18nResolver(catalog), Seq(I18nLocale.En, I18nLocale.De, I18nLocale("fr")))
    val runtime: I18nRuntime = I18nRuntime.managed(config, I18nLocale.En)
    given AbstractComponent  = TestRoot.mount(new TestContainer("root"), TestRoot.environment(runtime))

    def entries(value: Any) = i18n"${named("count", value)} entries".resolveNow

    entries(1) shouldBe "1 entry"
    entries(0) shouldBe "0 entries"
    entries(2L) shouldBe "2 entries"
    entries("1,024") shouldBe "1,024 entries"
    entries(1.5) shouldBe "1.5 entries"
    runtime.setLocale(I18nLocale.De)
    entries(1) shouldBe "1 Eintrag gewählt (1)"
    entries(7) shouldBe "7 Einträge gewählt (7)"
    runtime.setLocale(I18nLocale("fr"))
    entries(0) shouldBe "0 entrée"
    entries(2) shouldBe "2 entrées"
  }
}
