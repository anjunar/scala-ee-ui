package com.anjunar.scalaee.ui.sample

import com.anjunar.scalaee.property.{computed, ListProperty, Property, ReadOnlyProperty}
import com.anjunar.scalaee.validation.constraints.*

// The sample application's shared module (ARCHITECTURE 22.4): the task board of 8.4. It names no type of Scala EE UI
// (5.3): the model and the view model are holders of Scala EE Property, the form's rules are Scala EE Validation's
// constraints, and the REST interface (TaskApi.scala) is Scala EE JAX-RS's. Every view module, one per platform, binds
// to these classes; a change a platform forces on them is a finding of that phase's report.

/** One task. */
final class Task(text: String, val id: String = ""):
  val title: Property[String]  = Property(text)
  val done: Property[Boolean]  = Property(false)

object TaskForm:
  final val MaxTitle = 80
  final val MaxNote  = 400

/** The form that adds a task. Its rules are constraints, so that a view shows their messages with live validation and a
  * server can check the same object (9.3).
  */
final class TaskForm:
  @NotBlank @Size(max = TaskForm.MaxTitle) val title: Property[String] = Property("")
  @Size(max = TaskForm.MaxNote) val note: Property[String]             = Property("")

  def clear(): Unit = Property.batch {
    title.set("")
    note.set("")
  }

/** The view model of 8.4: a form for the next task, the list, the number of open tasks, and whether a task can be added. */
final class TaskBoard:
  val draft: TaskForm                = new TaskForm
  val tasks: ListProperty[Task]      = ListProperty[Task]()
  val open: ReadOnlyProperty[Int]    = computed(tasks().iterator.count(task => !task.done()))
  val canAdd: ReadOnlyProperty[Boolean] = computed {
    val title = draft.title().trim
    title.nonEmpty && title.length <= TaskForm.MaxTitle
  }

  def add(): Unit =
    if canAdd.get then
      Property.batch {
        tasks.add(new Task(draft.title.get.trim))
        draft.clear()
      }

  def remove(task: Task): Unit =
    val _ = tasks.remove(task)
