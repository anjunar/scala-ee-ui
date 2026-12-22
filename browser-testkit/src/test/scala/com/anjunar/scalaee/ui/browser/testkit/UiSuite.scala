package com.anjunar.scalaee.ui.browser.testkit

import com.anjunar.scalaee.ui.browser.UiBrowser
import com.anjunar.scalaee.ui.component.UiDispatcher
import org.scalatest.{AsyncTestSuite, FutureOutcome, Outcome, TestSuite}

import scala.concurrent.ExecutionContext

/** A suite whose tests mount trees by hand and change them. Each test is one turn of the UI thread: a JavaScript engine
  * gives it anyway, on the JVM the test takes it, and the trees it mounts belong to it (12.5).
  */
trait UiSuite extends TestSuite {
  protected val dispatcher: UiDispatcher = UiBrowser.environment().dispatcher

  override def withFixture(test: NoArgTest): Outcome =
    dispatcher.turn(super.withFixture(test))

  /** The first line of a test that makes an event or another object of a JavaScript engine: canceled on the JVM. */
  def onJavaScriptOnly(): Unit =
    assume(System.getProperty("java.vm.name") == "Scala.js", "The test needs objects of a JavaScript engine.")
}

/** The same for asynchronous tests: what a test does after a future is a turn of its own. */
trait UiAsyncSuite extends AsyncTestSuite {
  protected val dispatcher: UiDispatcher = UiBrowser.environment().dispatcher

  override implicit def executionContext: ExecutionContext = dispatcher.executionContext

  override def withFixture(test: NoArgAsyncTest): FutureOutcome =
    dispatcher.turn(super.withFixture(test))
}
