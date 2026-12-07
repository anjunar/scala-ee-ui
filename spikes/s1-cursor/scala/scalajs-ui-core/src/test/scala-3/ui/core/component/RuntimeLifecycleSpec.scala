package ui.core.component

import ui.core.dsl.DslLayer
import ui.core.layout.{Condition, TextComponent}
import ui.core.render.{CommentNode, Cursor, HostElement, HostNode, SsrCursor, TextNode}
import ui.core.state.{Disposable, ListProperty, Property}
import ui.core.statement.Foreach
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import scala.scalajs.js

class RuntimeLifecycleSpec extends AnyFlatSpec with Matchers {

  "dynamic mount points" should "insert after an initially hydrated-style composition" in {
    val active = Property(true)
    val cursor = new SsrCursor()

    Runtime.mountRoot(new ConditionalRoot(active), cursor)
    cursor.collectHtml() should include("<span>visible</span>")

    active.set(false)
    cursor.collectHtml() should not include "<span>visible</span>"

    active.set(true)
    cursor.collectHtml() should include("<span>visible</span>")
  }

  it should "preserve list order across structural mutations" in {
    val items  = ListProperty(js.Array("a", "c"))
    val cursor = new SsrCursor()

    Runtime.mountRoot(new ListRoot(items), cursor)
    cursor.collectHtml() should include(
      "<ul><!--ui:Foreach:start--><!--ui:ForeachItem:start--><li>a</li><!--ui:ForeachItem:end--><!--ui:ForeachItem:start--><li>c</li><!--ui:ForeachItem:end--><!--ui:Foreach:end--></ul>"
    )

    items.insert(1, "b")
    htmlText(cursor.collectHtml()) shouldBe "abc"

    items.remove(0)
    htmlText(cursor.collectHtml()) shouldBe "bc"

    items.update(1, "d")
    htmlText(cursor.collectHtml()) shouldBe "bd"
  }

  "Runtime.mount" should "roll back the host and component relation when composition fails" in {
    val cursor      = new SsrCursor()
    val root        = Runtime.mountRoot(new EmptyRoot(), cursor)
    var disposed    = false

    val error = intercept[IllegalStateException] {
      Runtime.mount(new BrokenComponent(() => disposed = true), root)
    }

    error.getMessage shouldBe "compose failed"
    disposed shouldBe true
    root.children shouldBe empty
    cursor.collectHtml() shouldBe "<main></main>"
  }

  "Runtime.renderToString" should "dispose the rendered component tree" in {
    var disposed = false

    val html = Runtime.renderToString(
      new DisposableRoot(() => disposed = true)
    )

    html shouldBe "<main><span>rendered</span></main>"
    disposed shouldBe true
  }

  it should "dispose the component when composition fails" in {
    var disposed = false

    val error = intercept[IllegalStateException] {
      Runtime.renderToString(
        new BrokenComponent(() => disposed = true)
      )
    }

    error.getMessage shouldBe "compose failed"
    disposed shouldBe true
  }

  it should "finish every cleanup and detach its state when one disposable fails" in {
    var laterCleanup = false
    val root = Runtime.mountRoot(new FailingDisposeRoot(() => laterCleanup = true), new SsrCursor())

    val error = intercept[IllegalStateException](root.dispose())

    error.getMessage shouldBe "cleanup failed"
    laterCleanup shouldBe true
    root.isDisposed shouldBe true
    root.isBound shouldBe false
  }

  "AbstractComponent.removeDisposable" should "take a registration back without running it" in {
    val root    = Runtime.mountRoot(new EmptyRoot, new SsrCursor())
    var removed = 0
    var kept    = 0
    val taken   = Disposable { removed += 1 }
    root.addDisposable(taken)
    root.addDisposable(Disposable { kept += 1 })

    root.removeDisposable(taken)
    removed shouldBe 0

    root.dispose()
    removed shouldBe 0
    kept shouldBe 1
  }

  it should "dispose the component tree when HTML serialization fails" in {
    var disposed = false

    intercept[Throwable] {
      Runtime.renderToString(
        new FailingRenderRoot(() => disposed = true)
      )
    }

    disposed shouldBe true
  }

  "DslLayer.child" should "reuse the content cursor created during mounting" in {
    // S1: the cursor can no longer be handed to `child`; the counting cursor is the root target, and
    // every cursor derived from it counts into the same counter.
    val counter = new SubCounter
    val parent  = Runtime.mountRoot(new EmptyRoot(), new CountingCursor(new SsrCursor(), counter))
    val before  = counter.subCalls

    given AbstractComponent = parent

    DslLayer.child(new EmptySection()) {}

    (counter.subCalls - before) shouldBe 1
  }

  "DslLayer.renderInto" should "insert through the resolved content cursor once hydration completed" in {
    val ssr    = new SsrCursor()
    val cursor = new HydrationLikeCursor(ssr)
    val root   = Runtime.mountRoot(new EmptyRoot(), cursor)

    cursor.completeHydration()

    // The raw composition cursor has no server nodes left to claim; only its `fresh` resolution
    // may insert now.
    DslLayer.renderInto(root) {
      Runtime.mount(new Label("span", "late"), summon[AbstractComponent])
    }

    ssr.collectHtml() shouldBe "<main><span>late</span></main>"
  }

