package com.anjunar.scalaee.ui.browsertests

import com.anjunar.scalaee.property.{ListProperty, Property}
import com.anjunar.scalaee.ui.browser.{HydratingRoot, UiBrowser}
import com.anjunar.scalaee.ui.chart.CartesianChart.*
import com.anjunar.scalaee.ui.chart.ChartAxis.*
import com.anjunar.scalaee.ui.chart.ChartSeries.*
import com.anjunar.scalaee.ui.chart.{CartesianChart, Curve, LegendPosition}
import com.anjunar.scalaee.ui.component.{AbstractComponent, AbstractCustomComponent, Runtime}
import com.anjunar.scalaee.ui.ssr.UiServer
import org.scalajs.dom

import java.time.LocalDate
import scala.scalajs.js
import scala.scalajs.js.JSConverters.JSRichOption
import scala.scalajs.js.annotation.{JSExport, JSExportTopLevel}

/** Test application only (test/charts.spec.mjs): charts made in the browser, and the same ones from a server. */
@JSExportTopLevel("chartFixtures")
object ChartFixtures {
  private final case class Sale(month: String, revenue: Double, plan: Double)
  private final case class Visit(day: LocalDate, visitors: Option[Int], orders: Int)
  private final case class Sample(at: Double, value: Double)

  private val year = Vector("Jan" -> (82, 90), "Feb" -> (95, 100), "Mar" -> (120, 110), "Apr" -> (110, 120),
    "May" -> (134, 130), "Jun" -> (151, 140), "Jul" -> (146, 150), "Aug" -> (128, 150), "Sep" -> (160, 160),
    "Oct" -> (172, 165), "Nov" -> (158, 170), "Dec" -> (190, 180)).map { case (month, (revenue, plan)) => Sale(month, revenue, plan) }

  private final class State {
    val sales                     = ListProperty(year*)
    val isShown: Property[Boolean] = Property(true)
    var picked: Option[String]    = None
  }
  private var state                    = new State
  private var page: AbstractComponent  = null
  private var hydration: HydratingRoot = null

  private def chart(kind: String, state: State)(using AbstractComponent): CartesianChart[?] = kind match {
    case "months" =>
      cartesianChart(state.sales) {
        caption = "Revenue and plan by month"
        xAxis(_.month) {}
        yAxis { axisTitle = "EUR" }
        barSeries("Revenue", _.revenue) { seriesVisible = state.isShown }
        lineSeries("Plan", _.plan) {}
      }
    case "pick" =>
      cartesianChart(state.sales) {
        caption = "Revenue"
        xAxis(_.month) {}
        barSeries("Revenue", _.revenue) {}
        onPick(slot => state.picked = Some(s"${slot.index} ${slot.label} ${slot.values.map(_.text).mkString}"))
      }
    case "days" =>
      val days = Property((0 until 60).map { index =>
        Visit(LocalDate.of(2026, 1, 15).plusDays(index), Option.when(index < 20 || index > 24)(100 + index * 3 % 40), 20 + index % 7)
      })
      cartesianChart(days) {
        caption = "Visitors"
        legendPosition = LegendPosition.Right
        xAxis(_.day) { gridLines = true }
        lineSeries("Visitors", _.visitors) { curve = Curve.Smooth }
        lineSeries("Orders", _.orders) { curve = Curve.Step }
      }
    case "numbers" =>
      val samples = Property((0 to 8).map(index => Sample(index * 2.5, (index - 4) * 1.5)))
      cartesianChart(samples) {
        caption = "Samples"
        legendPosition = LegendPosition.Top
        xAxis(_.at) { axisTitle = "Seconds" }
        yAxis { axisMin = -4 }
        lineSeries("Value", _.value) {}
      }
    case "losses" =>
      val results = Property(Vector(Sale("North", 12, -5), Sale("East", -8, 14), Sale("South", 20, 3), Sale("West", -3, -11)))
      cartesianChart(results) {
        caption = "Results"
        xAxis(_.month) { gridLines = true }
        barSeries("2025", _.revenue) {}
        barSeries("2026", _.plan) {}
      }
  }

  private final class Page(kind: String, state: State) extends AbstractCustomComponent {
    override def compose(): Unit = chart(kind, state)(using this)
  }

  /** What a server writes; on Node.js the test server's. */
  @JSExport def html(kind: String): String = UiServer.renderToString()(new Page(kind, new State))

  @JSExport def mount(target: dom.Element, kind: String): Unit = {
    state = new State
    page = UiBrowser.render(target)(new Page(kind, state))
  }
  @JSExport def hydrate(target: dom.Element, kind: String): Unit = {
    state = new State
    hydration = new HydratingRoot(target)
    page = Runtime.mountRoot(new Page(kind, state), hydration, UiBrowser.environment())
    hydration.completeHydration()
  }
  @JSExport def revenue(index: Int, value: Double): Unit = state.sales.update(index, state.sales(index).copy(revenue = value))
  @JSExport def add(month: String, revenue: Double, plan: Double): Unit = state.sales.add(Sale(month, revenue, plan))
  @JSExport def removeFirst(): Unit                      = state.sales.removeAt(0)
  @JSExport def showRevenue(on: Boolean): Unit           = state.isShown.set(on)
  @JSExport def picked(): js.UndefOr[String]             = state.picked.orUndefined
  @JSExport def dispose(): Unit                          = Runtime.unmount(page)
}
