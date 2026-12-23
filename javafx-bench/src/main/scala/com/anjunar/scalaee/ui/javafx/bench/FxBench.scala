package com.anjunar.scalaee.ui.javafx.bench

// B-UI6 (ARCHITECTURE 17.2, 22.1): the JavaFX budgets against scala-jfx 0.1.0-SNAPSHOT. The program below the marker
// ran with the same text on scala-jfx; that copy and its runner are in the history up to 9d70100 (spikes/b-ui6-baseline,
// bench/).

import com.anjunar.scalaee.ui.component.Runtime
import com.anjunar.scalaee.ui.javafx.component.FxRuntime
import com.anjunar.scalaee.ui.javafx.control.data.TableView.{column, columnBound, tableView}
import com.anjunar.scalaee.ui.javafx.control.text.Label.label
import com.anjunar.scalaee.ui.javafx.layout.VBox

private object BenchRoots {
  def mount(): VBox = FxRuntime.mountRoot(new VBox)
}

/** A-UI6: the update of 1,000 bound labels with Property's holders in place of JavaFX's properties. scala-jfx has no
  * holders, so this row has no baseline; it is compared with the row above it.
  */
private object BenchExtras {
  def rounds(measure: (String, Int, Int, Int => Double) => String): Seq[String] = {
    val root = BenchRoots.mount()
    try {
      given VBox = root
      new javafx.scene.Scene(root.node, 800, 600)
      val holders = (0 until 1000).map(i => com.anjunar.scalaee.property.Property(s"value $i"))
      holders.foreach(h => label(h) {})
      root.node.applyCss()
      root.node.layout()
      val row = measure("update 1k holder labels", 200, 200, r => {
        val t0 = System.nanoTime()
        var i  = 0
        while (i < holders.size) {
          holders(i).set(s"value $i round $r")
          i += 1
        }
        (System.nanoTime() - t0) / 1e6
      })
      val last = root.node.getChildren.get(999).asInstanceOf[javafx.scene.control.Labeled].getText
      require(last == "value 999 round 399", s"holder labels do not follow: $last")
      Seq(row)
    } finally Runtime.unmount(root)
  }
}

// --- the program ---

import javafx.application.Platform
import javafx.beans.property.SimpleStringProperty
import javafx.collections.FXCollections
import javafx.scene.Scene
import javafx.scene.control.{Labeled, TableView as JfxTableView}

import java.util.concurrent.{CountDownLatch, TimeUnit}
import scala.jdk.CollectionConverters.*

object FxBench {

  final case class Row(id: Int, name: String, size: Long)

  private def mountRoot(): VBox = BenchRoots.mount()

  private def median(xs: Seq[Double]): Double = {
    val s = xs.sorted
    if (s.size % 2 == 1) s(s.size / 2) else (s(s.size / 2 - 1) + s(s.size / 2)) / 2
  }

  private def measure(name: String, warmups: Int, rounds: Int)(round: Int => Double): String = {
    val started = System.nanoTime()
    (0 until warmups).foreach(i => round(i))
    val ms = (0 until rounds).map(i => round(warmups + i))
    System.err.println(f"$name%-28s done after ${(System.nanoTime() - started) / 1e9}%.1f s")
    f"$name%-28s median ${median(ms)}%9.3f ms  min ${ms.min}%9.3f  max ${ms.max}%9.3f  (n=$rounds)"
  }

  private def layout(root: VBox): Unit = {
    root.node.applyCss()
    root.node.layout()
  }

  /** 10,000 labels mounted below a root that is already in a scene, then one CSS and layout pass. */
  private def mount10k(texts: IndexedSeq[String]): Double = {
    val t0   = System.nanoTime()
    val root = mountRoot()
    try {
      given VBox = root
      new Scene(root.node, 800, 600)
      var i = 0
      while (i < texts.size) {
        label(texts(i)) {}
        i += 1
      }
      layout(root)
      (System.nanoTime() - t0) / 1e6
    } finally Runtime.unmount(root)
  }

