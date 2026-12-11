package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.property.{ListProperty, Property}
import com.anjunar.scalaee.reflection.annotation.reflect
import com.anjunar.scalaee.ui.component.{Runtime, UiEnvironment}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.testkit.ManualDispatcher
import com.anjunar.scalaee.ui.testkit.headless.{RecordingErrors, Screen}
import com.anjunar.scalaee.validation.{PropertyRule, Snapshot, Valid}
import com.anjunar.scalaee.validation.constraints.{NotBlank, Satisfies}
import com.anjunar.scalaee.validation.spi.ConstraintContext
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

@reflect
final class PlaylistSource {
  val url: Property[String] = Property("")
}

@reflect
final class Playlist {
  @NotBlank val name: Property[String] = Property("Night drive")

  // A rule on the collection that reads its elements' members, as a release's tracks check their sources.
  @Valid @Satisfies(Playlist.Linked) val sources: ListProperty[PlaylistSource] = ListProperty()
}

object Playlist {
  object Linked extends PropertyRule[Playlist, Vector[PlaylistSource]] {
    def isValid(sources: Vector[PlaylistSource], in: Snapshot[Playlist], context: ConstraintContext): Boolean =
      sources.forall(_.url.get.startsWith("https://"))
  }
}

/** Live validation does not notice a change inside an element that a rule on its collection reads (Validation 5.9): the
  * submit check validates the model as it stands.
  */
class StaleLiveValidationSpec extends AnyFlatSpec with Matchers {

  "A form's validate" should "answer for the model as it stands, not for a live result that went stale" in {
    val playlist = new Playlist
    val environment = new UiEnvironment(new ManualDispatcher, new RecordingErrors)
    val form = DslLayer.root(new HeadlessForm(playlist), new Screen, environment) {
      val form = summon[HeadlessForm[Playlist]]
      val name = DslLayer.child(new HeadlessField("name")) {}
      name.fieldBinding = FieldBinding.byName("name")
      form.register(name)
    }
    val live = form.liveValidation.get
    live.isValid.get shouldBe true

    // A new source, still without its address: the rule on the collection reports it.
    val source = new PlaylistSource
    playlist.sources.add(source)
    live.isValid.get shouldBe false

    // The address typed in afterwards changes no holder that the rule is observed by: the live result stays as it was.
    source.url.set("https://example.org/set")
    live.isValid.get shouldBe false

    form.validate() shouldBe true
    live.isValid.get shouldBe true

    // A source that really is wrong is still refused.
    source.url.set("ftp://example.org/set")
    form.validate() shouldBe false

    Runtime.unmount(form)
  }
}
