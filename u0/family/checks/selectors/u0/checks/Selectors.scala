package u0.checks

import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.u0.dom.*
import com.anjunar.scalaee.ui.u0.forms.*
import u0.models.*

import scala.compiletime.testing.{typeCheckErrors, Error}

/** A-U2: the compiler infers a selector's model type from the form in scope (scalajs-ui 2.0, 7.2). The positive cases
  * compile here (they need a DOM to run, so `positive` is never called); the negative ones are type-checked by
  * `typeCheckErrors`, and the program prints the first line of each error.
  */
object Selectors:
  private val settings = SiteSettings()

  /** Stands for a component's block. */
  private def inPage(body: AbstractComponent ?=> Unit): Unit = ()

  def positive(using AbstractComponent): Unit =
    form(settings) {
      input(_.name) {}                       // M from the form in scope
      div { input(_.email) {} }              // through an element in between
      input2(_.mailPort) {}                  // 2.0's shape: input[M, V](using Form[M])(inline selector: M => V)
      subForm(_.address) { input(_.city) {} } // nested: the innermost form is the one found
      arrayForm(_.links) { input(_.url) {} } // a form per row
      input(_.description) {}                // after a nested form, the outer one again
      input(using summon[Form[SiteSettings]])(_.email) {} // the form named explicitly
    }

  val negative: Seq[(String, List[Error])] = Seq(
    "misspelt member"                -> typeCheckErrors("inPage { form(settings) { input(_.nmae) {} } }"),
    "outer member in a nested form"  -> typeCheckErrors("inPage { form(settings) { subForm(_.address) { input(_.name) {} } } }"),
    "no form in scope"               -> typeCheckErrors("inPage { input(_.name) {} }"),
    "no form, typed selector"        -> typeCheckErrors("inPage { input((s: SiteSettings) => s.name) {} }"),
    "a method of the value"          -> typeCheckErrors("inPage { form(settings) { input(_.name.get.trim) {} } }"),
    "subForm over a list"            -> typeCheckErrors("inPage { form(settings) { subForm(_.links) {} } }"),
    "arrayForm over a scalar"        -> typeCheckErrors("inPage { form(settings) { arrayForm(_.address) {} } }")
  )

  def main(args: Array[String]): Unit =
    negative.foreach { (name, errors) =>
      val first = errors.headOption.fold("COMPILES")(_.message.linesIterator.next())
      println(s"$name: ${errors.size} error(s): $first")
    }
