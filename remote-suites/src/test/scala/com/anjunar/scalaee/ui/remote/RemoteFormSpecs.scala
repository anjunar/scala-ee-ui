package com.anjunar.scalaee.ui.remote

import com.anjunar.scalaee.ui.browser.HostElement
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.forms.*
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.i18n.I18nRuntime
import org.scalatest.{Outcome, TestSuite}

import scala.collection.mutable

/** The suites of the forms once more, with the page on a server: what the tests look at, the player shows, and what a
  * user fills in comes back as the browser's message (ARCHITECTURE 16.3).
  */
trait RemoteForms extends FormSuite { this: TestSuite =>
  private val pages = mutable.ArrayBuffer.empty[PlayedPage]

  override protected def newPage(language: I18nRuntime): FormPage = {
    val played = new PlayedPage(language = language)
    pages += played
    new FormPage {
      def mount[A <: AbstractComponent](component: A): A = {
        val mounted = Runtime.mountRoot(component, played.tree.root, played.environment)
        played.show()
        mounted
      }
      def html: String                                    = { played.show(); played.html }
      def shown(component: ElementComponent): HostElement = { played.show(); played.shown(component) }

      def enter(control: Input | TextAreaInput | SelectInput, value: String): Unit = control match {
        case select: SelectInput     => fill(select, value, "change")
        case field: ElementComponent => fill(field, value, "input")
      }
      def check(control: CheckboxInput, value: Boolean): Unit = fill(control, value, "change")

      private def fill(field: ElementComponent, value: String | Boolean, event: String): Unit = {
        played.show()
        assert(played.edit(field, value, event), s"The page does not listen to '$event'.")
      }
    }
  }

  /** What a test left behind goes to the browser as well, and none of its handlers may have thrown. */
  override def withFixture(test: NoArgTest): Outcome = {
    pages.clear()
    val outcome = super.withFixture(test)
    if (outcome.isSucceeded)
      pages.foreach { page =>
        page.turn(())
        assert(page.errors.isEmpty, page.errors.mkString("; "))
      }
    outcome
  }
}

class RemoteFormSpec extends FormSpec with RemoteForms
class RemoteFormBindingSpec extends FormBindingSpec with RemoteForms
class RemoteFormValidationI18nSpec extends FormValidationI18nSpec with RemoteForms
class RemoteSelectOptionI18nSpec extends SelectOptionI18nSpec with RemoteForms
class RemoteNativeControlsSpec extends NativeControlsSpec with RemoteForms
class RemoteComboBoxSpec extends ComboBoxSpec with RemoteForms
class RemoteInputSpec extends InputSpec with RemoteForms
class RemoteFormNoticeSpec extends FormNoticeSpec with RemoteForms
