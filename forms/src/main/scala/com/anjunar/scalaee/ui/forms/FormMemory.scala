package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.reflection.TypeToken
import com.anjunar.scalaee.ui.context.Context

/** Writes down what the user has entered in a form and not saved, and puts it into the form of the page that follows
  * (12.9). A form asks for it where its page has a `PageMemory`; Scala EE Remote brings the one that writes a model as
  * JSON.
  */
trait FormMemory {

  /** Begins with `model` as the form got it, before the user changes anything; `None` for one it cannot write. */
  def watch(model: AnyRef, token: TypeToken[?]): Option[FormDraft]
}

object FormMemory {

  /** Where a page's root provides it. */
  val context: Context[FormMemory] = Context.create[FormMemory]("FormMemory")
}

/** One model of a form's, compared with what it was ([[FormMemory]]). */
trait FormDraft {

  /** What the user has changed, as text, with what the model was before; `None` where nothing differs. What is in the
    * `secrets` is in neither.
    */
  def entries(secrets: Iterable[Seq[FormField]]): Option[String]

  /** The model is saved as it is: from now on it is compared with this. */
  def saved(): Unit

  /** The model as it was in the beginning. */
  def discard(): Unit

  /** Puts the entries that `text` has into the model, if it is the same model as it was then. Nothing is changed with
    * any other answer than `Restored`.
    */
  def restore(text: String): FormDraft.Answer

  /** Puts the entries that `text` has into the model, whatever has become of it since: what the user changed has the
    * user's value, everything else stays as it is now. `false` where something of it has no place any more.
    */
  def takeOver(text: String): Boolean
}

object FormDraft {
  enum Answer {

    /** They are of another model: another customer. */
    case Other

    /** The model has all of it. It was saved. */
    case Known

    /** They are in the model again; `complete` is `false` where something of it has no place any more. */
    case Restored(complete: Boolean)

    /** The model is another than the one that the user changed: someone else has saved it in the meantime. */
    case Changed
  }
}

/** A field on the way to a value of a form: the class of the model it is in, and the name of its member. */
final case class FormField(owner: Class[?], member: String)
