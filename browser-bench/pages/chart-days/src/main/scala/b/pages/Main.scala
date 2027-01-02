package b.pages

import com.anjunar.scalaee.property.ListProperty
import com.anjunar.scalaee.ui.browser.UiBrowser
import com.anjunar.scalaee.ui.chart.CartesianChart.*
import com.anjunar.scalaee.ui.chart.ChartAxis.*
import com.anjunar.scalaee.ui.chart.ChartSeries.*

import java.time.LocalDate

/** The plain page with the chart of the budgets beside it, on an axis of days, (B-UI15). */
object Main {
  final case class Sale(month: LocalDate, revenue: Double, plan: Double)

  def main(args: Array[String]): Unit = {
    val sales = ListProperty(Sale(LocalDate.of(2026, 1, 1), 82, 90), Sale(LocalDate.of(2026, 2, 1), 95, 100))
    val _     = UiBrowser.render(App.container)(new PageRoot({
      CounterList()
      cartesianChart(sales) {
        caption = "Revenue and plan by month"
        xAxis(_.month) {}
        lineSeries("Revenue", _.revenue) {}
        lineSeries("Plan", _.plan) {}
      }
    }))
  }
}