  /** 1,000 labels, each bound to its own JavaFX property; a round writes every property once. */
  private final class Update1k {
    val root: VBox                           = mountRoot()
    val props: IndexedSeq[SimpleStringProperty] = (0 until 1000).map(i => new SimpleStringProperty(s"value $i"))
    locally {
      given VBox = root
      new Scene(root.node, 800, 600)
      props.foreach(p => label(p) {})
      layout(root)
    }
    def round(r: Int, withLayout: Boolean): Double = {
      val t0 = System.nanoTime()
      var i  = 0
      while (i < props.size) {
        props(i).set(s"value $i round $r")
        i += 1
      }
      if (withLayout) layout(root)
      (System.nanoTime() - t0) / 1e6
    }
    def check(r: Int): Unit = {
      val texts = root.node.getChildren.asScala.collect { case l: Labeled => l.getText }
      require(texts.size == 1000 && texts(999) == s"value 999 round $r", s"labels do not follow: ${texts.lastOption}")
    }
    def dispose(): Unit = Runtime.unmount(root)
  }

  /** A TableView of 10,000 rows with three bound cells per row, scrolled from top to bottom a page at a time. */
  private final class Table10k {
    val root: VBox = mountRoot()
    val rows       = FXCollections.observableArrayList((0 until 10000).map(i => Row(i, s"name $i", i * 1024L))*)
    val table: JfxTableView[Row] = {
      given VBox = root
      new Scene(root.node, 800, 600)
      root.node.resize(800, 600)
      val view = tableView(rows) {
        column("Id") { (row: Row) => label(row.id.toString) {} }
        columnBound("Name") { row => label(row.map[String](_.name)) {} }
        columnBound("Size") { row => label(row.map[String](r => s"${r.size} B")) {} }
        columnBound("Kind") { row => label(row.map[String](r => if (r.id % 2 == 0) "even" else "odd")) {} }
      }
      view.node.setPrefSize(800, 600)
      layout(root)
      view.node
    }
    def round(): Double = {
      val t0  = System.nanoTime()
      var pos = 0
      while (pos < rows.size) {
        table.scrollTo(pos)
        layout(root)
        pos += 20
      }
      table.scrollTo(rows.size - 1)
      layout(root)
      val ms = (System.nanoTime() - t0) / 1e6
      table.scrollTo(0)
      layout(root)
      ms
    }
    /** After a scroll to the end, the last row the table shows is one of the last three, and its cells show that row. */
    def check(): Unit = {
      table.scrollTo(rows.size - 1)
      layout(root)
      layout(root)
      val shown = table.lookupAll(".table-row-cell").asScala.toSeq.collect {
        case row: javafx.scene.control.TableRow[?] if row.isVisible && !row.isEmpty => row
      }
      val last = shown.maxByOption(_.getIndex)
      val texts = last.toSeq.flatMap(_.lookupAll(".label").asScala).collect { case l: Labeled => l.getText }.toSet
      val index = last.fold(-1)(_.getIndex)
      require(
        index >= rows.size - 3 && texts.contains(s"name $index") && texts.contains(s"${index * 1024L} B"),
        s"cells do not show the last row: ${last.map(_.getIndex)} $texts"
      )
      table.scrollTo(0)
      layout(root)
    }
    def dispose(): Unit = Runtime.unmount(root)
  }

  def run(): Seq[String] = {
    val texts = (0 until 10000).map(i => s"label $i")
    val out   = Seq.newBuilder[String]
    out += measure("mount 10k labels", 15, 20)(_ => mount10k(texts))

    val update = new Update1k
    out += measure("update 1k bound labels", 200, 200)(r => update.round(r, withLayout = false))
    update.check(399)
    out += measure("update 1k + layout", 100, 100)(r => update.round(1000 + r, withLayout = true))
    update.dispose()
    out ++= BenchExtras.rounds((name, warmups, rounds, round) => measure(name, warmups, rounds)(round))

    val table = new Table10k
    table.check()
    out += measure("table 10k scroll", 5, 10)(_ => table.round())
    table.dispose()
    out.result()
  }

  def main(args: Array[String]): Unit = {
    val tag = if (args.nonEmpty) args(0) else "run"
    Platform.startup(() => ())
    Platform.setImplicitExit(false)
    val done                     = new CountDownLatch(1)
    @volatile var result: Either[Throwable, Seq[String]] = Left(new IllegalStateException("not run"))
    Platform.runLater { () =>
      result = try Right(run()) catch { case t: Throwable => Left(t) }
      done.countDown()
    }
    done.await(30, TimeUnit.MINUTES)
    val cpus = java.lang.Runtime.getRuntime.availableProcessors
    result match {
      case Right(lines) =>
        println(s"[$tag] processors=$cpus java=${System.getProperty("java.version")}")
        lines.foreach(l => println(s"[$tag] $l"))
      case Left(error) =>
        error.printStackTrace()
        Platform.exit()
        System.exit(1)
    }
    Platform.exit()
    System.exit(0)
  }
}
