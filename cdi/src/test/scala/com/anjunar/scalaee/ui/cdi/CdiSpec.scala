package com.anjunar.scalaee.ui.cdi

import com.anjunar.scalaee.cdi.context.ContextNotActiveException
import com.anjunar.scalaee.cdi.se.{SeContainer, SeContainerInitializer}
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime, UiEnvironment}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.forms.FormSupport
import com.anjunar.scalaee.ui.testkit.ManualDispatcher
import com.anjunar.scalaee.ui.testkit.headless.{Box, RecordingErrors, Screen}
import org.scalatest.BeforeAndAfterAll
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

/** A component that injects while it composes. */
final class Greeted(what: String) extends Box:
  var line = ""
  override def compose(): Unit = line = inject[Greeting](using this).greet(what)

/** A component that injects a helper of its own and the request it renders for. */
final class Uploading extends Box:
  var uploads: Uploads = null
  var visitor          = ""
  override def compose(): Unit =
    uploads = inject[Uploads](using this)
    visitor = inject[Visitor](using this).name

class CdiSpec extends AnyFlatSpec with Matchers with BeforeAndAfterAll {

  private var container: SeContainer = null

  override def beforeAll(): Unit = container = SeContainerInitializer().initialize()
  override def afterAll(): Unit  = container.close()

  private def environment(dispatcher: ManualDispatcher) = new UiEnvironment(dispatcher, new RecordingErrors)

  "A tree with a container" should "inject beans through the tree, below the root that provides it" in {
    val page = RootScope.page(container)
    try {
      inject[Visitor](using new Box)
      fail("a component outside a tree with a container injects nothing")
    } catch { case e: NoSuchElementException => e.getMessage should include("Cdi") }
    try {
      container.select[Visitor].get.begin("ada")
      val root  = new Box
      Cdi.provide(container)(using root)
      var inner: Greeted = null
      DslLayer.root(root, new Screen, environment(new ManualDispatcher)) {
        inner = DslLayer.child(new Greeted("the page")) {}
      }
      inner.line shouldBe "the page for ada"
      Runtime.unmount(root)
    } finally page.close()
    Ledger.destroyed should contain("ada")
  }

  it should "destroy a dependent bean with the component that injected it, and leave the request to its scope" in {
    Ledger.destroyed.clear()
    val page = RootScope.page(container)
    try {
      container.select[Visitor].get.begin("ada")
      val root = new Box
      Cdi.provide(container)(using root)
      var inner: Uploading = null
      DslLayer.root(root, new Screen, environment(new ManualDispatcher)) {
        inner = DslLayer.child(new Uploading) {}
      }
      inner.uploads should not be null
      inner.visitor shouldBe "ada"
      Ledger.destroyed shouldBe empty
      Runtime.unmount(root)
      Ledger.destroyed.toVector shouldBe Vector("uploads")
    } finally page.close()
    Ledger.destroyed.toVector shouldBe Vector("uploads", "ada")
  }

  it should "name the type and the component when no bean has the type" in {
    val root = new Box
    Cdi.provide(container)(using root)
    val error = intercept[NoSuchElementException](inject[CdiSpec](using root))
    error.getMessage should (include("CdiSpec") and include("Box"))
  }

  it should "give the forms the container's validator, reading Property's values (D3)" in {
    val root = new Box
    Cdi.provide(container)(using root)
    val support = FormSupport.of(using root)
    support should not be theSameInstanceAs(FormSupport.default)
    val profile = new Profile
    support.validator.get.validate(profile).size shouldBe 1
    profile.name.set("Ada")
    support.validator.get.validate(profile).size shouldBe 0
  }

  "Render scopes" should "keep two interleaved renders' requests apart, and end each" in {
    Ledger.destroyed.clear()
    val scopes     = new RenderScopes(container)
    val dispatcher = new ManualDispatcher
    val greeter    = container.select[Greeting].get
    val seen       = scala.collection.mutable.ArrayBuffer.empty[String]
    val bob        = scopes.begin()
    val alice      = scopes.begin()
    bob.run(container.select[Visitor].get.begin("bob"))
    alice.run(container.select[Visitor].get.begin("alice"))
    // Outside both renders no request is active.
    intercept[ContextNotActiveException](greeter.greet("nothing"))
    val bobTasks   = bob.dispatcher(dispatcher)
    val aliceTasks = alice.dispatcher(dispatcher)
    for (i <- 1 to 3) {
      bobTasks.execute(() => seen += greeter.greet(s"turn $i"))
      aliceTasks.execute(() => seen += greeter.greet(s"turn $i"))
    }
    dispatcher.runPending()
    seen.toVector shouldBe (1 to 3).flatMap(i => Seq(s"turn $i for bob", s"turn $i for alice"))
    bob.close()
    alice.close()
    bob.close()
    Ledger.destroyed.toVector shouldBe Vector("bob", "alice")
  }

  it should "refuse to begin a render where the state they captured has a request (F18)" in {
    val page = RootScope.page(container)
    try {
      val scopes = new RenderScopes(container)
      intercept[IllegalStateException](scopes.begin()).getMessage should include("F18")
    } finally page.close()
  }
}
