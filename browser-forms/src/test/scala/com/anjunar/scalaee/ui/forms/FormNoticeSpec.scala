package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.reflection.TypeToken
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.forms.Form.form
import com.anjunar.scalaee.ui.forms.FormDraft.Answer
import com.anjunar.scalaee.ui.forms.Input.input
import com.anjunar.scalaee.ui.html.AttributeDsl.setAttribute
import com.anjunar.scalaee.ui.i18n.{I18nLocale, I18nResolver, I18nRuntime}
import com.anjunar.scalaee.ui.memory.PageMemory
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

/** What a form shows of entries that came back (12.9), and which of its fields it keeps to itself. */
class FormNoticeSpec extends AnyFlatSpec with FormSuite with Matchers {
  private var page: FormPage = null

  /** Keeps the name of a person, `was>is`. */
  private object Names extends FormMemory {
    def watch(model: AnyRef, token: TypeToken[?]): Option[FormDraft] = model match {
      case person: Person => Some(new Draft(person))
      case _              => None
    }
    private final class Draft(person: Person) extends FormDraft {
      private var before = person.name.get
      def entries(secrets: Iterable[Seq[FormField]]): Option[String] =
        Option.when(person.name.get != before && !secrets.exists(_.last.member == "name"))(s"$before>${person.name.get}")
      def saved(): Unit   = before = person.name.get
      def discard(): Unit = person.name.set(before)
      def restore(text: String): Answer = {
        val Array(was, is) = text.split(">", 2): @unchecked
        if (is == before) Answer.Known
        else if (was != before) Answer.Changed
        else { person.name.set(is); Answer.Restored(!is.endsWith("!")) }
      }
      def takeOver(text: String): Boolean = { person.name.set(text.split(">", 2)(1)); true }
    }
  }

  private val personKey = "form com.anjunar.scalaee.ui.forms.Person"

  private def mount(memory: PageMemory, language: I18nRuntime = I18nRuntime.Identity)(body: AbstractComponent ?=> Unit): FormRoot = {
    page = newPage(language)
    page.mount(new FormRoot({
      PageMemory.context.provide(memory)
      FormMemory.context.provide(Names)
      body
    }))
  }

  private def ada: Person = { val person = Person(); person.name.set("Ada"); person }

  /** The notice's text and its buttons. */
  private def notice: String =
    """<div class="ui-form-notice".*?</div>""".r.findFirstIn(page.html).fold("")(_.replaceAll("<[^>]*>", " ").replaceAll("\\s+", " ").trim)

  // What happened without it: the page's memory asked the dead field whether it is a password, and failed each time.
  "A form that has refused a field" should "go on keeping what is entered in the others" in {
    val memory      = new PageMemory
    var name: Input = null
    val root = mount(memory) {
      form(ada) {
        name = input(_.name) {}
        a[FormBindingException] should be thrownBy input("nmae") {}
      }
    }
    page.enter(name, "Augusta")
    memory.state shouldBe Seq(personKey -> "Ada>Augusta")
    Runtime.unmount(root)
  }

  "A form" should "say what came back until the user has read it, in the page's language" in {
    val i18n             = I18nRuntime(Property(I18nLocale.De), new I18nResolver(FormNotice.translations))
    val memory           = new PageMemory(Seq(personKey -> "Ada>Augusta"))
    var shown: Form[Person] = null
    var name: Input      = null
    val root             = mount(memory, i18n) { shown = form(ada) { name = input(_.name) {} } }
    name.value.get shouldBe "Augusta"
    notice shouldBe "Ihre nicht gespeicherten Eingaben sind wieder da. Behalten Verwerfen"
    page.html should include("""data-ui-entries="kept"""")
    shown.entries.get.keep()
    notice shouldBe ""
    memory.state shouldBe Seq(personKey -> "Ada>Augusta")
    shown.entries.get.discard()
    name.value.get shouldBe "Ada"
    name.dirtyProperty.get shouldBe false
    memory.state shouldBe empty
    Runtime.unmount(root)
  }

  it should "say where something of it has no place, also when the page was on the screen all the time" in {
    val root = mount(new PageMemory(Seq(personKey -> "Ada>Augusta!"), told = false)) { form(ada) { input(_.name) {} } }
    notice should startWith("What you entered and had not saved is back, but for some of it there is no place any more.")
    Runtime.unmount(root)
    val quiet = mount(new PageMemory(Seq(personKey -> "Ada>Augusta"), told = false)) { form(ada) { input(_.name) {} } }
    notice shouldBe ""
    Runtime.unmount(quiet)
  }

  it should "offer entries for a model that was changed, and not where nothing can be entered any more" in {
    val memory           = new PageMemory(Seq(personKey -> "Eva>Augusta"))
    var shown: Form[Person] = null
    var name: Input      = null
    val root             = mount(memory) { shown = form(ada) { name = input(_.name) {} } }
    name.value.get shouldBe "Ada"
    notice shouldBe "This was changed in the meantime. What you had entered is still there. Use my entries Discard"
    page.html should include("""data-ui-entries="changed"""")
    shown.editableProperty.set(false)
    notice should endWith("still there. Discard")
    shown.editableProperty.set(true)
    shown.entries.get.takeOver()
    name.value.get shouldBe "Augusta"
    notice shouldBe ""
    page.html should include("""data-ui-entries="taken"""")
    Form.saved()(using shown)
    memory.state shouldBe empty
    Runtime.unmount(root)
  }

  it should "keep two forms over models of one type apart by their names" in {
    val memory      = new PageMemory
    val fields      = Array.ofDim[Input](2)
    val root        = mount(memory) {
      form("left", ada) { fields(0) = input(_.name) {} }
      form("right", ada) { fields(1) = input(_.name) {} }
    }
    page.enter(fields(1), "Grace")
    memory.state shouldBe Seq("form right" -> "Ada>Grace")
    Runtime.unmount(root)
  }

  it should "keep passwords, codes and cards to the page" in {
    val memory      = new PageMemory
    var name: Input = null
    val root        = mount(memory) { form(ada) { name = input(_.name) { setAttribute("type", "password") } } }
    page.enter(name, "geheim")
    memory.state shouldBe empty
    Runtime.unmount(root)

    def isSecret(attributes: (String, String)*): Boolean = {
      var field: Input = null
      val root         = mount(new PageMemory) {
        field = input("field", standalone = true) { attributes.foreach((name, value) => setAttribute(name, value)) }
      }
      val answer = field.isSecret
      Runtime.unmount(root)
      answer
    }
    isSecret() shouldBe false
    isSecret("type" -> "email", "autocomplete" -> "email") shouldBe false
    isSecret("type" -> "Password") shouldBe true
    for (value <- Seq("new-password", "current-password", "one-time-code", "cc-number")) isSecret("autocomplete" -> value) shouldBe true
  }

  "A form in a page that keeps nothing" should "be as it always was" in {
    page = newPage()
    var shown: Form[Person] = null
    val root = page.mount(new FormRoot({ shown = form(ada) { input(_.name) {} } }))
    shown.entries shouldBe None
    page.html should not include "data-ui-entries"
    Form.saved()(using shown)
    Runtime.unmount(root)
  }
}
