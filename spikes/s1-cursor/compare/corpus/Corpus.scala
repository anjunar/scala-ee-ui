package s1compare

import s1compare.Compat.*
import ui.core.component.{AbstractComponent, HydrationBoundary, Runtime}
import ui.core.dsl.ClassDsl.*
import ui.core.dsl.DslLayer.{child, renderInto}
import ui.core.document.HeadEntry
import ui.core.dsl.StyleDsl.{css, style}
import ui.core.layout.Anchor.*
import ui.core.layout.Button.button
import ui.core.layout.Condition.when
import ui.core.layout.Div
import ui.core.layout.Div.div
import ui.core.layout.Drawer.{drawer, drawerContent, drawerNavigation}
import ui.core.layout.FetchComponent.fetch
import ui.core.layout.Footer.footer
import ui.core.layout.HBox.hbox
import ui.core.layout.Header.header
import ui.core.layout.Heading.heading
import ui.core.layout.Li.li
import ui.core.layout.Paragraph.paragraph
import ui.core.layout.Section.section
import ui.core.layout.Span.span
import ui.core.layout.TextArea.textArea
import ui.core.layout.TextComponent.text
import ui.core.layout.Ul.ul
import ui.core.layout.VBox.vbox
import ui.core.render.SsrCursor
import ui.core.state.{ListProperty, Property}
import ui.core.statement.DynamicComponentRenderer.dynamic
import ui.core.statement.Foreach
import ui.core.statement.Foreach.{foreach, foreachIndexed}
import ui.core.statement.KeyedChildren
import ui.core.statement.KeyedChildren.keyedChildren

import scala.concurrent.{ExecutionContext, Future}
import scala.scalajs.js

/** A-UI3: one corpus of trees and mutations, compiled unchanged against 1.1.7's core and against S1's.
  * Every step prints the server render's markup; the two outputs must be equal line for line. Only
  * `Compat` differs between the two programs.
  */
object Corpus {

  private def show(scenario: String, step: String, cursor: SsrCursor): Unit =
    println(s"CMP|$scenario|$step|${cursor.collectHtml()}")

  def sync(): Unit = {
    static()
    condition()
    foreachList()
    foreachNested()
    foreachIndexedList()
    keyed()
    dynamicSwap()
    textareaAndBoundary()
    drawerSlots()
    renderIntoLater()
    stranger()
  }

  def async()(using ExecutionContext): Future[Unit] =
    for {
      loaded <- renderAsync {
                  text("[") {}
                  fetch(() => Future.successful("loaded"))(value => span { text(value) {} })(error =>
                    text(error.getMessage) {}
                  )
                  text("]") {}
                }
      _ = println(s"CMP|fetch|loaded|$loaded")
      failed <- renderAsync {
                  fetch[String](() => Future.failed(new IllegalStateException("boom")))(value =>
                    text(value) {}
                  )(error => span { text(error.getMessage) {} })
                }
      _ = println(s"CMP|fetch|failed|$failed")
      document <- renderDocumentAsync(documentEntries) {
                    div {
                      classes = "root"
                      heading(1) { text("Demo") {} }
                      fetch(() => Future.successful(Seq("1.1.7", "2.0.0")))(releases =>
                        ul { releases.foreach(release => li { text(release) {} }) }
                      )(error => text(error.getMessage) {})
                      when(Property(false)) { paragraph { text("details") {} } }
                    }
                  }
      _ = println(s"CMP|document|async|$document")
    } yield ()

  /** A whole document's head (added in UI2 for the demo page): the escaping of text and attributes, raw script text,
    * a JSON-LD payload that contains its own closing tag, and the order of first registration.
    */
  private def documentEntries: Seq[HeadEntry] = Seq(
    HeadEntry.charset(),
    HeadEntry.title("Demo & <Tests>"),
    HeadEntry.meta("description", "\"State\" & <late> content"),
    HeadEntry.property("og:title", "Demo"),
    HeadEntry.link("canonical", "https://example.com/demo?a=1&b=2"),
    HeadEntry.jsonLd("ld", """{"name":"</script><b>"}"""),
    HeadEntry.inlineScript("inline", "if (1 < 2 && true) console.log('<ok>')"),
    HeadEntry.script("script:boot", "/boot.js", "type" -> "module")
  )

  private def static(): Unit = {
    val (cursor, _) = ssr {
      header { heading(1) { text("Title") {} } }
      section {
        classes = Seq("a", "b")
        style { css("color", "red") }
        paragraph {
          text("one") {}
          span { text("two") {} }
          text("three") {}
        }
        ul {
          li { text("x") {} }
          li { anchor("link") { href = "/x" } }
        }
        hbox {
          button("ok") {}
          vbox { text("v") {} }
        }
      }
      footer {}
    }
    show("static", "mount", cursor)
  }

