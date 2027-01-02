package com.anjunar.scalaee.ui.chart

import com.anjunar.scalaee.property.{ListProperty, Property, ReadOnlyListProperty}
import com.anjunar.scalaee.ui.chart.CartesianChart.*
import com.anjunar.scalaee.ui.chart.ChartAxis.*
import com.anjunar.scalaee.ui.chart.ChartSeries.*
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.html.Div
import com.anjunar.scalaee.ui.i18n.i18n

final case class Sale(month: String, revenue: Double, plan: Double)

/** The chart that the budgets are about (docs/ui9): twelve months, a series of bars, a line, a caption and a legend. */
object Sales:
  val year: Vector[Sale] = Vector(
    Sale("Jan", 82, 90),
    Sale("Feb", 95, 100),
    Sale("Mar", 120, 110),
    Sale("Apr", 110, 120),
    Sale("May", 134, 130),
    Sale("Jun", 151, 140),
    Sale("Jul", 146, 150),
    Sale("Aug", 128, 150),
    Sale("Sep", 160, 160),
    Sale("Oct", 172, 165),
    Sale("Nov", 158, 170),
    Sale("Dec", 190, 180)
  )

  def chart(sales: ReadOnlyListProperty[Sale])(using AbstractComponent): CartesianChart[Sale] =
    cartesianChart(sales) {
      caption = i18n"Revenue and plan by month"
      xAxis(_.month) {}
      yAxis { axisTitle = "EUR" }
      barSeries(i18n"Revenue", _.revenue) {}
      lineSeries(i18n"Plan", _.plan) {}
    }

/** The root of a page that `body` fills. */
final class Page(body: AbstractComponent ?=> Unit) extends Div:
  override def compose(): Unit = body(using this)
