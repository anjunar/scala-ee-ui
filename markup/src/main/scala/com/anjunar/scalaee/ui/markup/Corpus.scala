package com.anjunar.scalaee.ui.markup

import com.anjunar.scalaee.property.{ListProperty, Property}
import com.anjunar.scalaee.ui.browser.HydrationBoundary
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.dsl.DslLayer.{child, renderInto}
import com.anjunar.scalaee.ui.html.Anchor.*
import com.anjunar.scalaee.ui.html.Button.button
import com.anjunar.scalaee.ui.html.ClassDsl.*
import com.anjunar.scalaee.ui.html.Div
import com.anjunar.scalaee.ui.html.Div.div
import com.anjunar.scalaee.ui.html.Drawer.{drawer, drawerContent, drawerNavigation}
import com.anjunar.scalaee.ui.html.FetchComponent.fetch
import com.anjunar.scalaee.ui.html.Footer.footer
import com.anjunar.scalaee.ui.html.HBox.hbox
import com.anjunar.scalaee.ui.html.HeadEntry
import com.anjunar.scalaee.ui.html.Header.header
import com.anjunar.scalaee.ui.html.Heading.heading
import com.anjunar.scalaee.ui.html.Li.li
import com.anjunar.scalaee.ui.html.Paragraph.paragraph
import com.anjunar.scalaee.ui.html.Section.section
import com.anjunar.scalaee.ui.html.Span.span
import com.anjunar.scalaee.ui.html.StyleDsl.{css, style}
import com.anjunar.scalaee.ui.html.TextArea.textArea
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.html.Ul.ul
import com.anjunar.scalaee.ui.html.VBox.vbox
import com.anjunar.scalaee.ui.markup.Compat.*
import com.anjunar.scalaee.ui.ssr.SsrRoot
import com.anjunar.scalaee.ui.statement.{dynamic, foreach, foreachIndexed, when, Foreach}

import scala.concurrent.{ExecutionContext, Future}
import scala.scalajs.js

/** B-UI3 for the statements (UI2, step 4): S1's corpus of trees and mutations (A-UI3), on the 2.0 kernel. Every step
  * prints the server render's markup; the lines are compared with 1.1.7's (`markup/golden/markup-1.1.7.txt`, printed by
  * the same corpus compiled against 1.1.7's core in `spikes/s1-cursor`).
  *
  * The corpus is S1's, line for line, where the 2.0 API allows: state is Scala EE Property's (`removeAt` for 1.x's
  * `remove(index)`, `removeRange` for `remove(index, count)`, `insert(0, _)` for `prepend`), `foreachIndexed` hands a
  * holder of the index instead of an `Int` (F29), and 1.x's `keyedChildren(values)(key)(create)(update)` is the keyed
  * `foreach` over a holder of the sequence.
  */
object Corpus {

  private def show(scenario: String, step: String, root: SsrRoot): Unit =
    println(s"CMP|$scenario|$step|${root.collectHtml()}")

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
    val (root, _) = ssr {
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
    show("static", "mount", root)
  }

  private def condition(): Unit = {
    val active    = Property(true)
    val inner     = Property(false)
    val (root, _) = ssr {
      text("before") {}
      when(active) {
        span { text("on") {} }
        when(inner) { text("inner") {} }
      }
      text("after") {}
    }
    show("condition", "mount", root)
    active.set(false); show("condition", "off", root)
    active.set(true); show("condition", "on", root)
    inner.set(true); show("condition", "inner on", root)
    active.set(false); show("condition", "off again", root)
    inner.set(false); active.set(true); show("condition", "on, inner off", root)
  }

  private def foreachList(): Unit = {
    val items     = ListProperty("a", "c")
    val (root, _) = ssr { ul { foreach(items) { value => li { text(value) {} } } } }
    show("foreach", "mount", root)
    items.insert(1, "b"); show("foreach", "insert 1 b", root)
    items.removeAt(0); show("foreach", "remove 0", root)
    items.update(1, "d"); show("foreach", "update 1 d", root)
    items.add("e"); show("foreach", "add e", root)
    items.insertAll(1, Seq("x", "y")); show("foreach", "insertAll 1 x y", root)
    items.insert(0, "p"); show("foreach", "prepend p", root)
    items.removeRange(1, 3); show("foreach", "remove 1 2", root)
    items.setAll(Seq("q", "r")); show("foreach", "setAll q r", root)
    items.clear(); show("foreach", "clear", root)
    items.add("z"); show("foreach", "add z", root)
  }

  private def foreachNested(): Unit = {
    val flags                                = scala.collection.mutable.HashMap.empty[String, Property[Boolean]]
    def flag(key: String): Property[Boolean] = flags.getOrElseUpdate(key, Property(key == "b"))
    val items                                = ListProperty("a", "b", "c")
    val (root, _)                            = ssr {
      foreach(items) { value =>
        when(flag(value)) { span { text(value) {} } }
        text(s"[$value]") {}
      }
    }
    show("nested", "mount", root)
    flag("b").set(false); show("nested", "b off", root)
    items.insert(1, "n"); show("nested", "insert 1 n", root)
    flag("n").set(true); show("nested", "n on", root)
    items.removeAt(0); show("nested", "remove 0", root)
    flag("c").set(true); show("nested", "c on", root)
    items.insert(0, "f"); flag("f").set(true); show("nested", "insert 0 f, on", root)
  }