  private def condition(): Unit = {
    val active      = Property(true)
    val inner       = Property(false)
    val (cursor, _) = ssr {
      text("before") {}
      when(active) {
        span { text("on") {} }
        when(inner) { text("inner") {} }
      }
      text("after") {}
    }
    show("condition", "mount", cursor)
    active.set(false); show("condition", "off", cursor)
    active.set(true); show("condition", "on", cursor)
    inner.set(true); show("condition", "inner on", cursor)
    active.set(false); show("condition", "off again", cursor)
    inner.set(false); active.set(true); show("condition", "on, inner off", cursor)
  }

  private def foreachList(): Unit = {
    val items       = ListProperty(js.Array("a", "c"))
    val (cursor, _) = ssr { ul { foreach(items) { value => li { text(value) {} } } } }
    show("foreach", "mount", cursor)
    items.insert(1, "b"); show("foreach", "insert 1 b", cursor)
    items.remove(0); show("foreach", "remove 0", cursor)
    items.update(1, "d"); show("foreach", "update 1 d", cursor)
    items.addOne("e"); show("foreach", "add e", cursor)
    items.insertAll(1, Seq("x", "y")); show("foreach", "insertAll 1 x y", cursor)
    items.prepend("p"); show("foreach", "prepend p", cursor)
    items.remove(1, 2); show("foreach", "remove 1 2", cursor)
    items.setAll(Seq("q", "r")); show("foreach", "setAll q r", cursor)
    items.clear(); show("foreach", "clear", cursor)
    items.addOne("z"); show("foreach", "add z", cursor)
  }

  private def foreachNested(): Unit = {
    val flags                       = scala.collection.mutable.HashMap.empty[String, Property[Boolean]]
    def flag(key: String): Property[Boolean] = flags.getOrElseUpdate(key, Property(key == "b"))
    val items                       = ListProperty(js.Array("a", "b", "c"))
    val (cursor, _)                 = ssr {
      foreach(items) { value =>
        when(flag(value)) { span { text(value) {} } }
        text(s"[$value]") {}
      }
    }
    show("nested", "mount", cursor)
    flag("b").set(false); show("nested", "b off", cursor)
    items.insert(1, "n"); show("nested", "insert 1 n", cursor)
    flag("n").set(true); show("nested", "n on", cursor)
    items.remove(0); show("nested", "remove 0", cursor)
    flag("c").set(true); show("nested", "c on", cursor)
    items.insert(0, "f"); flag("f").set(true); show("nested", "insert 0 f, on", cursor)
  }

  private def foreachIndexedList(): Unit = {
    val items       = ListProperty(js.Array("a", "b", "c"))
    val (cursor, _) = ssr { ul { foreachIndexed(items) { (value, index) => li { text(s"$index:$value") {} } } } }
    show("indexed", "mount", cursor)
    items.insert(1, "x"); show("indexed", "insert 1 x", cursor)
    items.remove(0); show("indexed", "remove 0", cursor)
    items.update(2, "y"); show("indexed", "update 2 y", cursor)
  }

  private def keyed(): Unit = {
    val (cursor, root) = ssr {
      keyedChildren(Seq("k1", "k2"))(identity)(value => new Element("li", value))((element, value) =>
        element.text.setText(value)
      )
    }
    val group = mountLater(
      new KeyedChildren[String, String, Element](
        Seq("a", "b", "c"),
        identity,
        value => new Element("p", value),
        (element, value) => element.text.setText(value)
      ),
      root
    )
    show("keyed", "mount", cursor)
    group.setItems(Seq("c", "a", "d")); show("keyed", "c a d", cursor)
    group.setItems(Seq("d")); show("keyed", "d", cursor)
    group.setItems(Seq("x", "d", "y")); show("keyed", "x d y", cursor)
    group.setItems(Seq("y", "x")); show("keyed", "y x", cursor)
  }

  private def dynamicSwap(): Unit = {
    val current     = Property[AbstractComponent](new Element("b", "one"))
    val (cursor, _) = ssr {
      text("<") {}
      dynamic(current)
      text(">") {}
    }
    show("dynamic", "mount", cursor)
    current.set(new Element("i", "two")); show("dynamic", "two", cursor)
    current.set(new Element("u", "three")); show("dynamic", "three", cursor)
  }

  private def textareaAndBoundary(): Unit = {
    val (cursor, _) = ssr {
      textArea("a\nb") {}
      child(new HydrationBoundary[Unit]("section", _ => (), (_, _) => ())({ span { text("in") {} } })) {}
      textArea("") {}
    }
    show("textarea+boundary", "mount", cursor)
  }

  private def drawerSlots(): Unit = {
    val (cursor, _) = ssr {
      drawer {
        drawerNavigation { text("nav") {} }
        drawerContent { paragraph { text("content") {} } }
      }
    }
    show("drawer", "mount", cursor)
  }

