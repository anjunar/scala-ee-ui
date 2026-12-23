package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.ui.component.Runtime
import com.anjunar.scalaee.ui.forms.CheckboxInput.checkboxInput
import com.anjunar.scalaee.ui.forms.Form.form
import com.anjunar.scalaee.ui.forms.Input.input
import com.anjunar.scalaee.ui.forms.InputContainer.inputContainer
import com.anjunar.scalaee.ui.forms.SelectInput.selectInput
import com.anjunar.scalaee.ui.forms.SubForm.subForm
import com.anjunar.scalaee.ui.forms.TextAreaInput.textAreaInput
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.i18n.i18n
import com.anjunar.scalaee.ui.ssr.{SsrRoot, UiServer}
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import java.util.concurrent.{ConcurrentLinkedQueue, CountDownLatch, CyclicBarrier, TimeUnit}
import scala.collection.mutable
import scala.jdk.CollectionConverters.*

/** Forms of many visitors at once (12.5). A tree's reactive values belong to its turns; one that all trees share would be
  * changed from several threads, which no holder is made for: its list of readers breaks, and from then on no form of the
  * process can be opened.
  */
class ConcurrentFormsSpec extends AnyFlatSpec with Matchers {

  /** An open page: a form with every kind of native control, none of them touched yet. */
  private final class Page {
    private val environment = UiServer.environment()
    private val person      = Person()
    private val root        = new SsrRoot()

    private val content = environment.dispatcher.turn {
      Runtime.mountRoot(
        new FormRoot({
          text(i18n"Your name") {}
          form(person) {
            inputContainer(i18n"Name") { input(_.name) {} }
            subForm(_.address) { inputContainer(i18n"Street") { input(_.street) {} } }
          }
          form(new ControlModel(Property(""), Property(""), Property("CLUB"), Property(true))) {
            inputContainer(i18n"Name") { input(_.name) {} }
            inputContainer(i18n"Notes") { textAreaInput(_.notes) {} }
            selectInput(_.kind, Seq(SelectOption("CLUB", Property("Club")))) {}
            checkboxInput(_.published) {}
          }
        }),
        root,
        environment
      )
    }

    def fill(name: String): Unit = environment.dispatcher.turn(person.name.set(name))
    def html: String             = environment.dispatcher.turn(root.collectHtml())
    def close(): Unit            = environment.dispatcher.turn(Runtime.unmount(content))
  }

  "Forms that are open at once" should "each be what one is alone" in {
    val alone = { val page = new Page; page.fill("Ada"); try page.html finally page.close() }

    val threads  = 16
    val start    = new CyclicBarrier(threads)
    val done     = new CountDownLatch(threads)
    val problems = new ConcurrentLinkedQueue[String]()

    (1 to threads).foreach { seed =>
      Thread.ofPlatform().daemon().start { () =>
        val random = new scala.util.Random(seed)
        val open   = mutable.Queue.empty[Page]
        def attempt(step: => Unit): Unit =
          try step
          catch { case error: Throwable => problems.add(s"$error at ${error.getStackTrace.headOption.getOrElse("?")}") }
        start.await()
        (1 to 300).foreach { _ =>
          attempt {
            val page = new Page
            open.enqueue(page)
            page.fill("Ada")
            if (page.html != alone) problems.add("another page than alone")
          }
          while (open.size > random.nextInt(8)) attempt(open.dequeue().close())
        }
        open.foreach(page => attempt(page.close()))
        done.countDown()
      }
    }

    done.await(60, TimeUnit.SECONDS) shouldBe true
    problems.asScala.toSeq.groupBy(identity).map((what, times) => what -> times.size) shouldBe empty
  }
}
