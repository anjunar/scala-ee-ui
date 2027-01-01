package app.pages

import app.components.Showcase.*
import com.anjunar.scalaee.property.{ListProperty, Property, ReadOnlyProperty, Subscription, computed}
// Everything a page usually imports, by wildcard and unqualified: the chart's names have to live beside the styles',
// the classes', the attributes' and the events'.
import com.anjunar.scalaee.ui.chart.CartesianChart.*
import com.anjunar.scalaee.ui.chart.ChartAxis.*
import com.anjunar.scalaee.ui.chart.ChartSeries.*
import com.anjunar.scalaee.ui.chart.{ChartSlot, Curve, LegendPosition}
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.html.AttributeDsl.*
import com.anjunar.scalaee.ui.html.Button.button
import com.anjunar.scalaee.ui.html.ClassDsl.*
import com.anjunar.scalaee.ui.html.Div.div
import com.anjunar.scalaee.ui.html.EventDsl.*
import com.anjunar.scalaee.ui.html.HBox.hbox
import com.anjunar.scalaee.ui.html.StyleDsl.*
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.html.VBox.vbox
import com.anjunar.scalaee.ui.i18n.{I18nRuntime, RuntimeMessage, i18n}
import com.anjunar.scalaee.ui.statement.when
import org.scalajs.dom

import java.time.LocalDate

object ChartPage {
  final case class Sale(month: Int, revenue: Double, plan: Double)
  final case class Result(region: String, before: Double, now: Double)
  final case class Visit(day: LocalDate, visitors: Option[Int], orders: Int)
  final case class Sample(second: Int, load: Double, memory: Double)

