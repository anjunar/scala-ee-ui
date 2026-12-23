package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.property.{Property, ReadOnlyProperty}
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.context.Context
import com.anjunar.scalaee.ui.memory.PageMemory

import scala.collection.mutable

/** What the user has entered in a form and not saved, beyond the end of its page (12.9): it is kept with the page's
  * [[com.anjunar.scalaee.ui.memory.PageMemory]], and the form of the page that follows has it again before its controls
  * show their model.
  *
  * Nothing is overwritten: where the model is not what it was when the user changed it, the entries wait until the user
  * takes them over or drops them ([[state]]).
  *
  * A password does not leave the page, nor does any other value whose control says so (`Control.isSecret`), as long as
  * the control is one of the form's.
  */
final class FormEntries private (form: Formular[?] & AbstractComponent, page: PageMemory, memory: FormMemory) {
  import FormEntries.*

  private val controls = mutable.LinkedHashSet.empty[Control[?]]
  // Of controls that are gone: their values are still in the model.
  private val secrets  = mutable.LinkedHashSet.empty[Seq[FormField]]
  private var draft    = Option.empty[FormDraft]
  private var waiting  = Vector.empty[String]
  private val shown    = Property[State](State.None)
  private val entry    = page.entry(s"form ${nameOf(form)}", () => waiting ++ draft.flatMap(_.entries(allSecrets)))(using form)

  private val marked   = Property("kept")

  /** What becomes of entries, for the browser's end of a page that a server runs, which may have typed more than the server
    * has heard: `kept`, or `changed` while the user has not decided, and `taken` after they were taken over.
    */
  private[ui] def mark: ReadOnlyProperty[String] = marked

  /** What the user should hear of it. A form shows it by itself, as its first element. */
  def state: ReadOnlyProperty[State] = shown

  /** The user has read it. */
  def keep(): Unit = shown.set(State.None)

  /** Drops the entries: the form shows its model as it was, or, where that one has changed, as it is. */
  def discard(): Unit = {
    marked.set("kept")
    if (waiting.nonEmpty) waiting = waiting.tail
    else draft.foreach(_.discard())
    form.resetInteractionState()
    next(State.None)
  }

  /** Puts entries that wait into the changed model. */
  def takeOver(): Unit =
    if (waiting.nonEmpty) {
      val text = waiting.head
      waiting = waiting.tail
      val complete = draft.forall(_.takeOver(text))
      marked.set("taken")
      next(if (complete) State.None else State.Restored(complete = false))
    }

  /** The model is saved, and the form stays open: there is nothing to keep until the user changes something again. A form
    * that is closed after it, or gets another model, needs no word.
    */
  def saved(): Unit = {
    draft.foreach(_.saved())
    waiting = Vector.empty
    shown.set(State.None)
  }

  private def next(otherwise: State): Unit = {
    if (waiting.nonEmpty) marked.set("changed")
    shown.set(if (waiting.nonEmpty) State.Changed else otherwise)
  }

  private def begin(model: Any): Unit = {
    // They are of the model before; this one may be theirs, too.
    waiting.foreach(entry.giveBack)
    marked.set("kept")
    waiting = Vector.empty
    draft = if (model == null) None else memory.watch(model.asInstanceOf[AnyRef], form.modelToken.get)
    var now = State.None
    draft.foreach { draft =>
      entry.takeEach { text =>
        draft.restore(text) match {
          case FormDraft.Answer.Other   => false
          case FormDraft.Answer.Known   => true
          case FormDraft.Answer.Changed => waiting :+= text; true
          case FormDraft.Answer.Restored(complete) =>
            if (page.told || !complete) now = State.Restored(complete)
            true
        }
      }
    }
    next(now)
  }

  private[forms] def joins(control: Control[?]): Unit = { val _ = controls.add(control) }

  private[forms] def leaves(control: Control[?]): Unit =
    if (controls.remove(control) && control.isSecret) secrets ++= path(control)

  private def allSecrets: Iterable[Seq[FormField]] = secrets ++ controls.iterator.filter(_.isSecret).flatMap(path)

  /** From the form's model to `control`'s member. A row's number is not in it: what is secret in one is so in all. */
  private def path(control: Control[?]): Option[Seq[FormField]] = {
    var fields                         = List.empty[FormField]
    var at                             = control
    var node: AbstractComponent | Null = control.asInstanceOf[AbstractComponent]._parent
    while (node != null) {
      node match {
        case level: Formular[?] =>
          val model = level.value.get
          if (model == null) return None
          fields ::= FormField(model.getClass, if (at.fieldBinding == null) at.name else at.fieldBinding.nn.name)
          if (level eq form) return Some(fields)
          level match {
            case nested: Control[?] => at = nested
            case _                  => return None
          }
        case rows: (ListControl[?] & FormController) => at = rows
        case _                                       => ()
      }
      node = node.nn._parent
    }
    None
  }
}

object FormEntries {

  /** What the user should hear. */
  enum State {
    case None

    /** Entries of the page before are in the form again; `complete` is `false` where some have no place any more. */
    case Restored(complete: Boolean)

    /** There are entries, and the model has changed since: the user decides. */
    case Changed
  }

  private val context: Context[FormEntries] = Context.create[FormEntries]("FormEntries")

  /** The entries of `form`, if its page keeps any. The form calls it in its `compose`, before its controls are there: what
    * comes back is in the model before they show it.
    */
  def of(form: Formular[?] & AbstractComponent): Option[FormEntries] =
    for {
      _      <- form.modelToken
      page   <- PageMemory.context.inject(using form)
      memory <- FormMemory.context.inject(using form)
    } yield {
      val entries = new FormEntries(form, page, memory)
      context.provide(entries)(using form)
      val _ = form.own(form.value.observe(entries.begin))
      entries
    }

  /** The entries of the form that `level` belongs to, also while it goes. */
  private[forms] def above(level: Formular[?]): Option[FormEntries] = {
    var node: AbstractComponent | Null = level.asInstanceOf[AbstractComponent]
    while (node != null) {
      node.nn._contextValues.get(context) match {
        case Some(entries: FormEntries) => return Some(entries)
        case _                          => node = node.nn._parent
      }
    }
    Option.empty
  }

  /** What a form is called that nobody has given a name: after its model. */
  private def nameOf(form: Formular[?]): String =
    if (form.name != Formular.Unnamed) form.name
    else form.modelToken.flatMap(_.tpe.classSymbol).fold(form.name)(_.fullName)
}
