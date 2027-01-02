package b.pages

import com.anjunar.scalaee.property.ListProperty
import com.anjunar.scalaee.ui.browser.UiBrowser
import com.anjunar.scalaee.ui.chart.CartesianChart.*
import com.anjunar.scalaee.ui.chart.ChartAxis.*
import com.anjunar.scalaee.ui.chart.ChartSeries.*

/** The plain page with the chart of the budgets beside it (B-UI15). */
object Main {
  final case class Sale(month: String, revenue: Double, plan: Double)

  def main(args: Array[String]): Unit = {
    val sales = ListProperty(Sale("Jan", 82, 90), Sale("Feb", 95, 100))
    val _     = UiBrowser.render(App.container)(new PageRoot({
      CounterList()
      cartesianChart(sales) {
        caption = "Revenue and plan by month"
        xAxis(_.month) {}
        barSeries("Revenue", _.revenue) {}
        lineSeries("Plan", _.plan) {}
      }
    }))
  }
}