  private val months = Map(
    "de" -> Vector("Jan", "Feb", "Mär", "Apr", "Mai", "Jun", "Jul", "Aug", "Sep", "Okt", "Nov", "Dez"),
    "en" -> Vector("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
  )

  private val sales = Vector(82, 95, 120, 110, 134, 151, 146, 128, 160, 172, 158, 190)
    .zip(Vector(90, 100, 110, 120, 130, 140, 150, 150, 160, 165, 170, 180))
    .zipWithIndex
    .map { case ((revenue, plan), index) => Sale(index + 1, revenue, plan) }

  private val results =
    Vector(Result("North", 12, -5), Result("East", -8, 14), Result("South", 20, 3), Result("West", -3, 11))

  // The counter failed from the 21st to the 25th day.
  private val visits = Vector.tabulate(60) { index =>
    val wave = Math.sin(index / 5.0) * 30
    Visit(
      LocalDate.of(2026, 1, 15).plusDays(index),
      Option.when(index < 20 || index > 24)((120 + index + wave).toInt),
      (40 + index / 3 - wave / 3).toInt
    )
  }

  private def sampleAt(second: Int): Sample =
    Sample(second, 45 + 30 * Math.sin(second / 4.0) + 12 * Math.sin(second * 1.7), 52 + 9 * Math.sin(second / 11.0))

  def render()(using AbstractComponent): Unit =
    showcasePage(i18n"Charts", i18n"Lines, bars, or both, on the server and in the browser.") {
      vbox {
        style { gap = "34px" }

        sectionIntro(
          i18n"Data",
          i18n"A chart follows its rows like any other part of the page.",
          i18n"The drawing is SVG, the texts are HTML, and the browser lays both out. The server sends the finished chart, and its tooltips work before any JavaScript runs."
        )

        componentShowcase(
          i18n"Bars and a line",
          i18n"Each month has its bar, and the plan goes over them. A hidden series leaves its colour and its place to nobody."
        ) { together() }

        componentShowcase(
          i18n"Bars alone",
          i18n"Two series side by side, with losses below the zero line. Choose a region by a click or with Tab and Enter."
        ) { bars() }

        componentShowcase(
          i18n"Lines alone",
          i18n"A date has its place on a line of time. Where the counter failed the line is broken, for nobody knows the values there."
        ) { lines() }

        componentShowcase(
          i18n"Live",
          i18n"A new value every second, and the oldest one goes. Only what has changed is written."
        ) { live() }

        apiSection(
          i18n"Contextual DSL",
          i18n"The rows are a property of the application. The type of the x values decides what the axis is."
        ) {
          codeBlock(
            "scala",
            """val sales = ListProperty(rows*)

cartesianChart(sales) {
  caption = i18n"Revenue and plan by month"
  xAxis(_.month) {}
  yAxis { axisTitle = i18n"Thousand euros" }
  barSeries(i18n"Revenue", _.revenue) {}
  lineSeries(i18n"Plan", _.plan) { curve = Curve.Smooth }
}

sales += next // the chart follows"""
          )
        }
      }
    }

  private def together()(using AbstractComponent): Unit = {
    val locale  = I18nRuntime.require.locale
    val isShown = Property(true)
    vbox {
      style { gap = "14px" }
      cartesianChart(Property(sales)) {
        caption = i18n"Revenue and plan by month"
        xAxis(_.month) {
          tickFormat = locale.map { language =>
            val names = months.getOrElse(language.code, months("en"))
            (month: Int) => names(month - 1)
          }
        }
        yAxis { axisTitle = i18n"Thousand euros" }
        barSeries(i18n"Revenue", _.revenue) { seriesVisible = isShown }
        lineSeries(i18n"Plan", _.plan) { curve = Curve.Smooth }
      }
      div {
        classes = Seq("showcase-action-row")
        button(either(isShown, i18n"Hide revenue", i18n"Show revenue")) {
          classes = Seq("calm-action", "calm-action--secondary")
          onClick { _ => isShown.set(!isShown.get) }
        }
      }
    }
  }

  private def bars()(using AbstractComponent): Unit = {
    val chosen = Property(Option.empty[ChartSlot[Result]])
    vbox {
      style { gap = "14px" }
      cartesianChart(Property(results)) {
        caption = i18n"Results by region, in percent"
        legendPosition = LegendPosition.Top
        xAxis(_.region) {}
        barSeries("2025", _.before) { valueFormat = (value: Double) => s"${value.toInt} %" }
        barSeries("2026", _.now) { valueFormat = (value: Double) => s"${value.toInt} %" }
        onPick(slot => chosen.set(Some(slot)))
      }
      div {
        classes = Seq("showcase-action-row")
        setAttribute("aria-live", "polite")
        text(chosen.map(_.map(slot => s"${slot.label}: ${slot.values.map(_.text).mkString(", ")}").getOrElse("–"))) {}
      }
    }
  }

  private def lines()(using AbstractComponent): Unit =
    cartesianChart(Property(visits)) {
      caption = i18n"Visitors and orders by day"
      legendPosition = LegendPosition.Right
      xAxis(_.day) { gridLines = true }
      lineSeries(i18n"Visitors", _.visitors) { curve = Curve.Smooth }
      lineSeries(i18n"Orders", _.orders) { curve = Curve.Step }
    }

  private def live()(using owner: AbstractComponent): Unit = {
    val samples   = ListProperty(Vector.tabulate(40)(sampleAt)*)
    val isRunning = Property(false)
    var timer     = Option.empty[Int]

    def stop(): Unit = {
      timer.foreach(dom.window.clearInterval)
      timer = None
    }
    owner.own(isRunning.observe { running =>
      stop()
      if (running) timer = Some(dom.window.setInterval(
        () => {
          samples.add(sampleAt(samples(samples.size - 1).second + 1))
          samples.removeAt(0)
        },
        1000
      ))
    })
    owner.own(Subscription.onClose(stop()))

    vbox {
      style { gap = "14px" }
      cartesianChart(samples) {
        caption = i18n"Load of a server, in percent"
        xAxis(_.second) { axisTitle = i18n"Seconds" }
        yAxis {
          axisMin = 0
          axisMax = 100
        }
        lineSeries(i18n"Processor", _.load) { markers = false }
        lineSeries(i18n"Memory", _.memory) { markers = false }
      }
      hbox {
        classes = Seq("showcase-action-row")
        button(either(isRunning, i18n"Stop", i18n"Start")) {
          classes = Seq("calm-action", "calm-action--primary")
          onClick { _ => isRunning.set(!isRunning.get) }
        }
        when(isRunning) { div { text(i18n"One value per second") {} } }
      }
    }
  }

  /** The one text while `isOn` is true and else the other, in the page's language. */
  private def either(isOn: ReadOnlyProperty[Boolean], on: RuntimeMessage, off: RuntimeMessage)(using
      AbstractComponent
  ): ReadOnlyProperty[String] = {
    val (onText, offText) = (I18nRuntime.require.text(on), I18nRuntime.require.text(off))
    computed(if (isOn()) onText() else offText())
  }
}
