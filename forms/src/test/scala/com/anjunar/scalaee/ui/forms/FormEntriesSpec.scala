package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.reflection.TypeToken
import com.anjunar.scalaee.ui.component.{Runtime, UiEnvironment}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.forms.FormDraft.Answer
import com.anjunar.scalaee.ui.forms.FormEntries.State
import com.anjunar.scalaee.ui.memory.PageMemory
import com.anjunar.scalaee.ui.testkit.ManualDispatcher
import com.anjunar.scalaee.ui.testkit.headless.{Box, RecordingErrors, Screen}
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

/** A form that keeps its entries, on the headless backend. The control's value is the member's from the beginning. */
final class KeepingForm(model: Signup, override val name: String = Formular.Unnamed)(using token: TypeToken[Signup]) extends Box, Formular[Signup] {
  val modelToken: Option[TypeToken[Signup]]                                 = Some(token)
  val value: Property[Signup]                                               = Property(model)
  var entries: Option[FormEntries]                                          = None
  protected def acceptOwnViolations(violations: Seq[ServerViolation]): Unit = ()
  override def compose(): Unit                                              = { checkModel(); entries = FormEntries.of(this) }
}

/** Writes a sign-up as `name,age>name,age`, what it was and what it is. */
private object SignupMemory extends FormMemory {
  def watch(model: AnyRef, token: TypeToken[?]): Option[FormDraft] = model match {
    case signup: Signup => Some(new Draft(signup))
    case _              => None
  }

  private final class Draft(signup: Signup) extends FormDraft {
    private var before = text(Nil)

    private def text(secrets: Iterable[Seq[FormField]]): String = {
      def shown(member: String, value: Any): String = if (secrets.exists(_.last.member == member)) "" else value.toString
      s"${shown("name", signup.name.get)},${shown("age", signup.age.get)}"
    }
    private def put(text: String): Unit = {
      val Array(name, age) = text.split(",", 2): @unchecked
      signup.name.set(name)
      age.toIntOption.foreach(signup.age.set)
    }

    def entries(secrets: Iterable[Seq[FormField]]): Option[String] = {
      val now = text(secrets)
      Option.when(now != before && now != ",")(s"$before>$now")
    }
    def saved(): Unit   = before = text(Nil)
    def discard(): Unit = put(before)
    def restore(text: String): Answer = {
      val Array(was, is) = text.split(">", 2): @unchecked
      if (is == before) Answer.Known
      else if (was != before) Answer.Changed
      else { put(is); Answer.Restored(true) }
    }
    def takeOver(text: String): Boolean = { put(text.split(">", 2)(1)); true }
  }
}

class FormEntriesSpec extends AnyFlatSpec with Matchers {

  private final class Page(val memory: PageMemory, name: String = "Ada", form: String = Formular.Unnamed) {
    val signup = new Signup
    signup.name.set(name)
    var field: HeadlessField = null
    var age: HeadlessField   = null
    var form1: KeepingForm   = null
    val root: Box = DslLayer.root(new Box, new Screen, new UiEnvironment(new ManualDispatcher, new RecordingErrors)) {
      PageMemory.context.provide(memory)
      FormMemory.context.provide(SignupMemory)
      form1 = DslLayer.child(new KeepingForm(signup, form)) {
        field = DslLayer.child(new HeadlessField("name")) {}
        age = DslLayer.child(new HeadlessField("age")) {}
        field.fieldBinding = FieldBinding.byName("name")
        age.fieldBinding = FieldBinding.path(com.anjunar.scalaee.property.path.PropertyPath[Signup](_.age), summon[Converter[Int, String]])
        summon[KeepingForm].register(field)
        summon[KeepingForm].register(age)
      }
    }
    def entries: FormEntries = form1.entries.get
    def end(): Seq[(String, String)] = {
      val state = memory.state
      Runtime.unmount(root)
      state
    }
  }

  private val signupKey = "form com.anjunar.scalaee.ui.forms.Signup"

