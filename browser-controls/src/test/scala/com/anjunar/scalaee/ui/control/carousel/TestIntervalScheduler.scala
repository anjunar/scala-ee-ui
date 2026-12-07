package com.anjunar.scalaee.ui.control.carousel

import com.anjunar.scalaee.ui.ssr.{SsrRoot, UiServer}
import com.anjunar.scalaee.ui.control.carousel.Carousel.*
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.Div.div
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.browser.{HostElement, TextNode, UiEvent}
import com.anjunar.scalaee.ui.component.HostNode
import com.anjunar.scalaee.property.{Subscription, ListProperty, Property}
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import scala.collection.mutable
import scala.scalajs.js

private final class TestIntervalScheduler extends IntervalScheduler {
  private final class Task(val action: () => Unit) {
    var active: Boolean = true
  }

  private val tasks      = mutable.ArrayBuffer.empty[Task]
  val scheduledIntervals = mutable.ArrayBuffer.empty[Int]
  var disposedCount      = 0

  override def schedule(intervalMs: Int)(action: () => Unit): Subscription = {
    val task = new Task(action)
    scheduledIntervals += intervalMs
    tasks += task
    Subscription.onClose {
      if (task.active) {
        task.active = false
        disposedCount += 1
      }
    }
  }

  def tick(): Unit = tasks.reverseIterator.find(_.active).foreach(_.action())

  def activeTaskCount: Int = tasks.count(_.active)
}
