package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.ui.browser.testkit.{TestElement, TestRender, TestRoot, UiSuite}
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.forms.Input.*
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import scala.scalajs.js

/** 1.1.7's suite of the native inputs. Its two tests of hydrating form controls ("keep an edit made before hydration
  * and push it to the model", "take the model value for a control the user did not touch") asked a hydrating test
  * cursor for nodes it made up; they claim real server nodes in the Playwright suite now (test/forms.spec.mjs, D10).
  */
class InputSpec extends AnyFlatSpec with UiSuite with Matchers {

  "Input" should "treat an undefined native value as empty during input events" in {
    onJavaScriptOnly()
    var control: Input         = null
    var inputHost: TestElement = null
    val testRoot = new TestRoot(onCreate = host => if (host.tagName == "input") inputHost = host)
    val root     = new InputRoot {
      override protected def content(using AbstractComponent): Unit =
        control = input("email", standalone = true) {}
    }
    TestRender.mount(root, testRoot)

    inputHost.setProperty("value", js.undefined)
    noException should be thrownBy inputHost.fire(
      "input",
      js.Dynamic.literal(target = js.undefined)
    )
    control.valueProperty.get shouldBe ""

    Runtime.unmount(root)
  }

  "Hydrating form controls" should "synchronize readonly state when editability changes" in {
    var inputHost: TestElement = null
    val testRoot = new TestRoot(onCreate = host => if (host.tagName == "input") inputHost = host)
    val root     = new InputRoot {
      override protected def content(using AbstractComponent): Unit =
        input("name", standalone = true) {
          editable = false
        }
    }
    TestRender.mount(root, testRoot)

    inputHost.property[Boolean]("readOnly") shouldBe Some(true)

    Runtime.unmount(root)
  }
}
