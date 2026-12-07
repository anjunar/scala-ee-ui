package app.json

import scala.scalajs.js
import com.anjunar.scalaee.property.Property
import com.anjunar.scalaee.json.mapper.annotation.{JsonId, JsonIgnore, JsonProperty, JsonTypeName}
import com.anjunar.scalaee.json.mapper.JsonMapper
import com.anjunar.scalaee.reflection.TypeToken
import com.anjunar.scalaee.reflection.annotation.reflect
import com.anjunar.scalaee.json.js.JsJson

// scalajs-ui-json's models, schemas and calls; the family's mapper binds the classes Reflection describes.
@reflect final class BlogComment(
  @JsonId
  var id: String = "",
  var text: String = "",
  @JsonProperty("$links")
  var links: Seq[String] = Nil,
  @JsonIgnore(input = false)
  var authorName: String = "",
  @JsonIgnore(output = false)
  var password: String = "",
  @JsonIgnore
  var cache: String = ""
)

@reflect class Thumbnail {
  @JsonId
  val id: Property[String] = Property("")
}

final class Page(var rows: Seq[BlogComment] = Nil, var size: Int = 0)

@reflect final class State(var modules: Seq[State.Module] = Nil)

object State {

  @reflect class Module

  @JsonTypeName("known")
  @reflect final class KnownModule extends Module
}

final class Table[M](var rows: Seq[M] = Nil)

object Table {
  inline given schema[M](using row: TypeToken[M]): TypeToken[Table[M]] = TypeToken[Table[M]](() => new Table[M]())
}

object Calls {
  def read[M](value: js.Dynamic)(using TypeToken[M]): M = JsonMapper.permitAll.read[M](JsJson.fromJs(value))

  def page(source: String): Page = JsonMapper.permitAll.read[Page](JsJson.fromJs(js.JSON.parse(source)))

  def all(values: Seq[js.Dynamic]): Seq[Page] = values.map(value => JsonMapper.permitAll.read[Page](JsJson.fromJs(value)))

  def send(comment: BlogComment): js.Dynamic = JsonMapper.serialize(comment)

  def list(values: js.Array[js.Dynamic], schema: TypeToken[Page]): Seq[Page] =
    JsonMapper(schema).deserializeArray(values, schema)
}