  it should "reject a component that is not mounted" in {
    val error = intercept[IllegalStateException](DslLayer.renderInto(new EmptyRoot()) {})
    error.getMessage should include("has no mounted content cursor")
  }

  private def htmlText(html: String): String =
    html.replaceAll("<[^>]+>", "")

  private final class ConditionalRoot(active: Property[Boolean]) extends AbstractComponent {
    override val tagName: String = "main"

    override def compose(): Unit =
      Runtime.mount(
        new Condition(active, () => new Label("span", "visible")),
        this
      )
  }

  private final class ListRoot(items: ListProperty[String]) extends AbstractComponent {
    override val tagName: String = "ul"

    override def compose(): Unit =
      DslLayer.render(this) {
        Foreach.foreach(items) { value =>
          DslLayer.child(new Label("li", value)) {}
        }
      }
  }

  private final class Label(override val tagName: String, value: String) extends AbstractComponent {
    override def compose(): Unit =
      Runtime.mount(new TextComponent(value), this)
  }

  private final class EmptyRoot extends AbstractComponent {
    override val tagName: String = "main"
  }

  private final class EmptySection extends AbstractComponent {
    override val tagName: String = "section"
  }

  private final class BrokenComponent(onDispose: () => Unit) extends AbstractComponent {
    override val tagName: String = "section"

    override def compose(): Unit = {
      addDisposable(Disposable(onDispose()))
      Runtime.mount(new Label("span", "partial"), this)
      throw new IllegalStateException("compose failed")
    }
  }

  private final class DisposableRoot(onDispose: () => Unit) extends AbstractComponent {
    override val tagName: String = "main"

    override def compose(): Unit = {
      addDisposable(Disposable(onDispose()))
      Runtime.mount(new Label("span", "rendered"), this)
    }
  }

  private final class FailingDisposeRoot(afterFailure: () => Unit) extends AbstractComponent {
    override val tagName: String = "main"

    override def compose(): Unit = {
      addDisposable(Disposable(throw new IllegalStateException("cleanup failed")))
      addDisposable(Disposable(afterFailure()))
    }
  }

  private final class FailingRenderRoot(onDispose: () => Unit) extends AbstractComponent {
    override val tagName: String = "main"

    override def compose(): Unit = {
      addDisposable(Disposable(onDispose()))
      host.insertChild(
        0,
        new HostNode {
          override def renderHtml(): String =
            throw new IllegalStateException("HTML serialization failed")
        }
      )
    }
  }

  /** Stands in for HydratingCursor, which needs a DOM the test environment lacks. Claims come from
    * the delegate until the session completes; afterwards a claim faults like an exhausted
    * hydration range, and only `fresh`/`insertion` may insert.
    */
  private final class HydrationLikeCursor(delegate: Cursor, session: HydrationLikeSession)
      extends Cursor {
    def this(delegate: Cursor) = this(delegate, new HydrationLikeSession)

    override def supportsAnchors: Boolean        = delegate.supportsAnchors
    override def isHydrating: Boolean            = !session.completed
    override def parentHost: Option[HostElement] = delegate.parentHost
    override def completeHydration(): Unit       = session.completed = true
    override def insertion: Cursor               = delegate
    override def fresh: Cursor                   = if (session.completed) insertion else this

    override def claimElement(tag: String): HostElement  = claim(delegate.claimElement(tag))
    override def claimText(initial: String): TextNode    = claim(delegate.claimText(initial))
    override def claimComment(text: String): CommentNode = claim(delegate.claimComment(text))

    override def sub(host: HostElement): Cursor =
      new HydrationLikeCursor(delegate.sub(host), session)

    override def before(node: HostNode): Cursor = delegate.before(node)

    private def claim[N](node: => N): N =
      if (session.completed)
        throw new IllegalStateException("Hydration fault: There is no further DOM node.")
      else node
  }

  private final class HydrationLikeSession {
    var completed = false
  }

  private final class SubCounter {
    var subCalls = 0
  }

  private final class CountingCursor(delegate: Cursor, counter: SubCounter) extends Cursor {

    override def supportsAnchors: Boolean        = delegate.supportsAnchors
    override def isHydrating: Boolean            = true
    override def parentHost: Option[HostElement] = delegate.parentHost

    override def claimElement(tag: String): HostElement  = delegate.claimElement(tag)
    override def claimText(initial: String): TextNode    = delegate.claimText(initial)
    override def claimComment(text: String): CommentNode = delegate.claimComment(text)

    override def sub(host: HostElement): Cursor = {
      counter.subCalls += 1
      new CountingCursor(delegate.sub(host), counter)
    }

    override def before(node: HostNode): Cursor = delegate.before(node)
  }
}