  "A form's entries" should "be in the controls of the page that follows" in {
    val first = new Page(new PageMemory)
    first.memory.state shouldBe empty
    first.field.value.set("Augusta")
    val state = first.end()
    state shouldBe Seq(signupKey -> "Ada,30>Augusta,30")

    val second = new Page(new PageMemory(state))
    second.field.value.get shouldBe "Augusta"
    second.entries.state.get shouldBe State.Restored(true)
    second.entries.mark.get shouldBe "kept"
    second.memory.state shouldBe state
    second.entries.keep()
    second.entries.state.get shouldBe State.None
    second.entries.discard()
    second.field.value.get shouldBe "Ada"
    second.end() shouldBe empty

    // The page was on the screen all the time.
    val third = new Page(new PageMemory(state, told = false))
    third.field.value.get shouldBe "Augusta"
    third.entries.state.get shouldBe State.None
    third.end()
  }

  it should "wait where the model has changed, until the user decides" in {
    val state = Seq(signupKey -> "Ada,30>Augusta,31")
    val taken = new Page(new PageMemory(state, told = false), name = "Ada B.")
    taken.entries.state.get shouldBe State.Changed
    taken.entries.mark.get shouldBe "changed"
    taken.field.value.get shouldBe "Ada B."
    taken.memory.state shouldBe state
    taken.memory.unclaimed shouldBe empty
    taken.entries.takeOver()
    taken.field.value.get shouldBe "Augusta"
    taken.age.value.get shouldBe "31"
    taken.entries.state.get shouldBe State.None
    taken.entries.mark.get shouldBe "taken"
    taken.end() shouldBe Seq(signupKey -> "Ada B.,30>Augusta,31")

    val dropped = new Page(new PageMemory(state), name = "Ada B.")
    dropped.entries.discard()
    dropped.entries.state.get shouldBe State.None
    dropped.entries.mark.get shouldBe "kept"
    dropped.field.value.get shouldBe "Ada B."
    dropped.end() shouldBe empty
  }

  it should "be gone when the model is saved, and begin again with the next change" in {
    val page = new Page(new PageMemory)
    page.field.value.set("Augusta")
    page.entries.saved()
    page.memory.state shouldBe empty
    page.age.value.set("31")
    page.end() shouldBe Seq(signupKey -> "Augusta,30>Augusta,31")
    val next = new Page(new PageMemory(Seq(signupKey -> "Ada,30>Augusta,30")), name = "Augusta")
    next.entries.state.get shouldBe State.None
    next.end() shouldBe empty
  }

  it should "stay with a form of its name, and go back for a model that is not there yet" in {
    val state = Seq("form other" -> "Ada,30>Augusta,30")
    val page  = new Page(new PageMemory(state))
    page.entries.state.get shouldBe State.None
    page.memory.unclaimed shouldBe Seq("form other")
    page.end() shouldBe state
    val named = new Page(new PageMemory(state), form = "other")
    named.field.value.get shouldBe "Augusta"
    named.end() shouldBe state

    // The model is loaded, and comes later.
    val later = new Page(new PageMemory(state), form = "other", name = "loading")
    later.entries.state.get shouldBe State.Changed
    val loaded = new Signup
    loaded.name.set("Ada")
    later.form1.value.set(loaded)
    later.entries.state.get shouldBe State.Restored(true)
    later.field.value.get shouldBe "Augusta"
    loaded.name.get shouldBe "Augusta"
    later.end() shouldBe state
  }

  it should "leave out what is secret, also when its control is gone" in {
    val page = new Page(new PageMemory)
    Control.secret()(using page.field)
    page.field.isSecret shouldBe true
    page.age.isSecret shouldBe false
    page.field.value.set("secret")
    page.age.value.set("31")
    page.memory.state shouldBe Seq(signupKey -> "Ada,30>,31")
    page.form1.unregister(page.field)
    page.end() shouldBe Seq(signupKey -> "Ada,30>,31")
  }

  "A form in a tree without a memory" should "have none" in {
    val form = DslLayer.root(new KeepingForm(new Signup), new Screen, new UiEnvironment(new ManualDispatcher, new RecordingErrors)) {}
    form.entries shouldBe None
    Runtime.unmount(form)
  }
}
