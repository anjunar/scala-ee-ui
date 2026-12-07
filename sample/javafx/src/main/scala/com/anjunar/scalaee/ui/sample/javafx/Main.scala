package com.anjunar.scalaee.ui.sample.javafx

import com.anjunar.scalaee.ui.javafx.component.FxRuntime
import com.anjunar.scalaee.ui.sample.TaskBoard
import com.anjunar.scalaee.validation.ValidatorFactory
import com.anjunar.scalaee.validation.property.PropertyValueAccess

/** The task board as a desktop application: `sbt sample-javafx/run`. The board is local; the web view's data page is the
  * one that asks a server (sample/web, TaskPage), and the JavaFX view does the same with `TaskActions.synced`.
  */
object Main {
  def main(args: Array[String]): Unit = {
    val factory = ValidatorFactory.builder.valueAccess(PropertyValueAccess.default).build()
    val css     = getClass.getResource("tasks.css").toExternalForm
    FxRuntime.launch("Tasks", width = 420, height = 520, stylesheets = Seq(css), args = args)(
      new TaskBoardFxView(new TaskBoard, factory)
    )
  }
}
