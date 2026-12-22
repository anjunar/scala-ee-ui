package com.anjunar.scalaee.ui.ssr

import com.anjunar.scalaee.property.{ListProperty, Property, Subscription}
import com.anjunar.scalaee.ui.browser.testkit.UiSuite
import com.anjunar.scalaee.ui.component.Runtime
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.{ElementComponent, TextComponent}
import com.anjunar.scalaee.ui.statement.{foreach, when}
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

/** 1.1.7's lifecycle suite on this kernel. Not carried over: `removeDisposable` (the core owns subscriptions and has no
  * take-back, M1), and the two cursor tests, "DslLayer.child reuses the content cursor" and "renderInto inserts
  * through the resolved cursor once hydration completed": there is no cursor (E-UI6), and a late insert after a
  * hydration is the Playwright suite's "the late content is hydrated and runs too".
  */
class RuntimeLifecycleSpec extends AnyFlatSpec with UiSuite with Matchers {

  "dynamic mount points" should "insert after an initially hydrated-style composition" in {
    val active = Property(true)
    val cursor = new SsrRoot()

    Ssr.mountRoot(new ConditionalRoot(active), cursor)
    cursor.collectHtml() should include("<span>visible</span>")

    active.set(false)
    cursor.collectHtml() should not include "<span>visible</span>"

    active.set(true)
    cursor.collectHtml() should include("<span>visible</span>")
  }

  it should "preserve list order across structural mutations" in {
    val items  = ListProperty("a", "c")
    val cursor = new SsrRoot()

    Ssr.mountRoot(new ListRoot(items), cursor)
    cursor.collectHtml() should include(
      "<ul><!--ui:Foreach:start--><!--ui:ForeachItem:start--><li>a</li><!--ui:ForeachItem:end--><!--ui:ForeachItem:start--><li>c</li><!--ui:ForeachItem:end--><!--ui:Foreach:end--></ul>"
    )

    items.insert(1, "b")
    htmlText(cursor.collectHtml()) shouldBe "abc"

    items.removeAt(0)
    htmlText(cursor.collectHtml()) shouldBe "bc"

    items.update(1, "d")
    htmlText(cursor.collectHtml()) shouldBe "bd"
  }

  "Runtime.mount" should "roll back the host and component relation when composition fails" in {
    val cursor   = new SsrRoot()
    val root     = Ssr.mountRoot(new EmptyRoot(), cursor)
    var disposed = false

    val error = intercept[IllegalStateException] {
      Runtime.mount(new BrokenComponent(() => disposed = true), root)
    }

    error.getMessage shouldBe "compose failed"
    disposed shouldBe true
    root.children shouldBe empty
    cursor.collectHtml() shouldBe "<main></main>"
  }

  "Ssr.render" should "dispose the rendered component tree" in {
    var disposed = false

    val html = Ssr.render(
      new DisposableRoot(() => disposed = true)
    )

    html shouldBe "<main><span>rendered</span></main>"
    disposed shouldBe true
  }

  it should "dispose the component when composition fails" in {
    var disposed = false

    val error = intercept[IllegalStateException] {
      Ssr.render(
        new BrokenComponent(() => disposed = true)
      )
    }

    error.getMessage shouldBe "compose failed"
    disposed shouldBe true
  }

  it should "finish every cleanup and detach its state when one disposable fails" in {
    var laterCleanup = false
    val root         = Ssr.mountRoot(new FailingDisposeRoot(() => laterCleanup = true), new SsrRoot())

    val error = intercept[IllegalStateException](root.dispose())

    error.getMessage shouldBe "cleanup failed"
    laterCleanup shouldBe true
    root.isDisposed shouldBe true
    root.isBound shouldBe false
  }

  it should "dispose the component tree when HTML serialization fails" in {
    var disposed = false

    intercept[Throwable] {
      Ssr.render(
        new FailingRenderRoot(() => disposed = true)
      )
    }

    disposed shouldBe true
  }

  "DslLayer.renderInto" should "reject a component that is not mounted" in {
    val error = intercept[IllegalArgumentException](DslLayer.renderInto(new EmptyRoot()) {})
    error.getMessage should include("is not mounted")
  }

  private def htmlText(html: String): String =
    html.replaceAll("<[^>]+>", "")

  private final class ConditionalRoot(active: Property[Boolean]) extends ElementComponent {
    val tagName: String = "main"

    override def compose(): Unit =
      DslLayer.render(this) {
        when(active) {
          DslLayer.child(new Label("span", "visible")) {}
        }
      }
  }

  private final class ListRoot(items: ListProperty[String]) extends ElementComponent {
    val tagName: String = "ul"

    override def compose(): Unit =
      DslLayer.render(this) {
        foreach(items) { value =>
          DslLayer.child(new Label("li", value)) {}
        }
      }
  }

  private final class Label(val tagName: String, value: String) extends ElementComponent {
    override def compose(): Unit =
      Runtime.mount(new TextComponent(value), this)
  }

  private final class EmptyRoot extends ElementComponent {
    val tagName: String = "main"
  }

  private final class BrokenComponent(onDispose: () => Unit) extends ElementComponent {
    val tagName: String = "section"

    override def compose(): Unit = {
      own(Subscription.onClose(onDispose()))
      Runtime.mount(new Label("span", "partial"), this)
      throw new IllegalStateException("compose failed")
    }
  }

  private final class DisposableRoot(onDispose: () => Unit) extends ElementComponent {
    val tagName: String = "main"

    override def compose(): Unit = {
      own(Subscription.onClose(onDispose()))
      Runtime.mount(new Label("span", "rendered"), this)
    }
  }

  private final class FailingDisposeRoot(afterFailure: () => Unit) extends ElementComponent {
    val tagName: String = "main"

    override def compose(): Unit = {
      own(Subscription.onClose(throw new IllegalStateException("cleanup failed")))
      own(Subscription.onClose(afterFailure()))
    }
  }

  private final class FailingRenderRoot(onDispose: () => Unit) extends ElementComponent {
    val tagName: String = "main"

    override def compose(): Unit = {
      own(Subscription.onClose(onDispose()))
      host.insertChild(
        0,
        new SsrNode {
          override def renderHtml(): String =
            throw new IllegalStateException("HTML serialization failed")
        }
      )
    }
  }
}
