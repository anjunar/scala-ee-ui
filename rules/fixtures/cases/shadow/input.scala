package app

import app.events.*
import ui.core.component.AbstractComponent
import ui.core.state.Disposable

// The file's own `Subscription`, from a wildcard import, beside 1.1.7's `Disposable`: the import keeps its old name.
final class Bench {
  var projections = Subscription.cancelled
  def counted(component: AbstractComponent): Unit = component.addDisposable(Disposable { count += 1 })
  def close(): Unit = projections.cancel()
}