  private def foreachIndexedList(): Unit = {
    val items     = ListProperty("a", "b", "c")
    val (root, _) = ssr {
      ul { foreachIndexed(items) { (value, index) => li { text(index.map(i => s"$i:$value")) {} } } }
    }
    show("indexed", "mount", root)
    items.insert(1, "x"); show("indexed", "insert 1 x", root)
    items.removeAt(0); show("indexed", "remove 0", root)
    items.update(2, "y"); show("indexed", "update 2 y", root)
  }

  private def keyed(): Unit = {
    val first        = Property(Seq("k1", "k2"))
    val second       = Property(Seq("a", "b", "c"))
    val (root, main) = ssr {
      foreach(first, identity[String])(value => li { text(value) {} })
    }
    mountLater(main) {
      foreach(second, identity[String])(value => paragraph { text(value) {} })
    }
    show("keyed", "mount", root)
    second.set(Seq("c", "a", "d")); show("keyed", "c a d", root)
    second.set(Seq("d")); show("keyed", "d", root)
    second.set(Seq("x", "d", "y")); show("keyed", "x d y", root)
    second.set(Seq("y", "x")); show("keyed", "y x", root)
  }

  private def dynamicSwap(): Unit = {
    val current   = Property[AbstractComponent](new Element("b", "one"))
    val (root, _) = ssr {
      text("<") {}
      dynamic(current)
      text(">") {}
    }
    show("dynamic", "mount", root)
    current.set(new Element("i", "two")); show("dynamic", "two", root)
    current.set(new Element("u", "three")); show("dynamic", "three", root)
  }

  private def textareaAndBoundary(): Unit = {
    val (root, _) = ssr {
      textArea("a\nb") {}
      child(new HydrationBoundary[Unit]("section", _ => (), (_, _) => ())({ span { text("in") {} } })) {}
      textArea("") {}
    }
    show("textarea+boundary", "mount", root)
  }

  private def drawerSlots(): Unit = {
    val (root, _) = ssr {
      drawer {
        drawerNavigation { text("nav") {} }
        drawerContent { paragraph { text("content") {} } }
      }
    }
    show("drawer", "mount", root)
  }

  private def renderIntoLater(): Unit = {
    var target: Div = null
    val (root, _)   = ssr {
      target = div { text("first") {} }
      span {}
    }
    show("renderInto", "mount", root)
    renderInto(target) { span { text("late") {} } }
    show("renderInto", "span", root)
    renderInto(target) { when(Property(true)) { text("cond") {} } }
    show("renderInto", "condition", root)
  }

  /** A component mounted into a Foreach behind its back, then an item added after it. 1.1.7 puts the new item's host
    * after the stranger and its component before it; the 2.0 kernel derives the position from the children list, as
    * S1 did, so host and component agree (F8).
    */
  private def stranger(): Unit = {
    val items                 = ListProperty("a", "b")
    var list: Foreach[String] = null
    val (root, _)             = ssr { ul { list = foreach(items) { value => li { text(value) {} } } } }
    Runtime.mount(new Element("span", "stranger"), list)
    show("stranger", "mounted", root)
    items.add("c")
    show("stranger", "add c", root)
    println(s"CMP|stranger|add c, children|${list.children.map(_.getClass.getSimpleName).mkString(",")}")
  }
}

/** A-UI4 on Node.js: the server render's backend, so only the kernel's own work differs. S1's benchmark. */
object Bench {
  private val n = 10000

  private def leaves(): (Long, Long) = {
    val t0        = System.nanoTime()
    val (_, main) = ssr {
      var i = 0
      while (i < n) { span {}; i += 1 }
    }
    val t1 = System.nanoTime()
    Runtime.unmount(main)
    val t2 = System.nanoTime()
    (t1 - t0, t2 - t1)
  }

  private val edits = 200

  private def rows(): Seq[Long] = {
    val items     = ListProperty.from((0 until n).map(_.toString))
    val t0        = System.nanoTime()
    val (_, main) = ssr { ul { foreach(items) { value => li { text(value) {} } } } }
    val t1        = System.nanoTime()
    var i         = 0
    while (i < edits) { items.insert(0, "f"); i += 1 }
    val t2 = System.nanoTime()
    i = 0
    while (i < edits) { items.insert(items.size / 2, "m"); i += 1 }
    val t3 = System.nanoTime()
    i = 0
    while (i < edits) { items.removeAt(0); i += 1 }
    val t4 = System.nanoTime()
    Runtime.unmount(main)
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
    val l               = (1 to 21).map(_ => leaves())
    val r               = (1 to 21).map(_ => rows())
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
        // A Scala.js main receives no arguments: the command line is Node's own.
        if (js.Dynamic.global.process.argv.asInstanceOf[js.Array[String]].contains("bench")) Bench.run()
      }
      .failed
      .foreach(error => println(s"CMP|FAILED|$error"))
  }
}
