package u0.pages

import com.anjunar.scalaee.json.Json
import com.anjunar.scalaee.json.mapper.JsonMapper
import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.property.resolution.PropertyResolver
import com.anjunar.scalaee.ui.u0.dom.*
import com.anjunar.scalaee.ui.u0.forms.FormSupport
import com.anjunar.scalaee.ui.u0.forms.validation.LiveFeedback
import u0.models.SiteSettings

/** P3: P2 with the mapper, as a form page that loads and saves its model uses it: a document merged into the model,
  * the model written as a document. The client's mapper permits everything (the mapper's Q-J4).
  */
object Main:
  private val sample =
    """{"name":"Anjunar","email":"info@example.org","mailPort":465,"description":"U0",""" +
      """"address":{"street":"Main 1","zip":"12345","city":"Bonn"},"links":[{"title":"Home","url":"https://example.org"}]}"""

  def main(args: Array[String]): Unit =
    val resolver = PropertyResolver()
    val mapper   = JsonMapper.builder.access(com.anjunar.scalaee.json.mapper.spi.AccessControl.permitAll).properties(resolver).build()
    val settings = SiteSettings()
    val written  = Property("")
    val _ = Browser.mount(App.container) {
      FormSupport.context.provide(FormSupport(resolver, LiveFeedback()))
      CounterList()
      SettingsForm(settings)
      button { classes("load"); text("Load"); onClick { val _ = mapper.merge(Json.parse(sample), settings) } }
      button { classes("save"); text("Save"); onClick(written.set(mapper.write(settings).render)) }
      span { classes("written"); text(written) }
    }
