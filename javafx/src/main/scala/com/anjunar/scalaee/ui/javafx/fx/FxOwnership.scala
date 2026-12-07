package com.anjunar.scalaee.ui.javafx.fx

import com.anjunar.scalaee.property.Subscription
import com.anjunar.scalaee.property.javafx.FxScope
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}

import scala.util.control.NonFatal

/** Owns a JavaFX subscription through an adapter (13.1): it ends with the component, as scala-jfx's `addSubscription`
  * ended it. The kernel owns Property's subscriptions (`own`). The result ends it early, as scala-jfx's did; JavaFX
  * code keeps its own type.
  */
extension (owner: AbstractComponent)
  def ownFx(subscription: javafx.util.Subscription): javafx.util.Subscription = {
    require(subscription != null, "Subscription must not be null.")
    val owned = owner.own(Subscription.onClose(subscription.unsubscribe()))
    () => owned.close()
  }

/** The component in scope as the owner of Property's JavaFX bridge (13.2, Prop. guide 11): it owns the bridge's
  * connections, checks its tree's thread (T3) and reports to its root's error handler. JCommander wrote this given
  * itself; the module provides it.
  */
object FxBridgeScope {
  given componentScope(using owner: AbstractComponent): FxScope with {
    override def own(subscription: javafx.util.Subscription): Unit = { owner.ownFx(subscription); () }
    override def checkThread(): Unit                               = Runtime.checkThread(owner, "JavaFX bridge")
    override def report(error: Throwable): Unit                    =
      if (NonFatal(error)) owner.environment.errors.handle(error, "JavaFX bridge") else throw error
  }
}
