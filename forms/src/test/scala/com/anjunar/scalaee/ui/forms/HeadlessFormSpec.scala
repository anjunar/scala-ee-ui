package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.property.path.PropertyPath
import com.anjunar.scalaee.reflection.TypeToken
import com.anjunar.scalaee.reflection.annotation.reflect
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime, UiEnvironment}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.i18n.{I18n, RuntimeMessage}
import com.anjunar.scalaee.ui.testkit.ManualDispatcher
import com.anjunar.scalaee.ui.testkit.headless.{Box, HComponent, RecordingErrors, Screen}
import com.anjunar.scalaee.validation.constraints.{Min, NotBlank}
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import scala.concurrent.Promise

@reflect
final class Signup {
  @NotBlank(message = "Name is required") val name: Property[String] = Property("")
  @Min(18) val age: Property[Int]                                    = Property(30)
}

/** A form on the headless backend: the form session needs no browser (D1). */
final class HeadlessForm[M](model: M)(using token: TypeToken[M]) extends Box, Formular[M] {
  val name                                         = "signup"
  val modelToken: Option[TypeToken[M]]             = Some(token)
  val value: Property[M]                           = Property(model)
  var formViolations: Seq[ServerViolation]         = Nil
  protected def acceptOwnViolations(violations: Seq[ServerViolation]): Unit = formViolations = violations
  override def compose(): Unit                     = checkModel()
}

/** A text field of the headless backend as a form's field. */
final class HeadlessField(val name: String) extends HComponent("field"), FieldControl[String] {
  val value: Property[String]                 = Property("")
  def valueToken: Option[TypeToken[String]]   = Some(summon[TypeToken[String]])
  override def compose(): Unit                = observeChecks()
}

class HeadlessFormSpec extends AnyFlatSpec with Matchers {

  private final class Fixture(model: Signup) {
    val dispatcher                 = new ManualDispatcher
    val errors                     = new RecordingErrors
    val environment                = new UiEnvironment(dispatcher, errors)
    var name: HeadlessField        = null
    var age: HeadlessField         = null
    val form: HeadlessForm[Signup] = DslLayer.root(new HeadlessForm(model), new Screen, environment) {
      val form = summon[HeadlessForm[Signup]]
      name = DslLayer.child(new HeadlessField("name")) {}
      age = DslLayer.child(new HeadlessField("age")) {}
      name.fieldBinding = FieldBinding.byName("name")
      age.fieldBinding = FieldBinding.path(PropertyPath[Signup](_.age), summon[Converter[Int, String]])
      form.register(name)
      form.register(age)
    }
  }

  "A headless form" should "bind by name and by path, with a converter" in {
    val signup = new Signup
    signup.name.set("Ada")
    val f = new Fixture(signup)

    f.name.value.get shouldBe "Ada"
    f.age.value.get shouldBe "30"
    f.name.value.set("Augusta")
    f.age.value.set("36")
    signup.name.get shouldBe "Augusta"
    signup.age.get shouldBe 36

    Runtime.unmount(f.form)
  }

  it should "validate live, show a control's own violations once forced, and answer validate" in {
    val signup = new Signup
    val f      = new Fixture(signup)

    f.name.messages.get shouldBe empty
    f.form.validate() shouldBe false
    f.name.messages.get shouldBe Vector("Name is required")

    f.age.value.set("12")
    f.age.messages.get shouldBe Vector("must be greater than or equal to 18")

    signup.name.set("Ada")
    f.age.value.set("18")
    f.form.validate() shouldBe true
    f.name.messages.get shouldBe empty
    f.age.messages.get shouldBe empty

    Runtime.unmount(f.form)
  }

  it should "route server violations by name and keep the form's own" in {
    val f = new Fixture(new Signup)

    f.form.setServerViolations(Seq(ServerViolation.of("Taken", "name"), ServerViolation.of("Closed")))
    f.name.messages.get shouldBe Vector("Taken")
    f.form.formViolations.map(_.message) shouldBe Seq("Closed")

    f.form.clearErrors()
    f.name.messages.get shouldBe empty
    f.form.formViolations shouldBe empty

    Runtime.unmount(f.form)
  }

  it should "fail loudly on the JVM when a field written by name finds no member" in {
    val failure = the[FormBindingException] thrownBy {
      DslLayer.root(new HeadlessForm(new Signup), new Screen, new UiEnvironment(new ManualDispatcher, new RecordingErrors)) {
        val form  = summon[HeadlessForm[Signup]]
        val field = DslLayer.child(new HeadlessField("nmae")) {}
        form.register(field)
      }
    }
    failure.getMessage should include("no readable property named 'nmae'")
  }

  "An asynchronous check" should "show its answer on the UI thread, and drop an answer a newer value overtook" in {
    val f       = new Fixture(new Signup)
    val first   = Promise[Option[RuntimeMessage]]()
    val second  = Promise[Option[RuntimeMessage]]()
    val answers = Iterator(first, second)
    f.name.checks.add(Check.async[String](_ => answers.next().future))
    f.name.validate()

    f.name.value.set("Ada")
    first.success(Some(I18n.literal("Taken")))
    f.dispatcher.runPending()
    f.name.messages.get shouldBe empty

    second.success(Some(I18n.literal("Taken")))
    f.dispatcher.runPending()
    f.name.messages.get shouldBe Vector("Taken")

    Runtime.unmount(f.form)
  }

  it should "hand a failure to the tree's error handler" in {
    val f       = new Fixture(new Signup)
    val pending = Promise[Option[RuntimeMessage]]()
    f.name.checks.add(Check.async[String](_ => pending.future))

    pending.failure(new IllegalStateException("service down"))
    f.dispatcher.runPending()
    f.errors.received.toSeq shouldBe Seq("check of control 'name'" -> "service down")

    Runtime.unmount(f.form)
  }
}
