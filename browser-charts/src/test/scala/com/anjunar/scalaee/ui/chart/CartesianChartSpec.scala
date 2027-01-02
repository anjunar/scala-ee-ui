package com.anjunar.scalaee.ui.chart

import com.anjunar.scalaee.property.{ListProperty, Property}
import com.anjunar.scalaee.ui.browser.testkit.{TestRender, TestRoot, UiSuite}
import com.anjunar.scalaee.ui.chart.CartesianChart.*
import com.anjunar.scalaee.ui.chart.ChartAxis.*
import com.anjunar.scalaee.ui.chart.ChartSeries.*
import com.anjunar.scalaee.ui.chart.format.NumberFormat
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.i18n.{I18nLocale, I18nResolver, I18nRuntime}
import com.anjunar.scalaee.ui.ssr.UiServer
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import java.nio.charset.StandardCharsets.UTF_8
import java.time.{Instant, LocalDate}

/** The cartesian chart on the string backend, on the JVM and on Node.js: what it writes, and what it writes again. How a
  * browser lays it out is `npm/browser-tests/test/charts.spec.mjs`.
  */
class CartesianChartSpec extends AnyFlatSpec, Matchers, UiSuite:
  private final case class Point(x: Double, y: Double)
  private final case class Row(name: String, value: Option[Double])
  private enum Region:
    case North, South

  private def html(body: AbstractComponent ?=> Unit): String = UiServer.renderToString()(Page(body))

  /** The values of an attribute, or the texts, of the elements with a class. */
  private def attributes(html: String, className: String, name: String): List[String] =
    s"<\\w+([^>]*class=\"(?:[^\"]* )?$className(?: [^\"]*)?\"[^>]*)>".r.findAllMatchIn(html).map(_.group(1)).toList
      .flatMap(s" $name=\"([^\"]*)\"".r.findFirstMatchIn(_)).map(_.group(1))
  private def texts(html: String, className: String): List[String] =
    s"<\\w+[^>]*class=\"(?:[^\"]* )?$className(?: [^\"]*)?\"[^>]*>([^<]*)<".r.findAllMatchIn(html).map(_.group(1)).toList

  private def xTexts(html: String): List[String] = texts(html.drop(html.indexOf("ui-chart-axis--x")), "ui-chart-tick")
  private def yTexts(html: String): List[String] =
    texts(html.slice(html.indexOf("ui-chart-axis--y"), html.indexOf("ui-chart-plot")), "ui-chart-tick")

  "The chart of the budgets" should "be the same text everywhere, of 8 KiB at most (B-UI11)" in {
    val found = html(Sales.chart(ListProperty(Sales.year*)))
    found shouldBe s"<div>${Golden.months}</div>"
    Golden.months.getBytes(UTF_8).length should be <= 8 * 1024
  }

  "A changed value" should "write its bar and its place, and nothing else" in {
    val sales = ListProperty(Sales.year*)
    val root  = LogRoot.show(Page(Sales.chart(sales)))
    root.written(sales.update(1, sales(1).copy(revenue = 100))) shouldBe Seq(
      "rect y=50%",
      "rect height=50%",
      "div aria-label=Feb: Revenue 100, Plan 100",
      "div data-tip=Feb\nRevenue 100\nPlan 100"
    )
    root.written(sales.update(1, sales(1).copy(plan = 101))).map(_.takeWhile(_ != '=')) shouldBe
      Seq("path d", "path d", "div aria-label", "div data-tip")
  }

  it should "write nothing if it shows nothing new" in {
    val sales = ListProperty(Sales.year*)
    val root  = LogRoot.show(Page(Sales.chart(sales)))
    root.written(sales.update(1, sales(1).copy(revenue = 95.0001))) shouldBe empty
  }

  "A window that moves" should "leave the rows that stay their elements" in {
    val sales = ListProperty(Sales.year*)
    val root  = LogRoot.show(Page(Sales.chart(sales)))
    val told  = root.written {
      sales.removeAt(0)
      sales.add(Sale("Jan 27", 99, 88))
    }
    // Two changes, each with one element of every kind that goes or comes.
    told.filter(line => line.contains(" +") || line.contains(" -")) should contain theSameElementsAs Seq(
      "g -rect", "div -div", "div -span", "g +rect", "div +div", "div +span", "span +text")
    told should contain("div tabindex=0")
    root.html should not include ">Jan<"
    attributes(root.html, "ui-chart-slot", "aria-label") should have length 12
  }

  "Rows in another order" should "have their elements in it" in {
    val sales = Property(Sales.year.take(3))
    val root  = LogRoot.show(Page(cartesianChart(sales) {
      xAxis(_.month) {}
      barSeries("Revenue", _.revenue) {}
    }))
    sales.set(sales.get.reverse)
    attributes(root.html, "ui-chart-slot", "aria-label") shouldBe List("Mar: Revenue 120", "Feb: Revenue 95", "Jan: Revenue 82")
    xTexts(root.html) shouldBe List("Mar", "Feb", "Jan")
    attributes(root.html, "ui-chart-bar", "x").take(3) shouldBe List("3.33%", "36.67%", "70%")
  }

  "No rows" should "say so, and the chart come with the first one" in {
    val sales = ListProperty[Sale]()
    val root  = LogRoot.show(Page(Sales.chart(sales)))
    texts(root.html, "ui-chart-empty") shouldBe List("No data")
    root.html should (not include "ui-chart-axis" and not include "ui-chart-slot" and not include "ui-chart-summary")
    sales.add(Sales.year.head)
    root.html should (include("ui-chart-axis--x") and not include "ui-chart-empty")
    attributes(root.html, "ui-chart-slot", "aria-label") shouldBe List("Jan: Revenue 82, Plan 90")
    sales.clear()
    texts(root.html, "ui-chart-empty") shouldBe List("No data")
  }

  they should "say what the application says" in {
    val rows = Property(Seq.empty[Row])
    texts(html(cartesianChart(rows) { emptyText = "Nothing yet"; xAxis(_.name) {} }), "ui-chart-empty") shouldBe List("Nothing yet")
  }

  "One point" should "have a place and a dot" in {
    val found = html(cartesianChart(Property(Seq(Point(3, 7)))) { xAxis(_.x) {}; lineSeries("y", _.y) {} })
    attributes(found, "ui-chart-line-path", "d") should contain("M500 500h0")
    attributes(found, "ui-chart-slot", "aria-label") shouldBe List("3: y 7")
  }

  "Values that are all the same" should "have room above and below" in {
    val found = html(cartesianChart(Property(Seq(Point(1, 5), Point(2, 5)))) { xAxis(_.x) {}; lineSeries("y", _.y) {} })
    yTexts(found) shouldBe List("6", "5", "4")
    attributes(found, "ui-chart-line-path", "d").head shouldBe "M0 500L1000 500"
  }

  "A gap" should "break the line and have no bar" in {
    val rows = Property(Seq(Row("a", Some(1)), Row("b", None), Row("c", Some(3)), Row("d", Some(Double.NaN)), Row("e", Some(2)), Row("f", Some(4))))
    val line = html(cartesianChart(rows) { xAxis(_.name) {}; lineSeries("v", _.value) { markers = false } })
    attributes(line, "ui-chart-line-path", "d").head shouldBe "M83.3 1000h0M416.7 333.3h0M750 666.7L916.7 0"
    attributes(line, "ui-chart-slot", "aria-label")(1) shouldBe "b: v no value"
    val whole = html(cartesianChart(rows) { xAxis(_.name) {}; lineSeries("v", _.value) { connectGaps = true } })
    attributes(whole, "ui-chart-line-path", "d").head shouldBe "M83.3 1000L416.7 333.3L750 666.7L916.7 0"
    attributes(html(cartesianChart(rows) { xAxis(_.name) {}; barSeries("v", _.value) {} }), "ui-chart-bar", "y") should have length 4
  }

  "Values below zero" should "have bars that hang from it" in {
    val rows  = Property(Seq(Row("a", Some(10)), Row("b", Some(-10))))
    val found = html(cartesianChart(rows) { legendPosition = LegendPosition.Hidden; xAxis(_.name) {}; barSeries("v", _.value) {} })
    attributes(found, "ui-chart-bar", "y") shouldBe List("0%", "50%")
    attributes(found, "ui-chart-bar", "height") shouldBe List("50%", "50%")
    yTexts(found) shouldBe List("10", "5", "0", "-5", "-10")
  }

  "Two rows with the same name" should "be two places" in {
    val rows = ListProperty(Row("a", Some(1)), Row("b", Some(2)), Row("a", Some(3)))
    val root = LogRoot.show(Page(cartesianChart(rows) { xAxis(_.name) {}; barSeries("v", _.value) {} }))
    attributes(root.html, "ui-chart-slot", "aria-label") shouldBe List("a: v 1", "b: v 2", "a: v 3")
    rows.removeAt(0)
    attributes(root.html, "ui-chart-slot", "aria-label") shouldBe List("b: v 2", "a: v 3")
  }

  "More bars than anybody can tell apart" should "be cut, and the chart say it" in {
    val rows = Property((1 to 400).map(index => Row(index.toString, Some(index))))
    def chart(series: Int) = html(cartesianChart(rows) {
      xAxis(_.name) {}
      (1 to series).foreach(index => barSeries(s"v$index", _.value) {})
    })
    chart(1) should not include "ui-chart-notice"
    val two = chart(2)
    texts(two, "ui-chart-notice") shouldBe List("Shows the first 250 of 400")
    attributes(two, "ui-chart-slot", "tabindex") should have length 250
    // Of so many names as many as an axis can have at all, and the stylesheet leaves out more.
    xTexts(two).take(2) shouldBe List("1", "6")
    xTexts(two) should have length 50
  }

  "The type of the x axis's values" should "say what the axis is" in {
    def line[V: ChartValue](values: V*) = html(cartesianChart(Property(values.zipWithIndex)) {
      xAxis(_._1) {}
      lineSeries("v", _._2) {}
    })
    def places(html: String) = attributes(html, "ui-chart-line-dots", "d").head
    places(line("a", "b", "c", "d")) should startWith("M125 ")
    places(line(Region.North, Region.South)) should startWith("M250 ")
    places(line(1, 2, 10)) should (startWith("M0 ") and include("M111.1 "))
    places(line(1.5, 2.5)) should startWith("M0 ")
    val days = line(LocalDate.of(2026, 2, 27), LocalDate.of(2026, 2, 28), LocalDate.of(2026, 3, 1))
    places(days) should include("M500 ")
    xTexts(days) shouldBe List("2026-02-27", "2026-02-28", "2026-03-01")
    attributes(days, "ui-chart-slot", "aria-label").head shouldBe "2026-02-27: v 0"
    xTexts(line(Instant.parse("2026-01-01T10:00:00Z"), Instant.parse("2026-01-01T14:00:00Z"))) shouldBe
      List("10:00", "11:00", "12:00", "13:00", "14:00")
  }

  "With bars" should "every value have a band, and the axis start at zero" in {
    val points = Property(Seq(Point(1, 50), Point(2, 60), Point(10, 70)))
    val isBar  = Property(true)
    val root   = LogRoot.show(Page(cartesianChart(points) {
      xAxis(_.x) {}
      barSeries("bar", _.y) { seriesVisible = isBar }
      lineSeries("line", _.y) {}
    }))
    xTexts(root.html) shouldBe List("1", "2", "10")
    attributes(root.html, "ui-chart-line-dots", "d").head should startWith("M166.7 ")
    yTexts(root.html).last shouldBe "0"
    // Hidden, the bars leave the line where it was, and the height to it.
    isBar.set(false)
    attributes(root.html, "ui-chart-line-dots", "d").head should startWith("M166.7 ")
    yTexts(root.html).last shouldBe "50"
    texts(root.html.replaceAll("<svg.*?</svg>", ""), "ui-chart-legend-item") shouldBe List("line")
  }

  "Several series of bars" should "stand side by side, under the lines" in {
    val rows  = Property(Seq(Row("a", Some(1)), Row("b", Some(2))))
    val found = html(cartesianChart(rows) {
      legendPosition = LegendPosition.Hidden
      xAxis(_.name) { bandPadding = 0 }
      lineSeries("line", _.value) {}
      barSeries("one", _.value) {}
      barSeries("two", _.value) {}
    })
    attributes(found, "ui-chart-bar", "x") shouldBe List("1%", "51%", "26%", "76%")
    attributes(found, "ui-chart-series", "class") shouldBe List(
      "ui-chart-series ui-chart-bars ui-chart-s2", "ui-chart-series ui-chart-bars ui-chart-s3", "ui-chart-series ui-chart-line ui-chart-s1")
    attributes(found, "ui-chart-slot", "aria-label").head shouldBe "a: line 1, one 1, two 1"
  }

  "A chart without an x axis" should "say what it needs" in {
    val error = the[IllegalStateException] thrownBy html(cartesianChart(Property(Seq(Point(1, 2)))) { lineSeries("y", _.y) {} })
    error.getMessage should include("needs an xAxis")
  }

  "What belongs elsewhere" should "be refused with its name" in {
    def message(body: CartesianChart[Point] ?=> Unit) =
      (the[IllegalStateException] thrownBy html(cartesianChart(Property(Seq(Point(1, 2))))(body))).getMessage
    message { xAxis(_.x) { axisMin = 3 } } should include("'axisMin' belongs to a yAxis")
    message { xAxis(_.x) {}; yAxis { bandPadding = 0.1 } } should include("'bandPadding' belongs to an xAxis")
    message { xAxis(_.x) {}; xAxis(_.y) {} } should include("has an x axis already")
    var chart: CartesianChart[Point] = null
    LogRoot.show(Page { chart = cartesianChart(Property(Seq(Point(1, 2)))) { xAxis(_.x) {} } })
    (the[IllegalStateException] thrownBy lineSeries(using chart)("y", _.y) {}).getMessage should include("built already")
  }

  "The axes" should "be as they are told" in {
    val points = Property((0 to 10).map(index => Point(index, index * 1000)))
    val found  = html(cartesianChart(points) {
      xAxis(_.x) { axisTitle = "Seconds"; tickCount = 2; gridLines = true; tickFormat = x => s"${NumberFormat.plain(x)} s" }
      yAxis { axisMin = -500; axisMax = 8000; gridLines = false; tickFormat = NumberFormat.fixed(_, 0, grouping = ".") }
      lineSeries("y", _.y) {}
      lineSeries("z", _.y) { valueFormat = value => s"${NumberFormat.plain(value)} g" }
    })
    xTexts(found) shouldBe List("0 s", "5 s", "10 s")
    yTexts(found) shouldBe List("8.000", "6.000", "4.000", "2.000", "0")
    texts(found, "ui-chart-title-x") shouldBe List("Seconds")
    attributes(found, "ui-chart-grid", "d") shouldBe List("M0 0V1000M500 0V1000M1000 0V1000")
    attributes(found, "ui-chart-slot", "aria-label")(3) shouldBe "3 s: y 3.000, z 3000 g"
    // The last points are higher than the axis: the line is cut where the drawing ends.
    attributes(found, "ui-chart-line", "overflow") shouldBe List("hidden", "hidden")
    attributes(found, "ui-chart-axis--y", "style") shouldBe List("grid-template-rows: 0fr repeat(4,235.3fr) 58.8fr")
  }

  they should "be left out of a small chart" in {
    val found = html(cartesianChart(Property(Sales.year)) {
      legendPosition = LegendPosition.Hidden
      xAxis(_.month) { axisLabels = false }
      yAxis { axisLabels = false; gridLines = false }
      barSeries("Revenue", _.revenue) {}
    })
    found should (not include "ui-chart-axis" and not include "ui-chart-legend")
    attributes(found, "ui-chart-slot", "aria-label") should have length 12
  }

  "Counts" should "have no ticks between whole numbers" in {
    yTexts(html(cartesianChart(Property(Seq(1, 2, 3))) { xAxis(identity) {}; barSeries("n", identity) {} })) shouldBe List("3", "2", "1", "0")
  }

  "A long line" should "be drawn through fewer points, and have a place for some" in {
    val points = Property((0 until 5000).map(index => Point(index, (index * 7919) % 100)))
    val found  = html(cartesianChart(points) { xAxis(_.x) {}; lineSeries("y", _.y) { maxPoints = 200 } })
    attributes(found, "ui-chart-line-path", "d").head.count(_ == 'L') shouldBe 199
    found should not include "ui-chart-line-dots"
    val places = attributes(found, "ui-chart-slot", "aria-label")
    places should have length 100
    (places.head, places.last) shouldBe ("0: y 0", "4999: y 81")
  }

  /** The whole path is what a page on a server sends for a new value (B-UI12). */
  it should "have 12 bytes a point at most" in {
    val points         = Property((0 until 1000).map(index => Point(index, (index * 7919) % 100)))
    def path(of: Curve) = attributes(html(cartesianChart(points) { xAxis(_.x) {}; lineSeries("y", _.y) { curve = of } }), "ui-chart-line-path", "d").head
    Curve.values.foreach(of => info(s"$of: ${path(of).length / 1000.0} bytes a point"))
    path(Curve.Linear).length should be <= 12000
  }

  "Settings" should "be followed, each where it is seen" in {
    val sales  = ListProperty(Sales.year*)
    val name   = Property("Revenue")
    val colour = Property("")
    val curved = Property(Curve.Linear)
    val root   = LogRoot.show(Page(cartesianChart(sales) {
      caption = name
      xAxis(_.month) {}
      barSeries(name, _.revenue) { seriesColor = colour; seriesClass = "mine" }
      lineSeries("Plan", _.plan) { curve = curved }
    }))
    root.written(colour.set("teal")) should contain allOf ("g color:teal", "svg color:teal")
    root.html should include("""class="ui-chart-series ui-chart-bars ui-chart-s1 mine" color="#0072B2" fill="currentColor" style="color: teal"""")
    root.html should include("""<li class="ui-chart-legend-item mine">""")
    root.written(colour.set("")).filter(_.contains("teal")) shouldBe empty
    root.html should not include "teal"
    root.written(curved.set(Curve.Step)).map(_.take(9)) shouldBe Seq("path d=M4")
    name.set("Sales")
    texts(root.html, "ui-chart-caption") shouldBe List("Sales")
    attributes(root.html, "ui-chart-slot", "aria-label").head shouldBe "Jan: Sales 82, Plan 90"
  }

  "A hidden series" should "leave the others their colours" in {
    val isShown = Property(false)
    val root    = LogRoot.show(Page(cartesianChart(Property(Sales.year)) {
      xAxis(_.month) {}
      lineSeries("Revenue", _.revenue) { seriesVisible = isShown }
      lineSeries("Plan", _.plan) {}
    }))
    attributes(root.html, "ui-chart-line", "class") shouldBe List("ui-chart-series ui-chart-line ui-chart-s2 ui-chart-l2")
    isShown.set(true)
    attributes(root.html, "ui-chart-line", "class") shouldBe List(
      "ui-chart-series ui-chart-line ui-chart-s1", "ui-chart-series ui-chart-line ui-chart-s2 ui-chart-l2")
  }

  "The chart's own texts" should "be in the language of the page" in {
    val runtime = I18nRuntime(Property(I18nLocale.De), new I18nResolver(ChartTexts.translations), Seq(I18nLocale.De, I18nLocale.En))
    val rows    = ListProperty[Row]()
    val root    = LogRoot.show(
      Page(cartesianChart(rows) { xAxis(_.name) {}; barSeries("Umsatz", _.value) {} }),
      runtime
    )
    texts(root.html, "ui-chart-empty") shouldBe List("Keine Daten")
    rows.add(Row("Jan", Some(4)))
    rows.add(Row("Feb", None))
    texts(root.html, "ui-chart-summary") shouldBe List("Umsatz. Von Jan bis Feb, zwischen 0 und 4.")
    attributes(root.html, "ui-chart-slot", "aria-label").last shouldBe "Feb: Umsatz kein Wert"
    runtime.setLocale(I18nLocale.En)
    attributes(root.html, "ui-chart-slot", "aria-label").last shouldBe "Feb: Umsatz no value"
  }

  "A place" should "be picked by a click and by keys, with the row and its values" in {
    var picked = List.empty[ChartSlot[Sale]]
    val root   = TestRoot()
    TestRender.mount(
      Page(cartesianChart(Property(Sales.year)) {
        xAxis(_.month) {}
        barSeries("Revenue", _.revenue) {}
        onPick(slot => picked ::= slot)
      }),
      root
    )
    val slot = root.element.descendants.filter(_.classNames.contains("ui-chart-slot"))(2)
    slot.attribute("role") shouldBe Some("button")
    slot.fireClick()
    picked.map(slot => (slot.index, slot.item, slot.label)) shouldBe List((2, Sales.year(2), "Mar"))
    picked.head.values shouldBe Seq(ChartSlotValue("Revenue", Some(120), "120"))
  }

  it should "listen to no click where nobody asks" in {
    val root = TestRoot()
    TestRender.mount(Page(Sales.chart(ListProperty(Sales.year*))), root)
    root.element.descendants.filter(_.hasListener("click")) shouldBe empty
    root.element.descendants.filter(_.hasListener("keydown")).flatMap(_.classNames).toSet should contain("ui-chart-slot")
  }
