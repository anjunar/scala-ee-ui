package com.anjunar.scalaee.ui.sample.web

import com.anjunar.scalaee.property.Subscription
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.Button
import com.anjunar.scalaee.ui.html.Button.*
import com.anjunar.scalaee.ui.html.ClassDsl.*
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.html.EventDsl.onClick
import com.anjunar.scalaee.ui.html.Heading.heading
import com.anjunar.scalaee.ui.html.Li.li
import com.anjunar.scalaee.ui.html.Paragraph.paragraph
import com.anjunar.scalaee.ui.html.Section.section
import com.anjunar.scalaee.ui.html.Span.span
import com.anjunar.scalaee.ui.html.TextArea
import com.anjunar.scalaee.ui.html.TextArea.textArea
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.html.Ul.ul
import com.anjunar.scalaee.ui.sample.{Task, TaskBoard}
import com.anjunar.scalaee.ui.statement.foreach
import com.anjunar.scalaee.validation.ValidatorFactory
import com.anjunar.scalaee.validation.property.LiveValidation

// The sample application's web view (ARCHITECTURE 22.4, 8.4): the task board in the browser's DSL, the same shape as the
// headless view of sample-check. It binds to the shared module's view model and validates its form with the form's own
// constraints; the server renders it, the browser hydrates it (UI2, the slice).

/** What the board's buttons do: change the board where it is (the slice of UI2), or ask the server first (TaskPage, UI5). */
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
}

/** The task board as a page's content: a form with its messages and Add, the number of open tasks, and the list. */
final class TaskBoardView(board: TaskBoard, factory: ValidatorFactory, actions: TaskActions | Null = null) extends ElementComponent {
  private val act = if (actions == null) TaskActions.local(board) else actions
  val tagName     = "main"
  var add: Button = null

  override def compose(): Unit = {
    val live = LiveValidation(board.draft, factory.validator)
    own(Subscription.onClose(live.close()))
    DslLayer.render(this) {
      classes = "task-board"
      heading(1) { text("Tasks") {} }
      section {
        classes = "task-form"
        textArea(board.draft.title.get) {
          val area = summon[TextArea]
          area.setAttribute("name", "title")
          area.setAttribute("rows", "1")
          // Both ways: what is typed goes into the draft, and the draft's own writes (Add clears it) into the field.
          area.own(area.valueProperty.observe(value => board.draft.title.set(value)))
          area.own(board.draft.title.observe(value => if (area.value != value) area.setValue(value)))
        }
        ul {
          classes = "messages"
          foreach(live.messages("title"))(message => li { text(message) {} })
        }
        add = button("Add") {
          buttonType("button")
          disabled = board.canAdd.map(enabled => !enabled)
          onClick(_ => act.add())
        }
      }
      paragraph {
        classes = "open"
        text(board.open.map(count => s"$count open")) {}
      }
      ul {
        classes = "tasks"
        foreach(board.tasks) { task =>
          li {
            classIf("done", task.done)
            span { text(task.title) {} }
            button(task.done.map(done => if (done) "Reopen" else "Done")) {
              buttonType("button")
              onClick(_ => act.toggle(task))
            }
            button("Remove") {
              buttonType("button")
              onClick(_ => act.remove(task))
            }
          }
        }
      }
    }
  }
}
