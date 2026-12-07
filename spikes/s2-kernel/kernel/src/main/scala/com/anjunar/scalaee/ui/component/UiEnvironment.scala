package com.anjunar.scalaee.ui.component

import com.anjunar.scalaee.property.{Property, Subscription}

import scala.concurrent.ExecutionContext
import scala.concurrent.duration.FiniteDuration

/** The UI thread of a tree (10.1). */
trait UiDispatcher:
  def isUiThread: Boolean
  def execute(task: () => Unit): Unit
  def schedule(delay: FiniteDuration)(task: => Unit): Subscription
  def executionContext: ExecutionContext

/** Failures of asynchronous callbacks (T6). */
trait UiErrorHandler:
  def handle(error: Throwable, where: String): Unit

/** What belongs to a tree and not to the process (6.6, ADR-UI09). `checkThreads` is T3's guard. */
final class UiEnvironment(
    val dispatcher: UiDispatcher,
    val errors: UiErrorHandler,
    val checkThreads: Boolean = true
):
  /** Runs framework-dispatched code in a batch (9.4, ADR-UI10). */
  inline def dispatch(inline body: Unit): Unit = Property.batch(body)
