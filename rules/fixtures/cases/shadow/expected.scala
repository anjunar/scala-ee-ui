package app

import app.events.*
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.property.{Subscription as Disposable}

// The file's own `Subscription`, from a wildcard import, beside 1.1.7's `Disposable`: the import keeps its old name.
final class Bench {
  var projections = Subscription.cancelled
  def counted(component: AbstractComponent): Unit = component.own(Disposable.onClose { count += 1 })
  def close(): Unit = projections.cancel()
}
