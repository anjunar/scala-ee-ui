package com.anjunar.scalaee.ui.sample.javafx

import com.anjunar.scalaee.property.Subscription
import com.anjunar.scalaee.ui.component.AbstractCustomComponent
import com.anjunar.scalaee.ui.dsl.DslLayer.render
import com.anjunar.scalaee.ui.javafx.control.ControlDsl.promptText
import com.anjunar.scalaee.ui.javafx.control.button.Button
import com.anjunar.scalaee.ui.javafx.control.button.Button.button
import com.anjunar.scalaee.ui.javafx.control.text.Label.label
import com.anjunar.scalaee.ui.javafx.control.text.TextField
import com.anjunar.scalaee.ui.javafx.control.text.TextField.textField
import com.anjunar.scalaee.ui.javafx.dsl.EventDsl.onAction
import com.anjunar.scalaee.ui.javafx.dsl.LayoutConstraintsDsl.hgrow
import com.anjunar.scalaee.ui.javafx.dsl.LayoutDsl.spacing
import com.anjunar.scalaee.ui.javafx.dsl.NodeDsl.disable
import com.anjunar.scalaee.ui.javafx.dsl.PseudoClassDsl.pseudoClass
import com.anjunar.scalaee.ui.javafx.dsl.RegionDsl.maxWidth
import com.anjunar.scalaee.ui.javafx.dsl.StyleClassDsl.classes
import com.anjunar.scalaee.ui.javafx.layout.HBox.hbox
import com.anjunar.scalaee.ui.javafx.layout.VBox
import com.anjunar.scalaee.ui.javafx.layout.VBox.vbox
import com.anjunar.scalaee.ui.javafx.statement.Foreach.foreach
import com.anjunar.scalaee.ui.sample.{Task, TaskBoard, TaskSync}
import com.anjunar.scalaee.validation.ValidatorFactory
import com.anjunar.scalaee.validation.property.LiveValidation
import javafx.scene.layout.Priority

import scala.concurrent.{ExecutionContext, Future}

// The sample application's JavaFX view (ARCHITECTURE 22.4, 8.4; UI8, D6): the task board in JavaFX's DSL, the shape of
// the web view (sample/web) and of the headless one (sample/check). It binds to the shared module's view model as they
// do and validates the form with the form's own constraints; the shared module is used unchanged.

/** What the board's buttons do: change the board where it is, or ask the server first through `TaskSync`, whose
  * continuations run on the FX thread's executor. The web view has the same trait (sample/web); it names no type of a
  * platform, and the report says why it is not in the shared module.
  */
trait TaskActions {
  def add(): Unit
  def toggle(task: Task): Unit
  def remove(task: Task): Unit
}

object TaskActions {

  /** The board alone, with no server. */
  def local(board: TaskBoard): TaskActions = new TaskActions {
    def add(): Unit              = board.add()
    def toggle(task: Task): Unit = task.done.set(!task.done.get)
    def remove(task: Task): Unit = board.remove(task)
  }

  /** The server first: a task appears, changes or goes when the server answered; a failure goes to `failed`. */
  def synced(sync: TaskSync, failed: Throwable => Unit)(using ExecutionContext): TaskActions = new TaskActions {
    private def report(call: Future[Unit]): Unit = call.failed.foreach(failed)
    def add(): Unit = report(sync.add())
    def toggle(task: Task): Unit = {
      task.done.set(!task.done.get)
      report(sync.save(task))
    }
    def remove(task: Task): Unit = report(sync.remove(task))
  }
}

/** The task board: a field for the next task with its messages and Add, the number of open tasks, and the list. */
final class TaskBoardFxView(board: TaskBoard, factory: ValidatorFactory, actions: TaskActions | Null = null)
    extends AbstractCustomComponent {
  private val act = if (actions == null) TaskActions.local(board) else actions

  var title: TextField = null
  var add: Button      = null
  var tasks: VBox      = null

  override def compose(): Unit = {
    val live = LiveValidation(board.draft, factory.validator)
    own(Subscription.onClose(live.close()))
    render(this) {
      vbox {
        classes = "task-board"
        spacing = 12
        label("Tasks") { classes = "task-board__title" }
        hbox {
          classes = "task-form"
          spacing = 8
          title = textField(board.draft.title) {
            promptText = "What needs doing?"
            hgrow = Priority.ALWAYS
            onAction(_ => act.add())
          }
          add = button("Add") {
            disable = board.canAdd.map(enabled => !enabled)
            onAction(_ => act.add())
          }
        }
        vbox {
          classes = "messages"
          foreach(live.messages("title"))(message => label(message) { classes = "message" })
        }
        label(board.open.map(count => s"$count open")) { classes = "open" }
        tasks = vbox {
          classes = "tasks"
          spacing = 4
          foreach(board.tasks) { task =>
            hbox {
              classes = "task"
              spacing = 8
              pseudoClass("done", task.done)
              label(task.title) {
                hgrow = Priority.ALWAYS
                maxWidth = Double.MaxValue
              }
              button(task.done.map(done => if (done) "Reopen" else "Done")) {
                onAction(_ => act.toggle(task))
              }
              button("Remove") {
                onAction(_ => act.remove(task))
              }
            }
          }
        }
      }
    }
  }
}
