package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.ui.browser.HostElement
import com.anjunar.scalaee.ui.browser.testkit.UiSuite
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.i18n.I18nRuntime
import com.anjunar.scalaee.ui.ssr.{SsrRoot, UiServer}
import org.scalatest.TestSuite

/** A page of a suite and what a user sees of it. The suites of the forms run on the string backend here, and once more in
  * the module `remote`, where the page is on a server and its fields are in a browser (ARCHITECTURE 16.3).
  */
trait FormPage {
  def mount[A <: AbstractComponent](component: A): A

  /** What the page shows now. */
  def html: String

  /** The element that shows `component`. */
  def shown(component: ElementComponent): HostElement

  /** The user fills in the field. */
  def enter(control: Input | TextAreaInput | SelectInput, value: String): Unit
  def check(control: CheckboxInput, value: Boolean): Unit
}

trait FormSuite extends UiSuite { this: TestSuite =>
  protected def newPage(language: I18nRuntime = I18nRuntime.Identity): FormPage = new FormSuite.StringPage(language)
}

object FormSuite {
  private final class StringPage(language: I18nRuntime) extends FormPage {
    private val root = new SsrRoot()

    def mount[A <: AbstractComponent](component: A): A  = Runtime.mountRoot(component, root, UiServer.environment(language))
    def html: String                                    = root.collectHtml()
    def shown(component: ElementComponent): HostElement = component.host

    // A string has no user: what the field's own listener does with a text.
    def enter(control: Input | TextAreaInput | SelectInput, value: String): Unit = control match {
      case input: Input        => input.dirtyProperty.set(true); input.value.set(value)
      case area: TextAreaInput => area.dirtyProperty.set(true); area.value.set(value)
      case select: SelectInput => select.dirtyProperty.set(true); select.value.set(value)
    }
    def check(control: CheckboxInput, value: Boolean): Unit = { control.dirtyProperty.set(true); control.value.set(value) }
  }
}
