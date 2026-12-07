package com.anjunar.scalaee.ui.control.carousel

import com.anjunar.scalaee.property.Subscription

import scala.scalajs.js.timers.{clearInterval, setInterval}

private[carousel] trait IntervalScheduler {
  def schedule(intervalMs: Int)(action: () => Unit): Subscription
}

private[carousel] object IntervalScheduler {
  val browser: IntervalScheduler = new IntervalScheduler {
    override def schedule(intervalMs: Int)(action: () => Unit): Subscription = {
      val handle = setInterval(math.max(1, intervalMs)) {
        action()
      }
      Subscription.onClose(clearInterval(handle))
    }
  }
}
