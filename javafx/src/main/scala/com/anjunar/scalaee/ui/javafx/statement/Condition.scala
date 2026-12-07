package com.anjunar.scalaee.ui.javafx.statement

import com.anjunar.scalaee.ui.component.{AbstractComponent, AbstractCustomComponent, Runtime}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.javafx.fx.ownFx
import com.anjunar.scalaee.ui.javafx.fx.FxBooleanSource

final class Condition[S] private (
    active: S,
    sourceEvidence: FxBooleanSource[S],
    thenCreate: () => AbstractComponent,
    elseCreate: Option[() => AbstractComponent]
) extends AbstractCustomComponent {

  private var mountedBranch: Option[(Boolean, AbstractComponent)] = None

  override def compose(): Unit =
    this.ownFx {
      sourceEvidence.observe(active) { value =>
        sync(value)
      }
    }

  private def sync(value: Boolean): Unit = {
    if (isDisposed) return
    mountedBranch match {
      case Some((currentFlag, _)) if currentFlag == value =>
        ()
      case currentOpt =>
        // Always tear down the previous branch BEFORE mounting the replacement (Single-Slot invariant §3.5).
        currentOpt.foreach { case (_, prev) => Runtime.unmount(prev) }
        mountedBranch = None

        val factoryOpt = if (value) Some(thenCreate) else elseCreate
        factoryOpt.foreach { create =>
          val created = Runtime.mount(create(), this)
          mountedBranch = Some((value, created))
        }
    }
  }
}

object Condition {

  private final class BranchBody(body: AbstractComponent ?=> Unit)
      extends AbstractCustomComponent {
    override def compose(): Unit = body(using this)
  }

  def when[S](active: S)(
      body: AbstractComponent ?=> Unit
  )(using parent: AbstractComponent, ev: FxBooleanSource[S]): Condition[S] =
    DslLayer.child(new Condition(active, ev, () => new BranchBody(body), None)) {}

  def whenElse[S](active: S)(
      thenBody: AbstractComponent ?=> Unit
  )(
      elseBody: AbstractComponent ?=> Unit
  )(using parent: AbstractComponent, ev: FxBooleanSource[S]): Condition[S] =
    DslLayer.child(
      new Condition(
        active,
        ev,
        () => new BranchBody(thenBody),
        Some(() => new BranchBody(elseBody))
      )
    ) {}
}