  private def renderIntoLater(): Unit = {
    var target: Div = null
    val (cursor, _) = ssr {
      target = div { text("first") {} }
      span {}
    }
    show("renderInto", "mount", cursor)
    renderInto(target) { span { text("late") {} } }
    show("renderInto", "span", cursor)
    renderInto(target) { when(Property(true)) { text("cond") {} } }
    show("renderInto", "condition", cursor)
  }

  /** A component mounted into a Foreach behind its back, then an item added after it. 1.1.7 puts the
    * new item's host after the stranger and its component before it; S1 derives the position from
    * the children list, so host and component agree. The last two lines are expected to differ.
    */
  private def stranger(): Unit = {
    val items                     = ListProperty(js.Array("a", "b"))
    var list: Foreach[String]     = null
    val (cursor, _)               = ssr { ul { list = foreach(items) { value => li { text(value) {} } } } }
    mountLater(new Element("span", "stranger"), list)
    show("stranger", "mounted", cursor)
    items.addOne("c")
    show("stranger", "add c", cursor)
    println(s"CMP|stranger|add c, children|${list.children.map(_.getClass.getSimpleName).mkString(",")}")
  }
}

/** A-UI4 on Node.js: the server render's backend, so only the core's own work differs. */
object Bench {
  private val n = 10000

  private def leaves(): (Long, Long) = {
    val t0        = System.nanoTime()
    val (_, root) = ssr {
      var i = 0
      while (i < n) { span {}; i += 1 }
    }
    val t1 = System.nanoTime()
    Runtime.unmount(root)
    val t2 = System.nanoTime()
    (t1 - t0, t2 - t1)
  }

  private val edits = 200

  private def rows(): Seq[Long] = {
    val items     = ListProperty(js.Array((0 until n).map(_.toString)*))
    val t0        = System.nanoTime()
    val (_, root) = ssr { ul { foreach(items) { value => li { text(value) {} } } } }
    val t1        = System.nanoTime()
    var i         = 0
    while (i < edits) { items.insert(0, "f"); i += 1 }
    val t2 = System.nanoTime()
    i = 0
    while (i < edits) { items.insert(items.length / 2, "m"); i += 1 }
    val t3 = System.nanoTime()
    i = 0
    while (i < edits) { items.remove(0); i += 1 }
    val t4 = System.nanoTime()
    Runtime.unmount(root)
    val t5 = System.nanoTime()
    Seq(t1 - t0, t2 - t1, t3 - t2, t4 - t3, t5 - t4)
  }

  private def median(xs: Seq[Long]): Long = xs.sorted.apply(xs.length / 2)

  /** Calibration, no kernel involved: the edits a row makes in its parent's node list (three nodes per row in a list
    * of 3n), on a bare buffer. It tells the library's and the linker's share of the edit costs from the kernel's.
    */
  private def buffer(): (Long, Long) = {
    val nodes = scala.collection.mutable.ArrayBuffer.fill[AnyRef](3 * n)(new Object)
    val node  = new Object
    val t0    = System.nanoTime()
    var i     = 0
    while (i < 3 * edits) { nodes.insert(0, node); i += 1 }
    val t1 = System.nanoTime()
    i = 0
    while (i < 3 * edits) { nodes.remove(0); i += 1 }
    val t2 = System.nanoTime()
    (t1 - t0, t2 - t1)
  }

  def run(): Unit = {
    for (_ <- 1 to 15) { leaves(); rows(); buffer() }
    val l = (1 to 21).map(_ => leaves())
    val r = (1 to 21).map(_ => rows())
    def col(index: Int) = median(r.map(_(index)))
    println(s"BENCH|${Compat.name}|leaves|mount ${median(l.map(_._1)) / n} ns, unmount ${median(l.map(_._2)) / n} ns per component ($n)")
    println(
      s"BENCH|${Compat.name}|foreach|mount ${col(0) / n} ns, unmount ${col(4) / n} ns per row ($n); " +
        s"insert at 0 ${col(1) / edits} ns, insert in the middle ${col(2) / edits} ns, remove at 0 ${col(3) / edits} ns per edit"
    )
    val b = (1 to 21).map(_ => buffer())
    println(
      s"BENCH|${Compat.name}|buffer|insert at 0 ${median(b.map(_._1)) / edits} ns, remove at 0 ${median(b.map(_._2)) / edits} ns per edit (three nodes in ${3 * n})"
    )
  }
}

object Main
 {
  def main(args: Array[String]): Unit = {
    given ExecutionContext = scala.scalajs.concurrent.JSExecutionContext.queue
    Corpus.sync()
    Corpus
      .async()
      .map { _ =>
        println("CMP|done")
        Bench.run()
      }
      .failed
      .foreach(error => println(s"CMP|FAILED|$error"))
  }
}
