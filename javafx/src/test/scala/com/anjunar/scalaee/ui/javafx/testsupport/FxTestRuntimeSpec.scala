package com.anjunar.scalaee.ui.javafx.testsupport

import com.anjunar.scalaee.ui.javafx.testsupport.FxTestRuntime.runOnFxAndWait
import javafx.application.Platform
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

class FxTestRuntimeSpec extends AnyFlatSpec with Matchers {

  "runOnFxAndWait" should "report uncaught errors queued beyond the previous checkpoint" in {
    val lateError = new IllegalStateException("late FX failure")
    runOnFxAndWait() {
      Platform.runLater(() => Platform.runLater(() => throw lateError))
    }

    val reported = intercept[IllegalStateException] {
      runOnFxAndWait() { () }
    }
    reported shouldBe lateError
    runOnFxAndWait() { "next checkpoint" } shouldBe "next checkpoint"
  }

  it should "keep a direct failure primary and report async failures alongside it" in {
    val direct = new IllegalArgumentException("direct FX failure")
    val queued = new IllegalStateException("queued FX failure")

    val reported = intercept[IllegalArgumentException] {
      runOnFxAndWait() {
        Platform.runLater(() => throw queued)
        throw direct
      }
    }
    reported shouldBe direct
    reported.getSuppressed.toSeq shouldBe Seq(queued)
  }
}
